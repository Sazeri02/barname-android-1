#pragma once

#include <atomic>
#include <memory>
#include <mutex>

#include <oboe/Oboe.h>

#include "dsp/Synth.h"

namespace prism {

// Owns the low-latency output stream and feeds it from the Synth.
class AudioEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    AudioEngine() = default;
    ~AudioEngine() override;

    bool start();
    void stop();

    Synth& synth() { return synth_; }
    int sampleRate() const { return sampleRate_.load(); }
    int framesPerBurst() const { return framesPerBurst_.load(); }
    double latencyMillis();

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData,
                                          int32_t numFrames) override;
    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override;

private:
    bool openAndStartLocked();
    void closeLocked();

    std::mutex lock_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::unique_ptr<oboe::LatencyTuner> tuner_;
    Synth synth_;
    bool wantRunning_ = false;
    std::atomic<int> sampleRate_{0};
    std::atomic<int> framesPerBurst_{0};
};

} // namespace prism
