#pragma once

namespace prism {

// Parameter ids. Values are in real units (Hz, seconds, 0..1 amounts).
// Keep in sync with com.barname.prism.model.Param on the Kotlin side.
enum Param : int {
    kShape = 0,          // 0..3   sine -> triangle -> saw -> square
    kSpread = 1,         // 0..1   unison detune / stereo width
    kSub = 2,            // 0..1   sub oscillator level
    kNoise = 3,          // 0..1   noise level
    kCutoff = 4,         // Hz     filter cutoff
    kResonance = 5,      // 0..1
    kFilterEnv = 6,      // 0..1   filter envelope depth (up to +6 octaves)
    kTouchDepth = 7,     // 0..1   how far the vertical touch axis moves the cutoff
    kAttack = 8,         // s
    kDecay = 9,          // s
    kSustain = 10,       // 0..1
    kRelease = 11,       // s
    kGlide = 12,         // s
    kVibratoRate = 13,   // Hz
    kVibratoDepth = 14,  // 0..1   (up to half a semitone)
    kChorus = 15,        // 0..1
    kDelayTime = 16,     // s
    kDelayFeedback = 17, // 0..0.9
    kDelayMix = 18,      // 0..1
    kReverbSize = 19,    // 0..1
    kReverbMix = 20,     // 0..1
    kVolume = 21,        // 0..1
    kDrive = 22,         // 0..1
    kFilterDecay = 23,   // s
    kEngine = 24,        // 0..5   analog, keys, pluck, organ, mallet, choir
    kColor = 25,         // 0..1   the engine's own timbre control
    kTremolo = 26,       // 0..1   stereo tremolo / rotary depth
    kTremoloRate = 27,   // Hz
    kShimmer = 28,       // 0..1   octave-up feedback into the reverb
    kTape = 29,          // 0..1   wow, flutter, saturation and roll-off
    kChorusRate = 30,    // Hz
    kDelayTone = 31,     // Hz, feedback low-pass
    kAir = 32,           // Hz, hall absorption cutoff
    kWidth = 33,         // 0..1.5, stereo side gain
    kFx = 34,            // 0..1, full rack blend
    kParamCount = 35
};

enum Engine : int {
    kEngineAnalog = 0,
    kEngineKeys = 1,
    kEnginePluck = 2,
    kEngineOrgan = 3,
    kEngineMallet = 4,
    kEngineChoir = 5,
    kEngineCount = 6
};

inline constexpr float kParamDefaults[kParamCount] = {
    2.0f,   // shape
    0.25f,  // spread
    0.25f,  // sub
    0.0f,   // noise
    2400.f, // cutoff
    0.3f,   // resonance
    0.35f,  // filter env
    0.6f,   // touch depth
    0.01f,  // attack
    0.6f,   // decay
    0.75f,  // sustain
    0.6f,   // release
    0.06f,  // glide
    5.2f,   // vibrato rate
    0.2f,   // vibrato depth
    0.3f,   // chorus
    0.36f,  // delay time
    0.35f,  // delay feedback
    0.2f,   // delay mix
    0.7f,   // reverb size
    0.3f,   // reverb mix
    0.8f,   // volume
    0.15f,  // drive
    0.5f,   // filter decay
    0.0f,   // engine
    0.5f,   // color
    0.0f,   // tremolo
    4.5f,   // tremolo rate
    0.0f,   // shimmer
    0.0f,   // tape
    0.27f,  // chorus rate
    3800.f, // echo tone
    5200.f, // hall air
    1.f,    // width
    1.f,    // rack blend
};

} // namespace prism
