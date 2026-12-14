#pragma once

#include "DspUtil.h"
#include "Params.h"

namespace prism {

// Per-callback values shared by every voice, derived from the parameter set.
struct VoiceContext {
    float sampleRate = 48000.f;
    float invSampleRate = 1.f / 48000.f;
    float shape = 2.f;
    float spreadCents = 0.f;
    float unisonSideGain = 0.f;
    float unisonNorm = 1.f;
    float subLevel = 0.f;
    float noiseLevel = 0.f;
    float cutoffNote = 100.f;
    float resonanceK = 1.4f;
    float filterEnvOctaves = 0.f;
    float touchOctaves = 0.f;
    float driveGain = 1.f;
    float driveMakeup = 1.f;
    float attackCoef = 1.f;
    float decayCoef = 0.f;
    float sustain = 1.f;
    float releaseCoef = 0.f;
    float filterDecayCoef = 0.f;
    float glideCoef = 1.f;          // per control block
    float vibratoInc = 0.f;         // LFO phase increment per control block
    float vibratoSemis = 0.f;
};

// Zero-delay-feedback state variable filter (Zavalishin TPT form), low-pass output.
struct Svf {
    float ic1 = 0.f, ic2 = 0.f;
    void reset() { ic1 = ic2 = 0.f; }
    inline float lowpass(float v0, float a1, float a2, float a3) {
        const float v3 = v0 - ic2;
        const float v1 = a1 * ic1 + a2 * v3;
        const float v2 = ic2 + a2 * ic1 + a3 * v3;
        ic1 = 2.f * v1 - ic1;
        ic2 = 2.f * v2 - ic2;
        return v2;
    }
};

struct SvfCoefs {
    float a1 = 1.f, a2 = 0.f, a3 = 0.f;
    void set(float g, float k) {
        a1 = 1.f / (1.f + g * (g + k));
        a2 = g * a1;
        a3 = g * a2;
    }
};

class Voice {
public:
    static constexpr int kUnison = 5;
    static constexpr int kControlBlock = 16;

    void init(uint32_t seed) { rng_ = Random(seed); }

    bool active() const { return stage_ != Stage::Idle; }
    bool gate() const { return (stage_ == Stage::Attack || stage_ == Stage::Decay) && !pendingRelease_; }
    float level() const { return active() ? env_ : 0.f; }
    float currentNote() const { return note_; }

    // Slot bookkeeping: the trigger sequence last seen for this voice's touch slot.
    uint32_t seenSequence = 0;

    void noteOn(float note, float timbre, const VoiceContext& ctx) {
        const bool wasIdle = !active();
        targetNote_ = note;
        note_ = note;
        targetTimbre_ = timbre;
        if (wasIdle) {
            timbre_ = timbre;
            env_ = 0.f;
            for (auto& f : filters_) f.reset();
            for (int i = 0; i < kUnison; ++i) {
                // Centre oscillator starts at zero phase for a clean attack;
                // the detuned ones are scattered so the stack sounds wide.
                phases_[i] = (i == 2) ? 0.f : rng_.uniform();
            }
            subPhase_ = 0.f;
            vibratoPhase_ = 0.f;
        }
        filterEnv_ = 0.f;
        filterEnvAttack_ = true;
        vibratoOnset_ = 0.f;
        stage_ = Stage::Attack;
        pendingRelease_ = false;
        // Even the shortest tap is held long enough to be heard.
        minGateSamples_ = static_cast<int>(ctx.sampleRate * 0.03f);
    }

    void noteOff() {
        if (stage_ == Stage::Idle) return;
        if (minGateSamples_ > 0) {
            pendingRelease_ = true;
            return;
        }
        stage_ = Stage::Release;
    }

    void kill() {
        stage_ = Stage::Idle;
        env_ = 0.f;
        pendingRelease_ = false;
        minGateSamples_ = 0;
    }

    void setTarget(float note, float timbre) {
        targetNote_ = note;
        targetTimbre_ = timbre;
    }

    // Renders up to kControlBlock samples, adding into the output buffers.
    void render(float* outL, float* outR, float* dry, int n, const VoiceContext& ctx) {
        if (stage_ == Stage::Idle) return;

        // ---- control-rate updates -------------------------------------------------
        if (minGateSamples_ > 0) {
            minGateSamples_ -= n;
            if (minGateSamples_ <= 0 && pendingRelease_) {
                pendingRelease_ = false;
                stage_ = Stage::Release;
            }
        }
        note_ += (targetNote_ - note_) * ctx.glideCoef;
        timbre_ += (targetTimbre_ - timbre_) * 0.25f;

        vibratoPhase_ = wrap01(vibratoPhase_ + ctx.vibratoInc);
        vibratoOnset_ = std::min(1.f, vibratoOnset_ + n * ctx.invSampleRate * 2.2f);
        const float vib = sinePhase(vibratoPhase_) * ctx.vibratoSemis * vibratoOnset_ * vibratoOnset_;

        const float pitch = note_ + vib;
        const float baseHz = noteToHz(pitch);
        const float centreDt = baseHz * ctx.invSampleRate;

        float dts[kUnison];
        const float spreadRatio = std::exp2(ctx.spreadCents * (1.f / 1200.f));
        static constexpr float kDetune[kUnison] = {-1.f, -0.42f, 0.f, 0.47f, 1.f};
        for (int i = 0; i < kUnison; ++i) {
            dts[i] = centreDt * std::pow(spreadRatio, kDetune[i]);
        }

        // Filter cutoff in note space: base + envelope + touch height + key tracking.
        const float cutoff = ctx.cutoffNote
                + filterEnv_ * ctx.filterEnvOctaves * 12.f
                + (timbre_ - 0.5f) * 2.f * ctx.touchOctaves * 12.f
                + (note_ - 60.f) * 0.35f;
        float fc = noteToHz(cutoff);
        fc = clampf(fc, 25.f, std::min(19000.f, ctx.sampleRate * 0.45f));
        const float g = std::tan(kPi * fc * ctx.invSampleRate);
        coefsA_.set(g, ctx.resonanceK);
        coefsB_.set(g, 1.41421356f);

        // Gentle pitch-dependent pan keeps chords open in stereo.
        const float pan = clampf((note_ - 62.f) / 40.f, -0.35f, 0.35f);
        const float panL = std::sqrt(0.5f - pan * 0.5f) * 1.41421356f;
        const float panR = std::sqrt(0.5f + pan * 0.5f) * 1.41421356f;

        const bool unison = ctx.unisonSideGain > 0.0005f;
        static constexpr float kUniPanL[kUnison] = {1.f, 0.25f, 0.7071f, 0.9f, 0.2f};
        static constexpr float kUniPanR[kUnison] = {0.2f, 0.9f, 0.7071f, 0.25f, 1.f};
        const float sideGain = ctx.unisonSideGain;
        const float shape = ctx.shape;

        for (int s = 0; s < n; ++s) {
            // ---- oscillators ---------------------------------------------------------
            float sumL = 0.f, sumR = 0.f;
            if (unison) {
                for (int i = 0; i < kUnison; ++i) {
                    const float w = osc(phases_[i], dts[i], shape) * (i == 2 ? 1.f : sideGain);
                    sumL += w * kUniPanL[i];
                    sumR += w * kUniPanR[i];
                    phases_[i] += dts[i];
                    if (phases_[i] >= 1.f) phases_[i] -= 1.f;
                }
                sumL *= ctx.unisonNorm;
                sumR *= ctx.unisonNorm;
            } else {
                const float w = osc(phases_[2], dts[2], shape) * 0.7071f;
                sumL = sumR = w;
                phases_[2] += dts[2];
                if (phases_[2] >= 1.f) phases_[2] -= 1.f;
            }

            const float sub = sinePhase(subPhase_) * ctx.subLevel * 0.75f;
            subPhase_ += centreDt * 0.5f;
            if (subPhase_ >= 1.f) subPhase_ -= 1.f;
            const float noise = rng_.bipolar() * ctx.noiseLevel * 0.35f;
            sumL += sub + noise;
            sumR += sub + noise;

            // ---- drive + filter ------------------------------------------------------
            float l = fastTanh(sumL * ctx.driveGain) * ctx.driveMakeup;
            float r = fastTanh(sumR * ctx.driveGain) * ctx.driveMakeup;
            l = filters_[1].lowpass(filters_[0].lowpass(l, coefsA_.a1, coefsA_.a2, coefsA_.a3),
                                    coefsB_.a1, coefsB_.a2, coefsB_.a3);
            r = filters_[3].lowpass(filters_[2].lowpass(r, coefsA_.a1, coefsA_.a2, coefsA_.a3),
                                    coefsB_.a1, coefsB_.a2, coefsB_.a3);

            // ---- envelopes ------------------------------------------------------------
            advanceEnvelopes(ctx);
            const float amp = env_ * kVoiceGain;
            outL[s] += l * amp * panL;
            outR[s] += r * amp * panR;
            dry[s] += (l + r) * 0.5f * amp;
        }

        if (stage_ == Stage::Release && env_ < 1.0e-4f) {
            kill();
        }
    }

private:
    enum class Stage { Idle, Attack, Decay, Release };
    static constexpr float kVoiceGain = 0.3f;

    // Morphing oscillator: 0 sine, 1 triangle, 2 saw, 3 square. All shapes share
    // phase alignment (positive first half) so crossfades never cancel out.
    static inline float osc(float t, float dt, float shape) {
        if (shape < 1.f) {
            const float sine = sinePhase(t);
            const float tri = triangle(t);
            return lerp(sine, tri, shape);
        }
        if (shape < 2.f) {
            return lerp(triangle(t), saw(t, dt), shape - 1.f);
        }
        return lerp(saw(t, dt), square(t, dt), std::min(shape - 2.f, 1.f));
    }

    static inline float triangle(float t) {
        float u = t + 0.25f;
        if (u >= 1.f) u -= 1.f;
        return 1.f - 4.f * std::fabs(u - 0.5f);
    }

    static inline float saw(float t, float dt) {
        float u = t + 0.5f;
        if (u >= 1.f) u -= 1.f;
        return 2.f * u - 1.f - polyBlep(u, dt);
    }

    static inline float square(float t, float dt) {
        float v = t < 0.5f ? 1.f : -1.f;
        float u = t + 0.5f;
        if (u >= 1.f) u -= 1.f;
        v += polyBlep(t, dt);
        v -= polyBlep(u, dt);
        return v * 0.8f;
    }

    inline void advanceEnvelopes(const VoiceContext& ctx) {
        switch (stage_) {
            case Stage::Attack:
                env_ += (1.5f - env_) * ctx.attackCoef;
                if (env_ >= 1.f) {
                    env_ = 1.f;
                    stage_ = Stage::Decay;
                }
                break;
            case Stage::Decay:
                env_ = ctx.sustain + (env_ - ctx.sustain) * ctx.decayCoef;
                break;
            case Stage::Release:
                env_ *= ctx.releaseCoef;
                break;
            case Stage::Idle:
                break;
        }
        if (filterEnvAttack_) {
            filterEnv_ += (1.5f - filterEnv_) * ctx.attackCoef;
            if (filterEnv_ >= 1.f) {
                filterEnv_ = 1.f;
                filterEnvAttack_ = false;
            }
        } else {
            filterEnv_ *= ctx.filterDecayCoef;
        }
    }

    Stage stage_ = Stage::Idle;
    float env_ = 0.f;
    int minGateSamples_ = 0;
    bool pendingRelease_ = false;
    float filterEnv_ = 0.f;
    bool filterEnvAttack_ = false;

    float note_ = 60.f, targetNote_ = 60.f;
    float timbre_ = 0.5f, targetTimbre_ = 0.5f;

    float phases_[kUnison] = {0.f, 0.f, 0.f, 0.f, 0.f};
    float subPhase_ = 0.f;
    float vibratoPhase_ = 0.f;
    float vibratoOnset_ = 0.f;

    Svf filters_[4];
    SvfCoefs coefsA_, coefsB_;
    Random rng_;
};

} // namespace prism
