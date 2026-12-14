#pragma once

#include <vector>

#include "DspUtil.h"

namespace prism {

// Circular delay line with fractional (linear) and integer reads.
class DelayLine {
public:
    void prepare(int maxSamples) {
        int size = 1;
        while (size < maxSamples + 4) size <<= 1;
        buffer_.assign(static_cast<size_t>(size), 0.f);
        mask_ = size - 1;
        write_ = 0;
    }
    void clear() { std::fill(buffer_.begin(), buffer_.end(), 0.f); }
    inline void push(float x) {
        buffer_[static_cast<size_t>(write_)] = x;
        write_ = (write_ + 1) & mask_;
    }
    // Delay measured from the most recently pushed sample (1 = previous push).
    inline float read(float delay) const {
        const int whole = static_cast<int>(delay);
        const float frac = delay - static_cast<float>(whole);
        const float a = buffer_[static_cast<size_t>((write_ - whole) & mask_)];
        const float b = buffer_[static_cast<size_t>((write_ - whole - 1) & mask_)];
        return a + (b - a) * frac;
    }
    inline float readInt(int delay) const {
        return buffer_[static_cast<size_t>((write_ - delay) & mask_)];
    }

private:
    std::vector<float> buffer_;
    int mask_ = 0;
    int write_ = 0;
};

// Two modulated delay taps, one per side, a quarter cycle apart.
class Chorus {
public:
    void prepare(float sampleRate) {
        fs_ = sampleRate;
        left_.prepare(static_cast<int>(sampleRate * 0.05f));
        right_.prepare(static_cast<int>(sampleRate * 0.05f));
        phase_ = 0.f;
    }
    inline void process(float& l, float& r, float mix, float rate) {
        left_.push(l);
        right_.push(r);
        if (mix <= 0.0005f) return;
        phase_ += rate / fs_;
        if (phase_ >= 1.f) phase_ -= 1.f;
        float phaseR = phase_ + 0.25f;
        if (phaseR >= 1.f) phaseR -= 1.f;
        const float dl = (0.0125f + 0.0042f * sinePhase(phase_)) * fs_;
        const float dr = (0.0137f + 0.0042f * sinePhase(phaseR)) * fs_;
        const float wl = left_.read(dl);
        const float wr = right_.read(dr);
        const float dryGain = 1.f - 0.3f * mix;
        const float wetGain = 0.75f * mix;
        // A little cross-feed widens the image without hollowing the centre.
        l = l * dryGain + (wl * 0.85f - wr * 0.15f) * wetGain;
        r = r * dryGain + (wr * 0.85f - wl * 0.15f) * wetGain;
    }

private:
    DelayLine left_, right_;
    float fs_ = 48000.f;
    float phase_ = 0.f;
};

// Stereo ping-pong echo with darkening, softly saturated feedback.
class PingPongDelay {
public:
    void prepare(float sampleRate) {
        fs_ = sampleRate;
        left_.prepare(static_cast<int>(sampleRate * 2.1f));
        right_.prepare(static_cast<int>(sampleRate * 2.1f));
        timeSmooth_ = 0.36f;
        dampL_ = dampR_ = 0.f;
        timeCoef_ = onePoleCoef(0.12f, sampleRate);
        dampCoef_ = 1.f - std::exp(-kTwoPi * 3800.f / sampleRate);
    }
    void setTone(float hz) {
        dampCoef_ = 1.f - std::exp(-kTwoPi * hz / fs_);
    }
    inline void process(float& l, float& r, float time, float feedback, float mix) {
        timeSmooth_ += (time - timeSmooth_) * timeCoef_;
        const float d = clampf(timeSmooth_ * fs_, 16.f, fs_ * 2.f);
        const float yl = left_.read(d);
        const float yr = right_.read(d);
        dampL_ += (yr - dampL_) * dampCoef_;
        dampR_ += (yl - dampR_) * dampCoef_;
        const float in = (l + r) * 0.5f;
        left_.push(fastTanh(in + dampL_ * feedback));
        right_.push(fastTanh(dampR_ * feedback));
        l += yl * mix;
        r += yr * mix;
    }

private:
    DelayLine left_, right_;
    float fs_ = 48000.f;
    float timeSmooth_ = 0.36f;
    float timeCoef_ = 0.f;
    float dampL_ = 0.f, dampR_ = 0.f;
    float dampCoef_ = 0.f;
};

// Stereo tremolo that doubles as a rotary speaker: the two sides swing in
// opposite phase in level and, slightly, in delay (Doppler). The rate glides to
// new settings over about a second, like a rotor spinning up or down.
class Tremolo {
public:
    void prepare(float sampleRate) {
        fs_ = sampleRate;
        left_.prepare(static_cast<int>(sampleRate * 0.01f));
        right_.prepare(static_cast<int>(sampleRate * 0.01f));
        rateCoef_ = onePoleCoef(0.7f, sampleRate);
        depthCoef_ = onePoleCoef(0.05f, sampleRate);
        phase_ = 0.f;
        depth_ = 0.f;
    }
    inline void process(float& l, float& r, float depth, float rate) {
        depth_ += (depth - depth_) * depthCoef_;
        rate_ += (rate - rate_) * rateCoef_;
        left_.push(l);
        right_.push(r);
        phase_ += rate_ / fs_;
        if (phase_ >= 1.f) phase_ -= 1.f;
        const float s = sinePhase(phase_);
        // Level: each side dips in turn; make up the average loss.
        const float swing = depth_ * 0.75f;
        const float makeup = 1.f / (1.f - swing * 0.5f);
        const float gl = (1.f - swing * (0.5f + 0.5f * s)) * makeup;
        const float gr = (1.f - swing * (0.5f - 0.5f * s)) * makeup;
        // Doppler: up to 0.35 ms either way around a 0.5 ms centre. The signal
        // always takes the delayed path so changing depth never comb-filters.
        const float base = 0.0005f * fs_;
        const float dev = 0.00035f * fs_ * depth_;
        l = left_.read(base + dev * s) * gl;
        r = right_.read(base - dev * s) * gr;
    }

private:
    DelayLine left_, right_;
    float fs_ = 48000.f;
    float phase_ = 0.f;
    float rate_ = 4.5f;
    float depth_ = 0.f;
    float rateCoef_ = 0.f;
    float depthCoef_ = 0.f;
};

// Pitch shifter an octave up: two crossfaded taps sweep through a short
// delay at twice the speed of time. Feeds the reverb for a shimmer tail.
class OctaveUp {
public:
    void prepare(float sampleRate) {
        window_ = std::max(256.f, 0.042f * sampleRate);
        line_.prepare(static_cast<int>(window_) + 8);
        ramp_ = 0.f;
    }
    inline float process(float x) {
        line_.push(x);
        ramp_ -= 1.f;
        if (ramp_ < 0.f) ramp_ += window_;
        float other = ramp_ + window_ * 0.5f;
        if (other >= window_) other -= window_;
        const float w1 = 1.f - std::fabs(2.f * ramp_ / window_ - 1.f);
        const float w2 = 1.f - w1;
        return line_.read(ramp_ + 2.f) * w1 + line_.read(other + 2.f) * w2;
    }

private:
    DelayLine line_;
    float window_ = 2048.f;
    float ramp_ = 0.f;
};

// Tape colour on the master: soft saturation and a falling top end. The
// wow and flutter are applied as pitch to the voices (see Synth::render), so
// the dry path stays free of extra latency.
class Tape {
public:
    void prepare(float sampleRate) {
        fs_ = sampleRate;
        lpL_ = lpR_ = 0.f;
        amountSmooth_ = 0.f;
        smoothCoef_ = onePoleCoef(0.05f, sampleRate);
    }
    inline void process(float& l, float& r, float amount) {
        amountSmooth_ += (amount - amountSmooth_) * smoothCoef_;
        const float a = amountSmooth_;
        if (a <= 0.0005f) {
            lpL_ = l;
            lpR_ = r;
            return;
        }
        const float drive = 1.f + 2.2f * a;
        const float norm = 1.f / fastTanh(drive * 0.5f) * 0.5f;
        const float sl = fastTanh(l * drive) * norm;
        const float sr = fastTanh(r * drive) * norm;
        const float fc = 18000.f * std::exp2(-1.8f * a);
        const float coef = 1.f - std::exp(-kTwoPi * fc / fs_);
        lpL_ += (sl - lpL_) * coef;
        lpR_ += (sr - lpR_) * coef;
        const float wet = std::min(1.f, a * 8.f);
        l = lerp(l, lpL_, wet);
        r = lerp(r, lpR_, wet);
    }

private:
    float fs_ = 48000.f;
    float lpL_ = 0.f, lpR_ = 0.f;
    float amountSmooth_ = 0.f;
    float smoothCoef_ = 0.f;
};

// Schroeder all-pass used for input diffusion.
class AllPass {
public:
    void prepare(int samples) {
        line_.prepare(samples);
        delay_ = samples;
    }
    inline float process(float x, float g) {
        const float d = line_.readInt(delay_);
        const float v = x + g * d;
        line_.push(v);
        return d - g * v;
    }

private:
    DelayLine line_;
    int delay_ = 1;
};

// Eight-line feedback delay network with a Householder matrix, per-line
// damping and slow modulation on two lines to keep the tail from ringing.
class Reverb {
public:
    static constexpr int kLines = 8;

    void prepare(float sampleRate) {
        fs_ = sampleRate;
        const float scale = sampleRate / 48000.f;
        static constexpr int kLengths[kLines] = {1559, 1777, 1949, 2129, 2357, 2593, 2803, 3061};
        for (int i = 0; i < kLines; ++i) {
            lengths_[i] = static_cast<float>(kLengths[i]) * scale;
            lines_[i].prepare(static_cast<int>(lengths_[i]) + 64);
            damp_[i] = 0.f;
        }
        static constexpr int kDiffusers[4] = {149, 211, 337, 461};
        for (int i = 0; i < 4; ++i) {
            diffusers_[i].prepare(static_cast<int>(static_cast<float>(kDiffusers[i]) * scale));
        }
        dampCoef_ = 1.f - std::exp(-kTwoPi * 5200.f / sampleRate);
        shimmerLpCoef_ = 1.f - std::exp(-kTwoPi * 7000.f / sampleRate);
        shimmerHpCoef_ = 1.f - std::exp(-kTwoPi * 300.f / sampleRate);
        shifter_.prepare(sampleRate);
        lfoPhase_ = 0.f;
        lastOut_ = shimmerLp_ = shimmerHp_ = 0.f;
        size_ = -1.f;
        low_ = 0.f;
        bassCoef_ = 1.f - std::exp(-kTwoPi * 125.f / fs_);
        early_.prepare(static_cast<int>(0.04f * fs_));
        setSize(0.7f);
    }

    void setAir(float hz) {
        dampCoef_ = 1.f - std::exp(-kTwoPi * hz / fs_);
    }

    void setSize(float size) {
        if (size == size_) return;
        size_ = size;
        const float rt60 = 0.6f + size * size * 11.f;
        for (int i = 0; i < kLines; ++i) {
            gains_[i] = std::pow(10.f, -3.f * lengths_[i] / (rt60 * fs_));
        }
    }

    // `shimmer` (0..1) feeds the tail back in an octave higher, so held notes
    // bloom upwards into a choir of harmonics.
    inline void process(float inL, float inR, float& outL, float& outR, float shimmer = 0.f) {
        float x = (inL + inR) * 0.35f;
        // Leave the bass in the direct signal. Short, asymmetric reflections
        // give the room a stereo onset before the diffuse tail arrives.
        low_ += (x - low_) * bassCoef_;
        x -= low_;
        early_.push(x);
        const float earlyL = early_.read(0.0113f * fs_) - 0.58f * early_.read(0.0247f * fs_);
        const float earlyR = early_.read(0.0161f * fs_) - 0.58f * early_.read(0.0301f * fs_);
        // Keep the shifter moving even at zero mix so old notes cannot reappear.
        const float up = shifter_.process(lastOut_);
        shimmerLp_ += (up - shimmerLp_) * shimmerLpCoef_;
        shimmerHp_ += (shimmerLp_ - shimmerHp_) * shimmerHpCoef_;
        x += fastTanh((shimmerLp_ - shimmerHp_) * shimmer * 0.38f);
        for (auto& d : diffusers_) x = d.process(x, 0.62f);

        lfoPhase_ += 0.31f / fs_;
        if (lfoPhase_ >= 1.f) lfoPhase_ -= 1.f;
        const float mod = sinePhase(lfoPhase_) * 9.f * (fs_ / 48000.f);

        float y[kLines];
        float sum = 0.f;
        for (int i = 0; i < kLines; ++i) {
            float delay = lengths_[i];
            if (i == 1) delay += mod;
            if (i == 5) delay -= mod;
            float v = lines_[i].read(delay);
            damp_[i] += (v - damp_[i]) * dampCoef_;
            v = damp_[i] * gains_[i];
            y[i] = v;
            sum += v;
        }
        const float house = sum * (2.f / kLines);
        for (int i = 0; i < kLines; ++i) {
            const float in = (i & 1) ? x : -x;
            lines_[i].push(y[i] - house + in);
        }
        // Balanced taps avoid opposite-polarity low end when summed to mono.
        outL = (y[0] + y[1] - y[4] - y[5]) * 0.45f;
        outR = (y[2] + y[3] - y[6] - y[7]) * 0.45f;
        lastOut_ = (outL + outR) * 0.5f;
        outL += 0.32f * earlyL;
        outR += 0.32f * earlyR;
    }

private:
    DelayLine early_;
    float low_ = 0.f, bassCoef_ = 0.f;
    DelayLine lines_[kLines];
    AllPass diffusers_[4];
    float lengths_[kLines] = {};
    float gains_[kLines] = {};
    float damp_[kLines] = {};
    float dampCoef_ = 0.f;
    float fs_ = 48000.f;
    float size_ = -1.f;
    float lfoPhase_ = 0.f;
    OctaveUp shifter_;
    float lastOut_ = 0.f;
    float shimmerLp_ = 0.f, shimmerHp_ = 0.f;
    float shimmerLpCoef_ = 0.f, shimmerHpCoef_ = 0.f;
};

// Peak limiter with fast attack / slow release followed by a soft clip.
class Limiter {
public:
    void prepare(float sampleRate) {
        attack_ = onePoleCoef(0.0008f, sampleRate);
        release_ = onePoleCoef(0.18f, sampleRate);
        env_ = 0.f;
    }
    inline void process(float& l, float& r) {
        const float peak = std::max(std::fabs(l), std::fabs(r));
        env_ += (peak - env_) * (peak > env_ ? attack_ : release_);
        const float gain = env_ > kThreshold ? kThreshold / env_ : 1.f;
        l = fastTanh(l * gain * 1.05f);
        r = fastTanh(r * gain * 1.05f);
    }

private:
    static constexpr float kThreshold = 0.8f;
    float attack_ = 1.f, release_ = 0.f, env_ = 0.f;
};

} // namespace prism
