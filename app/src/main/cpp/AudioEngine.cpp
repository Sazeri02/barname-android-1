#include "AudioEngine.h"

#include <android/log.h>

#define LOG_TAG "PrismAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace prism {

AudioEngine::~AudioEngine() {
    std::lock_guard<std::mutex> guard(lock_);
    wantRunning_ = false;
    closeLocked();
}

bool AudioEngine::start() {
    std::lock_guard<std::mutex> guard(lock_);
    wantRunning_ = true;
    if (stream_) return true;
    return openAndStartLocked();
}

void AudioEngine::stop() {
    std::lock_guard<std::mutex> guard(lock_);
    wantRunning_ = false;
    synth_.allNotesOff();
    closeLocked();
}

bool AudioEngine::openAndStartLocked() {
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Exclusive)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setFormatConversionAllowed(true)
            ->setChannelConversionAllowed(true)
            ->setUsage(oboe::Usage::Media)
            ->setContentType(oboe::ContentType::Music)
            ->setDataCallback(this)
            ->setErrorCallback(this);

    std::shared_ptr<oboe::AudioStream> stream;
    oboe::Result result = builder.openStream(stream);
    if (result != oboe::Result::OK) {
        LOGE("Failed to open stream: %s", oboe::convertToText(result));
        return false;
    }

    synth_.prepare(static_cast<float>(stream->getSampleRate()));
    sampleRate_ = stream->getSampleRate();
    framesPerBurst_ = stream->getFramesPerBurst();

    // Start as small as the device allows; the tuner grows the buffer on underruns.
    stream->setBufferSizeInFrames(stream->getFramesPerBurst() * 2);
    tuner_ = std::make_unique<oboe::LatencyTuner>(*stream);

    result = stream->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start stream: %s", oboe::convertToText(result));
        stream->close();
        tuner_.reset();
        return false;
    }
    stream_ = stream;
    LOGI("Stream started: %d Hz, burst %d, %s, %s", stream->getSampleRate(),
         stream->getFramesPerBurst(), oboe::convertToText(stream->getAudioApi()),
         oboe::convertToText(stream->getSharingMode()));
    return true;
}

void AudioEngine::closeLocked() {
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
    tuner_.reset();
}

double AudioEngine::latencyMillis() {
    std::lock_guard<std::mutex> guard(lock_);
    if (!stream_) return -1.0;
    auto latency = stream_->calculateLatencyMillis();
    return latency ? latency.value() : -1.0;
}

oboe::DataCallbackResult AudioEngine::onAudioReady(oboe::AudioStream* /*stream*/, void* audioData,
                                                   int32_t numFrames) {
    if (tuner_) tuner_->tune();
    synth_.render(static_cast<float*>(audioData), numFrames);
    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream* /*stream*/, oboe::Result error) {
    // Typically a device change (headphones plugged in or out): reopen on the new route.
    LOGI("Stream closed (%s), reopening", oboe::convertToText(error));
    std::lock_guard<std::mutex> guard(lock_);
    stream_.reset();
    tuner_.reset();
    if (wantRunning_) openAndStartLocked();
}

} // namespace prism
