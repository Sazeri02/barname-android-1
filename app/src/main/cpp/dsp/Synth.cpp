#include "Synth.h"

namespace prism {

namespace {
constexpr int kScopeMask = Synth::kScopeSize - 1;
}

Synth::Synth() {
    for (int i = 0; i < kParamCount; ++i) {
        params_[i].store(kParamDefaults[i], std::memory_order_relaxed);
        snapshot_[i] = kParamDefaults[i];
    }
    for (int i = 0; i < kSlots; ++i) {
        voices_[i].init(0x1234567u + static_cast<uint32_t>(i) * 7919u);
        levels_[i].store(0.f, std::memory_order_relaxed);
    }
    for (auto& s : scope_) s.store(0.f, std::memory_order_relaxed);
    prepare(48000.f);
}

void Synth::prepare(float sampleRate) {
    sampleRate_ = sampleRate;
    ctx_.sampleRate = sampleRate;
    ctx_.invSampleRate = 1.f / sampleRate;
    tremolo_.prepare(sampleRate);
    tape_.prepare(sampleRate);
    chorus_.prepare(sampleRate);
    delay_.prepare(sampleRate);
    reverb_.prepare(sampleRate);
    limiter_.prepare(sampleRate);
    for (auto& v : voices_) v.kill();
    updateContext();
}

void Synth::setParam(int id, float value) {
    if (id < 0 || id >= kParamCount) return;
    params_[id].store(value, std::memory_order_relaxed);
}

float Synth::param(int id) const {
    if (id < 0 || id >= kParamCount) return 0.f;
    return params_[id].load(std::memory_order_relaxed);
}

void Synth::noteOn(int slot, float note, float timbre, float delaySeconds, float gain) {
    if (slot < 0 || slot >= kSlots) return;
    Slot& s = slots_[slot];
    s.note.store(note, std::memory_order_relaxed);
    s.timbre.store(timbre, std::memory_order_relaxed);
    s.delay.store(clampf(delaySeconds, 0.f, 1.f), std::memory_order_relaxed);
    s.gain.store(clampf(gain, 0.f, 1.f), std::memory_order_relaxed);
    s.gate.store(true, std::memory_order_release);
    s.sequence.fetch_add(1, std::memory_order_release);
}

void Synth::noteMove(int slot, float note, float timbre) {
    if (slot < 0 || slot >= kSlots) return;
    Slot& s = slots_[slot];
    s.note.store(note, std::memory_order_relaxed);
    s.timbre.store(timbre, std::memory_order_relaxed);
}

void Synth::noteOff(int slot) {
    if (slot < 0 || slot >= kSlots) return;
    slots_[slot].gate.store(false, std::memory_order_release);
}

void Synth::allNotesOff() {
    for (auto& s : slots_) s.gate.store(false, std::memory_order_release);
}

void Synth::updateContext() {
    const float* p = snapshot_;
    const float fs = sampleRate_;
    VoiceContext& c = ctx_;

    c.engine = static_cast<int>(std::lrint(clampf(p[kEngine], 0.f, static_cast<float>(kEngineCount - 1))));
    c.color = clampf(p[kColor], 0.f, 1.f);
    c.shape = clampf(p[kShape], 0.f, 3.f);

    const float spread = clampf(p[kSpread], 0.f, 1.f);
    c.spreadCents = std::pow(spread, 1.5f) * 48.f;
    c.unisonSideGain = spread > 0.001f ? std::min(1.f, spread * 3.5f) * 0.85f : 0.f;
    const float side2 = c.unisonSideGain * c.unisonSideGain;
    c.unisonNorm = std::sqrt(0.5f / (0.5f + 1.9125f * side2));

    c.subLevel = clampf(p[kSub], 0.f, 1.f);
    c.noiseLevel = clampf(p[kNoise], 0.f, 1.f);

    c.cutoffNote = hzToNote(clampf(p[kCutoff], 20.f, 20000.f));
    c.resonanceK = 2.f - 1.88f * clampf(p[kResonance], 0.f, 1.f);
    c.filterEnvOctaves = clampf(p[kFilterEnv], 0.f, 1.f) * 6.f;
    c.touchOctaves = clampf(p[kTouchDepth], 0.f, 1.f) * 3.f;

    c.driveGain = 1.f + clampf(p[kDrive], 0.f, 1.f) * 6.f;
    c.driveMakeup = 1.f / std::sqrt(c.driveGain);

    const float attack = std::max(0.001f, p[kAttack]);
    c.attackCoef = 1.f - std::exp(-1.0986123f / (attack * fs)); // ln(3): reaches 1.0 at `attack`
    c.decayCoef = std::exp(-4.6f / (std::max(0.005f, p[kDecay]) * fs));
    c.sustain = clampf(p[kSustain], 0.f, 1.f);
    c.releaseCoef = std::exp(-6.9f / (std::max(0.005f, p[kRelease]) * fs));
    c.filterDecayCoef = std::exp(-4.6f / (std::max(0.005f, p[kFilterDecay]) * fs));

    const float glideTau = std::max(0.0015f, p[kGlide] / 3.f);
    c.glideCoef = 1.f - std::exp(-static_cast<float>(Voice::kControlBlock) / (glideTau * fs));
    c.vibratoInc = p[kVibratoRate] * static_cast<float>(Voice::kControlBlock) / fs;
    c.vibratoSemis = clampf(p[kVibratoDepth], 0.f, 1.f) * 0.5f;
    c.pluckRing = std::max(0.08f, p[kDecay] * 2.5f);

    // Organ registrations, morphed by Color: soft flute, jazz, gospel, bright, full.
    static constexpr float kRegistrations[5][9] = {
        {0, 0, 8, 5, 0, 0, 0, 0, 0},
        {8, 8, 8, 0, 0, 0, 0, 0, 0},
        {8, 8, 8, 8, 0, 0, 0, 0, 2},
        {8, 6, 8, 8, 6, 5, 0, 3, 6},
        {8, 8, 8, 8, 8, 8, 8, 8, 8},
    };
    {
        const float pos = c.color * 4.f;
        const int i = std::min(3, static_cast<int>(pos));
        const float t = pos - static_cast<float>(i);
        float energy = 0.f;
        for (int k = 0; k < 9; ++k) {
            const float level = lerp(kRegistrations[i][k], kRegistrations[i + 1][k], t) / 8.f;
            c.organLevels[k] = level;
            energy += level * level;
        }
        const float norm = 0.9f / std::sqrt(std::max(0.25f, energy));
        for (float& level : c.organLevels) level *= norm;
    }

    // Mallet materials, morphed by Color: marimba, vibraphone, bell.
    static constexpr float kRatio[3][4] = {
        {1.f, 3.99f, 9.33f, 17.2f}, {1.f, 4.f, 10.f, 15.6f}, {1.f, 2.756f, 5.404f, 8.933f}};
    static constexpr float kDecay[3][4] = {
        {1.1f, 0.26f, 0.09f, 0.04f}, {5.5f, 1.8f, 0.55f, 0.2f}, {6.f, 3.4f, 1.8f, 1.f}};
    static constexpr float kAmp[3][4] = {
        {1.f, 0.32f, 0.14f, 0.05f}, {1.f, 0.26f, 0.1f, 0.04f}, {1.f, 0.55f, 0.32f, 0.18f}};
    {
        const float pos = c.color * 2.f;
        const int i = std::min(1, static_cast<int>(pos));
        const float t = pos - static_cast<float>(i);
        for (int k = 0; k < 4; ++k) {
            c.malletRatio[k] = lerp(kRatio[i][k], kRatio[i + 1][k], t);
            c.malletDecay[k] = lerp(kDecay[i][k], kDecay[i + 1][k], t);
            c.malletAmp[k] = lerp(kAmp[i][k], kAmp[i + 1][k], t);
        }
    }
}

void Synth::pollSlots() {
    for (int i = 0; i < kSlots; ++i) {
        Slot& slot = slots_[i];
        Voice& voice = voices_[i];
        const uint32_t sequence = slot.sequence.load(std::memory_order_acquire);
        const bool gate = slot.gate.load(std::memory_order_acquire);
        const float note = slot.note.load(std::memory_order_relaxed);
        const float timbre = slot.timbre.load(std::memory_order_relaxed);
        if (sequence != voice.seenSequence) {
            voice.seenSequence = sequence;
            const float delay = slot.delay.load(std::memory_order_relaxed);
            const float gain = slot.gain.load(std::memory_order_relaxed);
            voice.trigger(note, timbre, gain, static_cast<int>(delay * sampleRate_), ctx_);
        }
        if (gate) {
            voice.setTarget(note, timbre);
        } else if (voice.gate()) {
            voice.release();
        }
    }
}

void Synth::render(float* out, int frames) {
    ScopedFlushDenormals ftz;

    for (int i = 0; i < kParamCount; ++i) {
        snapshot_[i] = params_[i].load(std::memory_order_relaxed);
    }
    updateContext();
    reverb_.setSize(clampf(snapshot_[kReverbSize], 0.f, 1.f));
    pollSlots();

    delay_.setTone(clampf(snapshot_[kDelayTone], 450.f, 14000.f));
    reverb_.setAir(clampf(snapshot_[kAir], 800.f, 16000.f));
    const float chorusRate = clampf(snapshot_[kChorusRate], 0.05f, 2.f);
    const float width = clampf(snapshot_[kWidth], 0.f, 1.5f);
    const float fx = clampf(snapshot_[kFx], 0.f, 1.f);
    const float mixCoef = onePoleCoef(0.008f, sampleRate_);
    const float chorusMix = clampf(snapshot_[kChorus], 0.f, 1.f);
    const float delayTime = clampf(snapshot_[kDelayTime], 0.02f, 2.f);
    const float delayFeedback = clampf(snapshot_[kDelayFeedback], 0.f, 0.92f);
    const float delayMix = clampf(snapshot_[kDelayMix], 0.f, 1.f);
    const float reverbMix = clampf(snapshot_[kReverbMix], 0.f, 1.f);
    const float tremolo = clampf(snapshot_[kTremolo], 0.f, 1.f);
    const float tremoloRate = clampf(snapshot_[kTremoloRate], 0.1f, 12.f);
    const float shimmer = clampf(snapshot_[kShimmer], 0.f, 1.f);
    const float tape = clampf(snapshot_[kTape], 0.f, 1.f);
    const float volume = clampf(snapshot_[kVolume], 0.f, 1.f);
    const float volumeTarget = volume * volume * 1.5f;
    const float volumeCoef = onePoleCoef(0.02f, sampleRate_);

    float peak = 0.f;
    int write = scopeWrite_.load(std::memory_order_relaxed);
    int done = 0;
    while (done < frames) {
        const int n = std::min(Voice::kControlBlock, frames - done);

        // Tape: slow wow, quick flutter and a wandering drift, shared by every voice.
        if (tape > 0.0005f) {
            const float dt = static_cast<float>(n) / sampleRate_;
            wowPhase_ = wrap01(wowPhase_ + 0.52f * dt);
            flutterPhase_ = wrap01(flutterPhase_ + 6.1f * dt);
            if (tapeRng_.uniform() < dt * 1.5f) driftTarget_ = tapeRng_.bipolar();
            drift_ += (driftTarget_ - drift_) * std::min(1.f, dt * 0.8f);
            ctx_.pitchOffset = tape * fx_ * (0.17f * sinePhase(wowPhase_) + 0.035f * sinePhase(flutterPhase_) +
                                       0.06f * drift_);
        } else {
            ctx_.pitchOffset = 0.f;
        }

        float l[Voice::kControlBlock] = {};
        float r[Voice::kControlBlock] = {};
        float dry[Voice::kControlBlock] = {};
        for (auto& v : voices_) {
            if (v.active()) v.render(l, r, dry, n, ctx_);
        }
        for (int i = 0; i < n; ++i) {
            scope_[write].store(dry[i], std::memory_order_relaxed);
            write = (write + 1) & kScopeMask;

            float left = l[i];
            float right = r[i];
            // Smooth live fader moves at sample rate. Both paths have the
            // same fixed rotor latency, even during a full rack bypass.
            fx_ += (fx - fx_) * mixCoef;
            width_ += (width - width_) * mixCoef;
            chorusMix_ += (chorusMix - chorusMix_) * mixCoef;
            delayMix_ += (delayMix - delayMix_) * mixCoef;
            roomMix_ += (reverbMix - roomMix_) * mixCoef;
            shimmer_ += (shimmer - shimmer_) * mixCoef;
            tremolo_.process(left, right, tremolo * fx_, tremoloRate);
            const float directL = left, directR = right;
            chorus_.process(left, right, chorusMix_, chorusRate);
            delay_.process(left, right, delayTime, delayFeedback, delayMix_);
            float wl, wr;
            reverb_.process(left, right, wl, wr, shimmer_);
            left += wl * roomMix_;
            right += wr * roomMix_;
            tape_.process(left, right, tape);
            const float side = 0.5f * (left - right) * (width_ - 1.f);
            left = lerp(directL, left + side, fx_);
            right = lerp(directR, right - side, fx_);
            volumeSmooth_ += (volumeTarget - volumeSmooth_) * volumeCoef;
            left *= volumeSmooth_;
            right *= volumeSmooth_;
            limiter_.process(left, right);

            float* frame = out + 2 * (done + i);
            frame[0] = left;
            frame[1] = right;
            peak = std::max(peak, std::max(std::fabs(left), std::fabs(right)));
        }
        done += n;
    }
    scopeWrite_.store(write, std::memory_order_release);

    for (int i = 0; i < kSlots; ++i) {
        levels_[i].store(voices_[i].level(), std::memory_order_relaxed);
    }
    outputPeak_.store(peak, std::memory_order_relaxed);
}

int Synth::readScope(float* dest, int count) const {
    if (count > kScopeSize) count = kScopeSize;
    if (count <= 0) return 0;
    const int write = scopeWrite_.load(std::memory_order_acquire);
    const int start = (write - count) & kScopeMask;
    for (int i = 0; i < count; ++i) {
        dest[i] = scope_[(start + i) & kScopeMask].load(std::memory_order_relaxed);
    }
    return count;
}

void Synth::readLevels(float* dest, int count) const {
    if (count > kSlots) count = kSlots;
    for (int i = 0; i < count; ++i) {
        dest[i] = levels_[i].load(std::memory_order_relaxed);
    }
}

} // namespace prism
