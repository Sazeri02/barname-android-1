#pragma once

#include <atomic>
#include <cstdint>

#include "Effects.h"
#include "Params.h"
#include "Voice.h"

namespace prism {

// The complete instrument: one voice per touch slot plus the effect chain.
//
// Threading: every public setter is wait-free and may be called from the UI
// thread while render() runs on the audio thread. Touch slots are published
// through atomics; a per-slot trigger sequence lets the audio thread notice a
// press even when the finger was lifted again within the same callback.
class Synth {
public:
    static constexpr int kSlots = 24;
    static constexpr int kScopeSize = 4096;

    Synth();

    // Not real-time safe: allocates delay lines. Call while no audio is rendering.
    void prepare(float sampleRate);
    float sampleRate() const { return sampleRate_; }

    // Interleaved stereo float output.
    void render(float* interleaved, int frames);

    void setParam(int id, float value);
    float param(int id) const;

    // `delaySeconds` postpones the start (a strummed chord); `gain` scales the
    // note so a chord of several voices sits at the level of a single one.
    void noteOn(int slot, float note, float timbre, float delaySeconds = 0.f, float gain = 1.f);
    void noteMove(int slot, float note, float timbre);
    void noteOff(int slot);
    void allNotesOff();

    // Copies the newest `count` samples of the dry voice mix (oldest first).
    int readScope(float* dest, int count) const;
    // Per-slot envelope level, 0 when the slot's voice is silent.
    void readLevels(float* dest, int count) const;
    float outputPeak() const { return outputPeak_.load(std::memory_order_relaxed); }

private:
    struct Slot {
        std::atomic<float> note{60.f};
        std::atomic<float> timbre{0.5f};
        std::atomic<float> delay{0.f};
        std::atomic<float> gain{1.f};
        std::atomic<bool> gate{false};
        std::atomic<uint32_t> sequence{0};
    };

    void updateContext();
    void pollSlots();

    float sampleRate_ = 48000.f;
    std::atomic<float> params_[kParamCount];
    float snapshot_[kParamCount] = {};
    Slot slots_[kSlots];

    Voice voices_[kSlots];
    VoiceContext ctx_;
    Tremolo tremolo_;
    Chorus chorus_;
    PingPongDelay delay_;
    Reverb reverb_;
    Tape tape_;
    Limiter limiter_;
    float chorusMix_ = 0.f, delayMix_ = 0.f, roomMix_ = 0.f;
    float width_ = 1.f, fx_ = 1.f, shimmer_ = 0.f;
    float volumeSmooth_ = 0.8f;

    // Tape wow and flutter, applied to every voice as pitch.
    float wowPhase_ = 0.f;
    float flutterPhase_ = 0.f;
    float drift_ = 0.f;
    float driftTarget_ = 0.f;
    Random tapeRng_{0xC0FFEEu};

    std::atomic<float> scope_[kScopeSize];
    std::atomic<int> scopeWrite_{0};
    std::atomic<float> levels_[kSlots];
    std::atomic<float> outputPeak_{0.f};
};

} // namespace prism
