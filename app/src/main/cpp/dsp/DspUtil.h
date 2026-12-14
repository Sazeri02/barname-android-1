#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>

#if defined(__SSE__) || defined(__x86_64__)
#include <xmmintrin.h>
#include <pmmintrin.h>
#endif

namespace prism {

constexpr float kPi = 3.14159265358979323846f;
constexpr float kTwoPi = 6.28318530717958647692f;
constexpr float kHalfPi = 1.57079632679489661923f;

inline float clampf(float x, float lo, float hi) { return x < lo ? lo : (x > hi ? hi : x); }

inline float lerp(float a, float b, float t) { return a + (b - a) * t; }

inline float noteToHz(float note) { return 440.f * std::exp2((note - 69.f) * (1.f / 12.f)); }

inline float hzToNote(float hz) { return 69.f + 12.f * std::log2(hz / 440.f); }

inline float wrap01(float p) { return p - std::floor(p); }

// sin(2*pi*phase) for phase in [0, 1). Folded odd polynomial, error < 1e-5.
inline float sinePhase(float phase) {
    float x = phase * kTwoPi;
    if (x > kPi) x -= kTwoPi;            // (-pi, pi]
    if (x > kHalfPi) x = kPi - x;        // fold into [-pi/2, pi/2]
    else if (x < -kHalfPi) x = -kPi - x;
    const float x2 = x * x;
    return x * (1.f + x2 * (-1.6666667e-1f + x2 * (8.3333333e-3f + x2 * (-1.9841270e-4f + x2 * 2.7557319e-6f))));
}

// Smooth saturator: Pade approximation of tanh, exact clamp beyond |3|.
inline float fastTanh(float x) {
    if (x > 3.f) return 1.f;
    if (x < -3.f) return -1.f;
    const float x2 = x * x;
    return x * (27.f + x2) / (27.f + 9.f * x2);
}

// Band-limited step correction for naive saw / pulse waves.
inline float polyBlep(float t, float dt) {
    if (t < dt) {
        t /= dt;
        return t + t - t * t - 1.f;
    }
    if (t > 1.f - dt) {
        t = (t - 1.f) / dt;
        return t * t + t + t + 1.f;
    }
    return 0.f;
}

// One-pole coefficient so that a smoother reaches ~63% of a step in `seconds`.
inline float onePoleCoef(float seconds, float sampleRate) {
    if (seconds <= 0.f) return 1.f;
    return 1.f - std::exp(-1.f / (seconds * sampleRate));
}

struct Random {
    uint32_t state = 0x9E3779B9u;
    explicit Random(uint32_t seed = 0x9E3779B9u) : state(seed ? seed : 1u) {}
    inline uint32_t next() {
        state ^= state << 13;
        state ^= state >> 17;
        state ^= state << 5;
        return state;
    }
    // Uniform in [0, 1)
    inline float uniform() { return static_cast<float>(next() >> 8) * (1.f / 16777216.f); }
    // Uniform in [-1, 1)
    inline float bipolar() { return uniform() * 2.f - 1.f; }
};

// Enables flush-to-zero for the lifetime of the object so feedback paths that
// decay towards silence never fall into slow denormal arithmetic.
class ScopedFlushDenormals {
public:
    ScopedFlushDenormals() {
#if defined(__aarch64__)
        uint64_t fpcr;
        __asm__ __volatile__("mrs %0, fpcr" : "=r"(fpcr));
        saved_ = fpcr;
        fpcr |= (1ull << 24); // FZ
        __asm__ __volatile__("msr fpcr, %0" : : "r"(fpcr));
#elif defined(__SSE__) || defined(__x86_64__)
        saved_ = _mm_getcsr();
        _mm_setcsr(static_cast<unsigned int>(saved_) | 0x8040); // FTZ | DAZ
#endif
    }
    ~ScopedFlushDenormals() {
#if defined(__aarch64__)
        __asm__ __volatile__("msr fpcr, %0" : : "r"(saved_));
#elif defined(__SSE__) || defined(__x86_64__)
        _mm_setcsr(static_cast<unsigned int>(saved_));
#endif
    }
    ScopedFlushDenormals(const ScopedFlushDenormals&) = delete;
    ScopedFlushDenormals& operator=(const ScopedFlushDenormals&) = delete;

private:
    [[maybe_unused]] uint64_t saved_ = 0;
};

} // namespace prism
