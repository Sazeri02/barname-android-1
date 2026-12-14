#pragma once

#include <vector>

#include "DspUtil.h"
#include "Params.h"

namespace prism {

constexpr float kInvTwoPi = 0.15915494309189535f;

// Per-callback values shared by every voice, derived from the parameter set.
struct VoiceContext {
    float sampleRate = 48000.f;
    float invSampleRate = 1.f / 48000.f;
    int engine = kEngineAnalog;
    float color = 0.5f;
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
    float pitchOffset = 0.f;        // semitones shared by every voice (tape wow and flutter)
    float pluckRing = 2.f;          // seconds for a plucked string to fall 60 dB at C4

    // Drawbar levels for the organ, already normalised for loudness.
    float organLevels[9] = {};
    // Mallet modes: frequency ratio, 60 dB decay at C4 and strike level.
    float malletRatio[4] = {1.f, 4.f, 10.f, 15.f};
    float malletDecay[4] = {4.f, 1.f, 0.3f, 0.1f};
    float malletAmp[4] = {1.f, 0.3f, 0.1f, 0.05f};
};

// Zero-delay-feedback state variable filter (Zavalishin TPT form).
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
    // Band-pass output; peak gain is 1/k, so scale by k for unity at the centre.
    inline float bandpass(float v0, float a1, float a2, float a3) {
        const float v3 = v0 - ic2;
        const float v1 = a1 * ic1 + a2 * v3;
        const float v2 = ic2 + a2 * ic1 + a3 * v3;
        ic1 = 2.f * v1 - ic1;
        ic2 = 2.f * v2 - ic2;
        return v1;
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

// One voice of the instrument. Every engine shares the same pitch handling,
// drive, low-pass filter, envelopes and panning; only the sound source differs.
//   Analog  five detuned morphing oscillators
//   Keys    two-operator FM electric piano with a struck tine
//   Pluck   Karplus-Strong string
//   Organ   nine drawbars with percussion and key click
//   Mallet  four tuned modes struck like a bar: marimba, vibraphone, bell
//   Choir   unison saws through three vowel formants
class Voice {
public:
    static constexpr int kUnison = 5;
    static constexpr int kControlBlock = 16;
    static constexpr int kStringSize = 4096;

    void init(uint32_t seed) {
        rng_ = Random(seed);
        for (auto& s : string_) s.assign(kStringSize, 0.f);
    }

    bool active() const { return stage_ != Stage::Idle || startDelay_ > 0; }
    bool gate() const {
        if (startDelay_ > 0) return !pendingStartRelease_;
        return (stage_ == Stage::Attack || stage_ == Stage::Decay) && !pendingRelease_;
    }
    float level() const { return stage_ != Stage::Idle ? env_ * std::min(1.f, engineLevel_) : 0.f; }
    float currentNote() const { return note_; }

    // Slot bookkeeping: the trigger sequence last seen for this voice's touch slot.
    uint32_t seenSequence = 0;

    // Starts a note now, or after `delaySamples` (a strummed chord). A voice that
    // is still releasing keeps sounding until the delayed start arrives.
    void trigger(float note, float timbre, float gain, int delaySamples, const VoiceContext& ctx) {
        pendingNote_ = note;
        pendingTimbre_ = timbre;
        pendingGain_ = gain;
        pendingStartRelease_ = false;
        if (delaySamples <= 0) {
            startDelay_ = 0;
            begin(ctx);
        } else {
            startDelay_ = delaySamples;
        }
    }

    void setTarget(float note, float timbre) {
        if (startDelay_ > 0) {
            pendingNote_ = note;
            pendingTimbre_ = timbre;
            return;
        }
        targetNote_ = note;
        targetTimbre_ = timbre;
    }

    void release() {
        if (startDelay_ > 0) {
            pendingStartRelease_ = true;
            return;
        }
        noteOff();
    }

    void kill() {
        stage_ = Stage::Idle;
        env_ = 0.f;
        pendingRelease_ = false;
        minGateSamples_ = 0;
        startDelay_ = 0;
    }

    // Renders up to kControlBlock samples, adding into the output buffers.
    void render(float* outL, float* outR, float* dry, int n, const VoiceContext& ctx) {
        if (startDelay_ > 0) {
            startDelay_ -= n;
            if (startDelay_ <= 0) {
                startDelay_ = 0;
                begin(ctx);
            } else if (stage_ == Stage::Idle) {
                return;
            }
        }
        if (stage_ == Stage::Idle) return;

        // ---- control-rate updates -------------------------------------------------
        if (minGateSamples_ > 0) {
            minGateSamples_ -= n;
            if (minGateSamples_ <= 0 && pendingRelease_) {
                pendingRelease_ = false;
                stage_ = Stage::Release;
            }
        }
        ageSamples_ += n;
        note_ += (targetNote_ - note_) * ctx.glideCoef;
        timbre_ += (targetTimbre_ - timbre_) * 0.25f;

        vibratoPhase_ = wrap01(vibratoPhase_ + ctx.vibratoInc);
        vibratoOnset_ = std::min(1.f, vibratoOnset_ + n * ctx.invSampleRate * 2.2f);
        const float vib = sinePhase(vibratoPhase_) * ctx.vibratoSemis * vibratoOnset_ * vibratoOnset_;

        const float pitch = note_ + vib + ctx.pitchOffset;
        // Very high chord extensions on wide tablets can exceed Nyquist.
        const float baseHz = std::min(noteToHz(pitch), ctx.sampleRate * 0.44f);
        const float centreDt = baseHz * ctx.invSampleRate;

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

        // ---- sound source ------------------------------------------------------------
        float srcL[kControlBlock];
        float srcR[kControlBlock];
        bool addNoise = true;
        switch (engine_) {
            case kEngineKeys: renderKeys(srcL, srcR, n, ctx, centreDt); break;
            case kEnginePluck: renderPluck(srcL, srcR, n, ctx, baseHz); break;
            case kEngineOrgan: renderOrgan(srcL, srcR, n, ctx, centreDt); break;
            case kEngineMallet: renderMallet(srcL, srcR, n, ctx, centreDt); break;
            case kEngineChoir:
                renderChoir(srcL, srcR, n, ctx, centreDt);
                addNoise = false; // breath goes through the formants instead
                break;
            default: renderAnalog(srcL, srcR, n, ctx, centreDt, ctx.shape); break;
        }
        const float gain = kEngineGain[engine_] * gain_;

        for (int s = 0; s < n; ++s) {
            const float sub = sinePhase(subPhase_) * ctx.subLevel * 0.75f;
            subPhase_ += centreDt * 0.5f;
            if (subPhase_ >= 1.f) subPhase_ -= 1.f;
            const float noise = addNoise ? rng_.bipolar() * ctx.noiseLevel * 0.35f : 0.f;
            const float sumL = srcL[s] * gain + sub + noise;
            const float sumR = srcR[s] * gain + sub + noise;

            // ---- drive + filter ------------------------------------------------------
            float l = fastTanh(sumL * ctx.driveGain) * ctx.driveMakeup;
            float r = fastTanh(sumR * ctx.driveGain) * ctx.driveMakeup;
            l = filters_[1].lowpass(filters_[0].lowpass(l, coefsA_.a1, coefsA_.a2, coefsA_.a3),
                                    coefsB_.a1, coefsB_.a2, coefsB_.a3);
            r = filters_[3].lowpass(filters_[2].lowpass(r, coefsA_.a1, coefsA_.a2, coefsA_.a3),
                                    coefsB_.a1, coefsB_.a2, coefsB_.a3);

            // ---- envelopes ------------------------------------------------------------
            advanceEnvelopes(ctx);
            const float amp = env_ * kVoiceGain * velocity_;
            outL[s] += l * amp * panL;
            outR[s] += r * amp * panR;
            dry[s] += (l + r) * 0.5f * amp;
        }

        // Retire voices that have faded out, including struck and plucked notes
        // that died away while the finger was still down.
        const bool settled = stage_ == Stage::Release || stage_ == Stage::Decay;
        const bool oldEnough = ageSamples_ > static_cast<int>(ctx.sampleRate * 0.12f);
        if (settled && oldEnough && env_ * engineLevel_ < 1.0e-4f) {
            kill();
        }
    }

private:
    enum class Stage { Idle, Attack, Decay, Release };
    static constexpr float kVoiceGain = 0.3f;
    // Level-matches each engine to the analog saw at the same settings.
    static constexpr float kEngineGain[kEngineCount] = {1.f, 0.72f, 1.25f, 0.78f, 0.95f, 0.9f};

    void begin(const VoiceContext& ctx) {
        const bool wasIdle = stage_ == Stage::Idle;
        const float note = pendingNote_;
        const float timbre = pendingTimbre_;
        const bool engineChanged = engine_ != ctx.engine;
        engine_ = ctx.engine;
        const bool fresh = wasIdle || engineChanged;

        targetNote_ = note;
        note_ = note;
        targetTimbre_ = timbre;
        velocity_ = pendingGain_;
        gain_ = 1.f;
        if (fresh) {
            timbre_ = timbre;
            env_ = 0.f;
            for (auto& f : filters_) f.reset();
            for (auto& f : formants_) f.reset();
            choirInPow_ = choirOutPow_ = 0.f;
            choirGain_ = 2.f;
            for (int i = 0; i < kUnison; ++i) {
                // Centre oscillator starts at zero phase for a clean attack;
                // the detuned ones are scattered so the stack sounds wide.
                phases_[i] = (i == 2) ? 0.f : rng_.uniform();
            }
            subPhase_ = 0.f;
            vibratoPhase_ = 0.f;
            for (int k = 0; k < 4; ++k) {
                modePhase_[k] = 0.f;
                modeAmp_[k] = 0.f;
            }
            organPhase_[0] = organPhase_[1] = 0.f;
            keysBody_ = 0.f;
            for (auto& s : string_) std::fill(s.begin(), s.end(), 0.f);
            lossPrev_[0] = lossPrev_[1] = 0.f;
            pluckLevel_ = 0.f;
        }
        onset(ctx, timbre);

        ageSamples_ = 0;
        filterEnv_ = 0.f;
        filterEnvAttack_ = true;
        vibratoOnset_ = 0.f;
        stage_ = Stage::Attack;
        pendingRelease_ = false;
        // Even the shortest tap is held long enough to be heard.
        minGateSamples_ = static_cast<int>(ctx.sampleRate * 0.03f);
        if (pendingStartRelease_) {
            pendingStartRelease_ = false;
            noteOff();
        }
    }

    // Engine-specific strike: what happens at the instant a note begins.
    void onset(const VoiceContext& ctx, float timbre) {
        const float hardness = 0.3f + 0.7f * timbre;
        switch (engine_) {
            case kEngineKeys:
                keysBody_ = std::max(keysBody_, 1.f);
                keysIndexEnv_ = 1.f;
                keysTine_ = 0.55f + 0.45f * hardness;
                engineLevel_ = 1.f;
                break;
            case kEnginePluck: {
                exciteRemaining_ = static_cast<int>(ctx.sampleRate / noteToHz(note_)) + 1;
                exciteStep_ = 1.f / static_cast<float>(exciteRemaining_);
                exciteLp_ = 0.f;
                exciteAmp_ = 0.65f + 0.5f * hardness;
                engineLevel_ = 1.f;
                break;
            }
            case kEngineOrgan:
                percussion_ = 1.f;
                clickRemaining_ = static_cast<int>(ctx.sampleRate * 0.006f);
                engineLevel_ = 1.f;
                break;
            case kEngineMallet: {
                float h = 1.f;
                for (int k = 0; k < 4; ++k) {
                    modeAmp_[k] = modeAmp_[k] * 0.35f + ctx.malletAmp[k] * h;
                    h *= 0.45f + 0.75f * hardness;
                }
                thump_ = 0.22f * hardness;
                engineLevel_ = 1.f;
                break;
            }
            default:
                engineLevel_ = 1.f;
                break;
        }
    }

    void noteOff() {
        if (stage_ == Stage::Idle) return;
        if (minGateSamples_ > 0) {
            pendingRelease_ = true;
            return;
        }
        stage_ = Stage::Release;
    }

    // ---- Analog: morphing unison stack ------------------------------------------------
    void renderAnalog(float* outL, float* outR, int n, const VoiceContext& ctx, float centreDt, float shape) {
        float dts[kUnison];
        const float spreadRatio = std::exp2(ctx.spreadCents * (1.f / 1200.f));
        static constexpr float kDetune[kUnison] = {-1.f, -0.42f, 0.f, 0.47f, 1.f};
        for (int i = 0; i < kUnison; ++i) {
            dts[i] = centreDt * std::pow(spreadRatio, kDetune[i]);
        }
        const bool unison = ctx.unisonSideGain > 0.0005f;
        static constexpr float kUniPanL[kUnison] = {1.f, 0.25f, 0.7071f, 0.9f, 0.2f};
        static constexpr float kUniPanR[kUnison] = {0.2f, 0.9f, 0.7071f, 0.25f, 1.f};
        const float sideGain = ctx.unisonSideGain;

        for (int s = 0; s < n; ++s) {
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
            outL[s] = sumL;
            outR[s] = sumR;
        }
    }

    // ---- Keys: FM electric piano --------------------------------------------------------
    void renderKeys(float* outL, float* outR, int n, const VoiceContext& ctx, float dt) {
        const float blockSeconds = n * ctx.invSampleRate;
        // Higher notes ring for less time, like real tines.
        const float keyScale = std::exp2(-(note_ - 60.f) / 24.f);
        keysBody_ *= std::exp(-blockSeconds / (1.4f * keyScale));
        keysIndexEnv_ *= std::exp(-blockSeconds / 0.32f);
        keysTine_ *= std::exp(-blockSeconds / (0.09f + 0.06f * keyScale));
        engineLevel_ = keysBody_;

        // Modulation index: Color sets the bark, touch height plays it like velocity.
        const float tame = clampf(1.45f - (note_ - 48.f) / 40.f, 0.35f, 1.45f);
        const float index = (0.25f + 2.6f * ctx.color) * (0.3f + 0.9f * timbre_) *
                            (0.32f + 0.68f * keysIndexEnv_) * tame * clampf((0.24f - dt) * 6.f, 0.f, 1.f);
        // The tine sits 14 partials up; fade it before it folds over Nyquist.
        const float tineHz = dt * 15.f;
        const float tineFade = clampf((0.45f - tineHz) * 10.f, 0.f, 1.f);
        const float tine = keysTine_ * (0.12f + 0.3f * ctx.color) * tineFade;
        const float body = keysBody_;

        const bool stereo = ctx.spreadCents > 0.05f;
        const float dt2 = dt * std::exp2(ctx.spreadCents * 0.5f * (1.f / 1200.f));
        float ph = phases_[2];
        float ph2 = phases_[3];
        for (int s = 0; s < n; ++s) {
            const float m = sinePhase(ph);
            const float b = sinePhase(wrap01(ph + index * m * kInvTwoPi));
            const float tm = sinePhase(wrap01(ph * 14.f));
            const float t = sinePhase(wrap01(ph + 1.3f * tm * kInvTwoPi));
            const float left = b * body + t * tine;
            float right = left;
            if (stereo) {
                const float m2 = sinePhase(ph2);
                right = sinePhase(wrap01(ph2 + index * m2 * kInvTwoPi)) * body + t * tine;
                ph2 += dt2;
                if (ph2 >= 1.f) ph2 -= 1.f;
            }
            outL[s] = left;
            outR[s] = right;
            ph += dt;
            if (ph >= 1.f) ph -= 1.f;
        }
        phases_[2] = ph;
        phases_[3] = stereo ? ph2 : ph;
    }

    // ---- Pluck: Karplus-Strong string ---------------------------------------------------
    inline float stringRead(const std::vector<float>& buf, float delay) const {
        const int whole = static_cast<int>(delay);
        const float t = delay - static_cast<float>(whole);
        constexpr int mask = kStringSize - 1;
        const float xm1 = buf[static_cast<size_t>((stringWrite_ - whole + 1) & mask)];
        const float x0 = buf[static_cast<size_t>((stringWrite_ - whole) & mask)];
        const float x1 = buf[static_cast<size_t>((stringWrite_ - whole - 1) & mask)];
        const float x2 = buf[static_cast<size_t>((stringWrite_ - whole - 2) & mask)];
        const float c1 = 0.5f * (x1 - xm1);
        const float c2 = xm1 - 2.5f * x0 + 2.f * x1 - 0.5f * x2;
        const float c3 = 0.5f * (x2 - xm1) + 1.5f * (x0 - x1);
        return ((c3 * t + c2) * t + c1) * t + x0;
    }

    void renderPluck(float* outL, float* outR, int n, const VoiceContext& ctx, float hz) {
        const float bright = clampf(ctx.color * 0.85f + (timbre_ - 0.5f) * 0.5f, 0.f, 1.f);
        const float lossB = 0.5f - 0.44f * bright;         // one-zero loss filter tap
        const float exciteCoef = 0.06f + 0.92f * bright * bright;
        const float exciteNorm = std::min(2.5f, std::sqrt((2.f - exciteCoef) / exciteCoef) * 0.55f);

        const float maxDelay = static_cast<float>(kStringSize - 8);
        float period = clampf(ctx.sampleRate / hz, 4.f, maxDelay);
        const float delay1 = clampf(period - lossB, 2.f, maxDelay);
        const bool stereo = ctx.spreadCents > 0.05f;
        const float period2 = clampf(period / std::exp2(ctx.spreadCents * 0.5f * (1.f / 1200.f)), 4.f, maxDelay);
        const float delay2 = clampf(period2 - lossB, 2.f, maxDelay);

        const float ring = clampf(ctx.pluckRing * std::exp2(-(note_ - 60.f) / 36.f), 0.08f, 30.f);
        const float loop1 = std::exp(-6.9078f * period / (ctx.sampleRate * ring));
        const float loop2 = std::exp(-6.9078f * period2 / (ctx.sampleRate * ring));

        auto& a = string_[0];
        auto& b = string_[1];
        constexpr int mask = kStringSize - 1;
        float peak = 0.f;
        for (int s = 0; s < n; ++s) {
            float excite = 0.f;
            if (exciteRemaining_ > 0) {
                --exciteRemaining_;
                exciteLp_ += (rng_.bipolar() - exciteLp_) * exciteCoef;
                // A random burst alone can nearly cancel the fundamental.
                // Give the string a repeatable initial displacement, with
                // more pick noise as the player moves up the key.
                const float phase = exciteRemaining_ * exciteStep_;
                const float body = 0.42f * sinePhase(phase);
                const float pick = exciteLp_ * exciteNorm * (0.55f + 0.4f * bright);
                excite = (body + pick) * exciteAmp_;
            }
            const float y1 = stringRead(a, delay1);
            const float v1 = (1.f - lossB) * y1 + lossB * lossPrev_[0];
            lossPrev_[0] = y1;
            a[static_cast<size_t>(stringWrite_)] = v1 * loop1 + excite;
            float y2 = y1;
            if (stereo) {
                y2 = stringRead(b, delay2);
                const float v2 = (1.f - lossB) * y2 + lossB * lossPrev_[1];
                lossPrev_[1] = y2;
                b[static_cast<size_t>(stringWrite_)] = v2 * loop2 + excite;
            }
            stringWrite_ = (stringWrite_ + 1) & mask;
            outL[s] = y1;
            outR[s] = y2;
            peak = std::max(peak, std::fabs(y1));
        }
        pluckLevel_ = std::max(peak, pluckLevel_ * 0.97f);
        engineLevel_ = std::min(1.f, pluckLevel_ * 3.f);
    }

    // ---- Organ: drawbars, percussion and key click -------------------------------------
    void renderOrgan(float* outL, float* outR, int n, const VoiceContext& ctx, float dt) {
        // Drawbar footages as multiples of the 16' sub-octave:
        // 16', 5 1/3', 8', 4', 2 2/3', 2', 1 3/5', 1 1/3', 1'.
        static constexpr float kMult[9] = {1.f, 3.f, 2.f, 4.f, 6.f, 8.f, 10.f, 12.f, 16.f};
        const float subDt = dt * 0.5f;
        float levels[9];
        int active[9];
        int count = 0;
        const float upper = 0.55f + 0.9f * timbre_;
        percussion_ *= std::exp(-n * ctx.invSampleRate / 0.2f);
        for (int k = 0; k < 9; ++k) {
            float level = ctx.organLevels[k] * (k >= 5 ? upper : 1.f);
            if (k == 4) level += percussion_ * (0.08f + 0.42f * timbre_);
            if (kMult[k] * subDt >= 0.45f || level < 1.0e-4f) continue;
            levels[count] = level;
            active[count] = k;
            ++count;
        }
        const bool stereo = ctx.spreadCents > 0.05f;
        const float subDt2 = subDt * std::exp2(ctx.spreadCents * 0.4f * (1.f / 1200.f));
        float ph = organPhase_[0];
        float ph2 = organPhase_[1];
        const float clickGain = 0.35f;
        const float clickLen = ctx.sampleRate * 0.006f;
        for (int s = 0; s < n; ++s) {
            float left = 0.f;
            float right = 0.f;
            for (int i = 0; i < count; ++i) {
                const float m = kMult[active[i]];
                left += levels[i] * sinePhase(wrap01(m * ph));
                if (stereo) right += levels[i] * sinePhase(wrap01(m * ph2));
            }
            if (!stereo) right = left;
            if (clickRemaining_ > 0) {
                const float e = static_cast<float>(clickRemaining_) / clickLen;
                const float c = rng_.bipolar() * clickGain * e * e;
                left += c;
                right += c;
                --clickRemaining_;
            }
            outL[s] = left;
            outR[s] = right;
            ph += subDt;
            if (ph >= 1.f) ph -= 1.f;
            ph2 += subDt2;
            if (ph2 >= 1.f) ph2 -= 1.f;
        }
        organPhase_[0] = ph;
        organPhase_[1] = stereo ? ph2 : ph;
    }

    // ---- Mallet: four struck modes --------------------------------------------------------
    void renderMallet(float* outL, float* outR, int n, const VoiceContext& ctx, float dt) {
        const float keyScale = std::exp2(-(note_ - 60.f) / 24.f);
        float dts[4];
        float band[4];
        float decay[4];
        for (int k = 0; k < 4; ++k) {
            const float rate = dt * ctx.malletRatio[k];
            band[k] = clampf((0.48f - rate) / 0.1f, 0.f, 1.f);
            dts[k] = wrap01(rate);
            const float t60 = std::max(0.02f, ctx.malletDecay[k] * keyScale);
            decay[k] = std::exp(-6.9078f / (t60 * ctx.sampleRate));
        }
        // Spread fans the overtones across the stereo field.
        const float width = clampf(ctx.spreadCents / 24.f, 0.f, 1.f);
        static constexpr float kModePan[4] = {0.f, -0.8f, 0.8f, -0.4f};
        const float thumpDecay = std::exp(-1.f / (0.004f * ctx.sampleRate));
        for (int s = 0; s < n; ++s) {
            float left = 0.f;
            float right = 0.f;
            for (int k = 0; k < 4; ++k) {
                if (modeAmp_[k] < 1.0e-6f) continue;
                const float v = sinePhase(modePhase_[k]) * modeAmp_[k] * band[k];
                const float p = kModePan[k] * width;
                left += v * (1.f - p);
                right += v * (1.f + p);
                modePhase_[k] += dts[k];
                if (modePhase_[k] >= 1.f) modePhase_[k] -= 1.f;
                modeAmp_[k] *= decay[k];
            }
            if (thump_ > 1.0e-5f) {
                exciteLp_ += (rng_.bipolar() - exciteLp_) * 0.25f;
                left += exciteLp_ * thump_;
                right += exciteLp_ * thump_;
                thump_ *= thumpDecay;
            }
            outL[s] = left;
            outR[s] = right;
        }
        engineLevel_ = modeAmp_[0] + modeAmp_[1] + modeAmp_[2] + modeAmp_[3] + thump_;
    }

    // ---- Choir: saws through vowel formants -----------------------------------------------
    void renderChoir(float* outL, float* outR, int n, const VoiceContext& ctx, float dt) {
        renderAnalog(outL, outR, n, ctx, dt, 2.f);
        // Vowels from dark to bright: oo, oh, ah, eh, ee. Height opens the vowel.
        static constexpr float kF[5][3] = {
            {320.f, 800.f, 2400.f}, {450.f, 830.f, 2800.f}, {730.f, 1150.f, 2700.f},
            {530.f, 1750.f, 2500.f}, {300.f, 2200.f, 3000.f}};
        static constexpr float kG[5][3] = {
            {1.f, 0.35f, 0.08f}, {1.f, 0.5f, 0.12f}, {1.f, 0.62f, 0.22f},
            {1.f, 0.5f, 0.24f}, {1.f, 0.32f, 0.26f}};
        static constexpr float kBw[3] = {140.f, 170.f, 240.f};
        const float v = clampf(ctx.color * 4.f + (timbre_ - 0.5f) * 1.6f, 0.f, 4.f);
        const int i0 = std::min(3, static_cast<int>(v));
        const float t = v - static_cast<float>(i0);
        float gains[3];
        float ks[3];
        SvfCoefs coefs[3];
        const float nyq = ctx.sampleRate * 0.45f;
        for (int b = 0; b < 3; ++b) {
            const float f = std::min(nyq, lerp(kF[i0][b], kF[i0 + 1][b], t));
            gains[b] = lerp(kG[i0][b], kG[i0 + 1][b], t);
            ks[b] = kBw[b] / f;
            coefs[b].set(std::tan(kPi * f * ctx.invSampleRate), ks[b]);
        }
        const float breath = 0.03f + ctx.noiseLevel * 0.6f;
        float inPow = 0.f;
        float outPow = 0.f;
        for (int s = 0; s < n; ++s) {
            const float air = rng_.bipolar() * breath;
            const float inL = outL[s] + air;
            const float inR = outR[s] + air;
            float left = 0.f;
            float right = 0.f;
            for (int b = 0; b < 3; ++b) {
                const SvfCoefs& c = coefs[b];
                left += formants_[b].bandpass(inL, c.a1, c.a2, c.a3) * ks[b] * gains[b];
                right += formants_[b + 3].bandpass(inR, c.a1, c.a2, c.a3) * ks[b] * gains[b];
            }
            inPow += inL * inL;
            outPow += left * left;
            outL[s] = left * choirGain_;
            outR[s] = right * choirGain_;
        }
        // How much a formant passes depends on where the harmonics fall, so a
        // slow loudness match keeps every note and vowel at an even level. The
        // ratio is taken before the envelope, so it never pumps.
        const float coef = std::min(1.f, n * ctx.invSampleRate / 0.06f);
        choirInPow_ += (inPow - choirInPow_) * coef;
        choirOutPow_ += (outPow - choirOutPow_) * coef;
        if (choirOutPow_ > 1.0e-9f) {
            const float target = clampf(std::sqrt(choirInPow_ / choirOutPow_), 0.6f, 5.f);
            choirGain_ += (target - choirGain_) * std::min(1.f, coef * 2.f);
        }
        engineLevel_ = 1.f;
    }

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
    int engine_ = kEngineAnalog;
    float env_ = 0.f;
    int minGateSamples_ = 0;
    bool pendingRelease_ = false;
    float filterEnv_ = 0.f;
    bool filterEnvAttack_ = false;
    int ageSamples_ = 0;
    float engineLevel_ = 1.f;
    float velocity_ = 1.f;
    float gain_ = 1.f;

    // A trigger waiting for its strum delay.
    int startDelay_ = 0;
    float pendingNote_ = 60.f;
    float pendingTimbre_ = 0.5f;
    float pendingGain_ = 1.f;
    bool pendingStartRelease_ = false;

    float note_ = 60.f, targetNote_ = 60.f;
    float timbre_ = 0.5f, targetTimbre_ = 0.5f;

    float phases_[kUnison] = {0.f, 0.f, 0.f, 0.f, 0.f};
    float subPhase_ = 0.f;
    float vibratoPhase_ = 0.f;
    float vibratoOnset_ = 0.f;

    // Keys
    float keysBody_ = 0.f;
    float keysIndexEnv_ = 0.f;
    float keysTine_ = 0.f;
    // Pluck
    std::vector<float> string_[2];
    int stringWrite_ = 0;
    float lossPrev_[2] = {0.f, 0.f};
    int exciteRemaining_ = 0;
    float exciteStep_ = 0.f;
    float exciteLp_ = 0.f;
    float exciteAmp_ = 1.f;
    float pluckLevel_ = 0.f;
    // Organ
    float organPhase_[2] = {0.f, 0.f};
    float percussion_ = 0.f;
    int clickRemaining_ = 0;
    // Mallet
    float modePhase_[4] = {0.f, 0.f, 0.f, 0.f};
    float modeAmp_[4] = {0.f, 0.f, 0.f, 0.f};
    float thump_ = 0.f;
    // Choir
    Svf formants_[6];
    float choirInPow_ = 0.f;
    float choirOutPow_ = 0.f;
    float choirGain_ = 2.f;

    Svf filters_[4];
    SvfCoefs coefsA_, coefsB_;
    Random rng_;
};

} // namespace prism
