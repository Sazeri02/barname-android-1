// Host-side check of the DSP core, independent of Android and Oboe.
//
//   g++ -std=c++17 -O2 -I app/src/main/cpp
//       app/src/main/cpp/dsp/Synth.cpp app/src/test/cpp/synth_render_test.cpp -o synth_test
//   ./synth_test out.wav
//
// Renders a short scripted performance through every engine, writes it to a WAV
// file and fails if the output contains NaNs, clips, stays silent, a held note
// is out of tune, or a voice that should sound stays silent.

#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <vector>

#include "dsp/Synth.h"

using prism::Synth;

namespace {

constexpr float kRate = 48000.f;
constexpr int kBlock = 192; // typical burst size

void writeWav(const char* path, const std::vector<float>& interleaved, int rate) {
    FILE* f = std::fopen(path, "wb");
    if (!f) return;
    const uint32_t dataBytes = static_cast<uint32_t>(interleaved.size() * 2);
    auto u32 = [&](uint32_t v) { std::fwrite(&v, 4, 1, f); };
    auto u16 = [&](uint16_t v) { std::fwrite(&v, 2, 1, f); };
    std::fwrite("RIFF", 1, 4, f); u32(36 + dataBytes); std::fwrite("WAVE", 1, 4, f);
    std::fwrite("fmt ", 1, 4, f); u32(16); u16(1); u16(2); u32(rate); u32(rate * 4); u16(4); u16(16);
    std::fwrite("data", 1, 4, f); u32(dataBytes);
    for (float s : interleaved) {
        const float c = s > 1.f ? 1.f : (s < -1.f ? -1.f : s);
        const int16_t v = static_cast<int16_t>(std::lrint(c * 32767.f));
        std::fwrite(&v, 2, 1, f);
    }
    std::fclose(f);
}

// Estimates the fundamental of a mono buffer by autocorrelation.
float estimatePitch(const float* x, int n, float rate, float minHz, float maxHz) {
    const int minLag = static_cast<int>(rate / maxHz);
    const int maxLag = static_cast<int>(rate / minHz);
    int bestLag = minLag;
    double best = -1e30;
    for (int lag = minLag; lag <= maxLag; ++lag) {
        double acc = 0;
        for (int i = 0; i + lag < n; ++i) acc += static_cast<double>(x[i]) * x[i + lag];
        acc /= (n - lag);
        if (acc > best) { best = acc; bestLag = lag; }
    }
    // Parabolic refinement.
    auto corr = [&](int lag) {
        double acc = 0;
        for (int i = 0; i + lag < n; ++i) acc += static_cast<double>(x[i]) * x[i + lag];
        return acc / (n - lag);
    };
    const double a = corr(bestLag - 1), b = corr(bestLag), c = corr(bestLag + 1);
    const double denom = a - 2 * b + c;
    const double shift = denom != 0 ? 0.5 * (a - c) / denom : 0;
    return static_cast<float>(rate / (bestLag + shift));
}

} // namespace

int main(int argc, char** argv) {
    const char* outPath = argc > 1 ? argv[1] : "synth_test.wav";
    Synth synth;
    synth.prepare(kRate);

    std::vector<float> out;
    std::vector<float> block(kBlock * 2);
    double renderSeconds = 0;
    auto run = [&](float seconds) {
        const int blocks = static_cast<int>(seconds * kRate / kBlock);
        for (int b = 0; b < blocks; ++b) {
            const auto t0 = std::chrono::steady_clock::now();
            synth.render(block.data(), kBlock);
            renderSeconds += std::chrono::duration<double>(std::chrono::steady_clock::now() - t0).count();
            out.insert(out.end(), block.begin(), block.end());
        }
    };

    int failures = 0;

    // 1. A pure sine A4 must be in tune.
    synth.setParam(prism::kShape, 0.f);
    synth.setParam(prism::kSpread, 0.f);
    synth.setParam(prism::kSub, 0.f);
    synth.setParam(prism::kVibratoDepth, 0.f);
    synth.setParam(prism::kCutoff, 18000.f);
    synth.setParam(prism::kChorus, 0.f);
    synth.setParam(prism::kDelayMix, 0.f);
    synth.setParam(prism::kReverbMix, 0.f);
    synth.noteOn(0, 69.f, 0.5f);
    run(0.6f);
    {
        std::vector<float> scope(4096);
        synth.readScope(scope.data(), 4096);
        const float hz = estimatePitch(scope.data(), 4096, kRate, 200.f, 1000.f);
        const float cents = 1200.f * std::log2(hz / 440.f);
        std::printf("A4 sine: %.2f Hz (%.2f cents)\n", hz, cents);
        if (std::fabs(cents) > 3.f) { std::printf("FAIL: A4 out of tune\n"); ++failures; }
    }
    synth.noteOff(0);
    run(0.8f);

    // 2. Restore the default patch and play a chord with glides and timbre sweeps.
    for (int i = 0; i < prism::kParamCount; ++i) synth.setParam(i, prism::kParamDefaults[i]);
    const float chord[] = {57.f, 60.f, 64.f, 67.f, 71.f};
    for (int i = 0; i < 5; ++i) synth.noteOn(i, chord[i], 0.3f);
    for (int step = 0; step < 40; ++step) {
        for (int i = 0; i < 5; ++i) synth.noteMove(i, chord[i] + (step > 20 ? 2.f : 0.f), 0.3f + step * 0.015f);
        run(0.05f);
    }
    synth.allNotesOff();
    run(1.0f);

    // 3. Ten-finger stress test with maximal unison, resonance and effects.
    synth.setParam(prism::kSpread, 1.f);
    synth.setParam(prism::kResonance, 1.f);
    synth.setParam(prism::kDrive, 1.f);
    synth.setParam(prism::kReverbMix, 1.f);
    synth.setParam(prism::kReverbSize, 1.f);
    synth.setParam(prism::kDelayMix, 1.f);
    synth.setParam(prism::kDelayFeedback, 0.92f);
    synth.setParam(prism::kVolume, 1.f);
    for (int i = 0; i < 10; ++i) synth.noteOn(i, 36.f + i * 5.f, 1.f);
    run(1.5f);
    // Rapid taps shorter than a block must still produce sound.
    synth.allNotesOff();
    for (int i = 10; i < 16; ++i) { synth.noteOn(i, 72.f + i, 0.9f); synth.noteOff(i); }
    run(2.0f);

    // 4. In isolation: a press and release inside one callback is still audible,
    //    for every engine, and so is a strummed note released before it starts.
    for (int engine = 0; engine < prism::kEngineCount; ++engine) {
        Synth tap;
        tap.prepare(kRate);
        tap.setParam(prism::kEngine, static_cast<float>(engine));
        tap.noteOn(3, 64.f, 0.7f);
        tap.noteOff(3);
        tap.noteOn(4, 67.f, 0.7f, 0.03f, 0.8f);
        tap.noteOff(4);
        std::vector<float> buf(kBlock * 2);
        float tapPeak = 0.f;
        for (int b = 0; b < 25; ++b) {
            tap.render(buf.data(), kBlock);
            for (float s : buf) tapPeak = std::max(tapPeak, std::fabs(s));
        }
        std::printf("Engine %d instant tap peak: %.3f\n", engine, tapPeak);
        if (tapPeak < 0.03f) { std::printf("FAIL: instant tap is silent\n"); ++failures; }
    }

    // 5. Every pitched engine plays in tune. The organ uses its plain flute
    //    registration and the mallet its vibraphone bars, whose lowest mode is
    //    the fundamental.
    {
        struct Case { int engine; float color; const char* name; };
        const Case cases[] = {
            {prism::kEngineKeys, 0.3f, "keys"},   {prism::kEnginePluck, 0.5f, "pluck"},
            {prism::kEngineOrgan, 0.f, "organ"},  {prism::kEngineMallet, 0.5f, "mallet"},
            {prism::kEngineChoir, 0.5f, "choir"},
        };
        for (const Case& c : cases) {
            Synth s;
            s.prepare(kRate);
            for (int i = 0; i < prism::kParamCount; ++i) s.setParam(i, prism::kParamDefaults[i]);
            s.setParam(prism::kEngine, static_cast<float>(c.engine));
            s.setParam(prism::kColor, c.color);
            s.setParam(prism::kVibratoDepth, 0.f);
            s.setParam(prism::kSpread, 0.f);
            s.setParam(prism::kSub, 0.f);
            s.setParam(prism::kCutoff, 18000.f);
            s.setParam(prism::kSustain, 1.f);
            s.setParam(prism::kDecay, 2.f);
            s.noteOn(0, 57.f, 0.5f); // A3, 220 Hz
            std::vector<float> buf(kBlock * 2);
            for (int b = 0; b < static_cast<int>(0.3f * kRate / kBlock); ++b) s.render(buf.data(), kBlock);
            std::vector<float> scope(4096);
            s.readScope(scope.data(), 4096);
            const float hz = estimatePitch(scope.data(), 4096, kRate, 150.f, 300.f);
            const float cents = 1200.f * std::log2(hz / 220.f);
            std::printf("A3 %s: %.2f Hz (%.2f cents)\n", c.name, hz, cents);
            if (std::fabs(cents) > 5.f) { std::printf("FAIL: %s out of tune\n", c.name); ++failures; }
        }
    }

    // 6. Strummed chords through every engine with tremolo, shimmer and tape.
    for (int i = 0; i < prism::kParamCount; ++i) synth.setParam(i, prism::kParamDefaults[i]);
    synth.setParam(prism::kTremolo, 0.6f);
    synth.setParam(prism::kTremoloRate, 6.f);
    synth.setParam(prism::kShimmer, 0.7f);
    synth.setParam(prism::kReverbMix, 0.5f);
    synth.setParam(prism::kTape, 0.6f);
    synth.setParam(prism::kSustain, 1.f);
    for (int engine = 0; engine < prism::kEngineCount; ++engine) {
        synth.setParam(prism::kEngine, static_cast<float>(engine));
        synth.setParam(prism::kColor, engine * 0.2f);
        const float chord[] = {50.f, 53.f, 60.f, 64.f}; // Dm9 shell voicing
        for (int v = 0; v < 4; ++v) synth.noteOn(16 + v, chord[v], 0.6f, v * 0.04f, 0.6f);
        run(0.9f);
        synth.allNotesOff();
        run(0.3f);
    }
    synth.setParam(prism::kVolume, 1.f);
    run(2.0f);

    // 7. The rack must remain stable through full-range live moves. Width
    // zero should collapse the wet path to mono after the fader settles.
    for (float rate : {44100.f, 48000.f, 96000.f}) {
        Synth live;
        live.prepare(rate);
        live.setParam(prism::kChorus, 1.f);
        live.setParam(prism::kDelayFeedback, 0.9f);
        live.setParam(prism::kShimmer, 1.f);
        live.noteOn(0, 53.f, 0.75f);
        float diff = 0.f, peak = 0.f;
        for (int b = 0; b < 600; ++b) {
            const float t = b < 360 ? b / 360.f : 1.f;
            live.setParam(prism::kDelayTone, 450.f + t * 13550.f);
            live.setParam(prism::kChorusRate, 0.05f + t * 1.95f);
            live.setParam(prism::kAir, 16000.f - t * 15200.f);
            live.setParam(prism::kDelayMix, t);
            live.setParam(prism::kReverbMix, t);
            live.setParam(prism::kWidth, 1.5f * (1.f - t));
            live.setParam(prism::kFx, t);
            live.render(block.data(), kBlock);
            for (int i = 0; i < kBlock * 2; i += 2) {
                const float l = block[i], r = block[i + 1];
                if (!std::isfinite(l) || !std::isfinite(r) || std::max(std::fabs(l), std::fabs(r)) > 1.f) {
                    std::printf("FAIL: rack sweep at %.0f Hz\n", rate);
                    return 1;
                }
                if (b >= 580) {
                    diff = std::max(diff, std::fabs(l - r));
                    peak = std::max(peak, std::fabs(l));
                }
            }
        }
        std::printf("%.0f Hz rack sweep, mono difference %.6f\n", rate, diff);
        if (peak < 0.005f || diff > 0.0001f) ++failures;
    }

    // ---- analysis ---------------------------------------------------------------
    double sumSq = 0;
    float peak = 0;
    bool finite = true;
    for (float s : out) {
        if (!std::isfinite(s)) finite = false;
        peak = std::max(peak, std::fabs(s));
        sumSq += static_cast<double>(s) * s;
    }
    const double rms = std::sqrt(sumSq / out.size());
    const double audioSeconds = out.size() / 2.0 / kRate;
    std::printf("Rendered %.2fs of audio in %.3fs (%.1f%% of real time)\n",
                audioSeconds, renderSeconds, 100.0 * renderSeconds / audioSeconds);
    std::printf("peak %.3f  rms %.4f  finite %s\n", peak, rms, finite ? "yes" : "no");
    if (!finite) { std::printf("FAIL: non-finite samples\n"); ++failures; }
    if (peak > 1.0f) { std::printf("FAIL: output exceeds full scale\n"); ++failures; }
    if (rms < 0.01) { std::printf("FAIL: output is nearly silent\n"); ++failures; }

    writeWav(outPath, out, static_cast<int>(kRate));
    std::printf("Wrote %s\n", outPath);
    std::printf(failures ? "FAILED (%d)\n" : "OK\n", failures);
    return failures ? 1 : 0;
}
