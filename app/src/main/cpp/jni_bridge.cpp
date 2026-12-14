#include <jni.h>

#include "AudioEngine.h"

using prism::AudioEngine;

namespace {
inline AudioEngine* engine(jlong handle) { return reinterpret_cast<AudioEngine*>(handle); }
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(new AudioEngine());
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    delete engine(handle);
}

JNIEXPORT jboolean JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeStart(JNIEnv*, jclass, jlong handle) {
    return engine(handle)->start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeStop(JNIEnv*, jclass, jlong handle) {
    engine(handle)->stop();
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeSetParam(JNIEnv*, jclass, jlong handle, jint id,
                                                         jfloat value) {
    engine(handle)->synth().setParam(id, value);
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeNoteOn(JNIEnv*, jclass, jlong handle, jint slot,
                                                       jfloat note, jfloat timbre, jfloat delay,
                                                       jfloat gain) {
    engine(handle)->synth().noteOn(slot, note, timbre, delay, gain);
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeNoteMove(JNIEnv*, jclass, jlong handle, jint slot,
                                                         jfloat note, jfloat timbre) {
    engine(handle)->synth().noteMove(slot, note, timbre);
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeNoteOff(JNIEnv*, jclass, jlong handle, jint slot) {
    engine(handle)->synth().noteOff(slot);
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeAllNotesOff(JNIEnv*, jclass, jlong handle) {
    engine(handle)->synth().allNotesOff();
}

JNIEXPORT jint JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeReadScope(JNIEnv* env, jclass, jlong handle,
                                                          jfloatArray dest) {
    const jsize count = env->GetArrayLength(dest);
    jfloat* data = env->GetFloatArrayElements(dest, nullptr);
    const int read = engine(handle)->synth().readScope(data, count);
    env->ReleaseFloatArrayElements(dest, data, 0);
    return read;
}

JNIEXPORT void JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeReadLevels(JNIEnv* env, jclass, jlong handle,
                                                           jfloatArray dest) {
    const jsize count = env->GetArrayLength(dest);
    jfloat* data = env->GetFloatArrayElements(dest, nullptr);
    engine(handle)->synth().readLevels(data, count);
    env->ReleaseFloatArrayElements(dest, data, 0);
}

JNIEXPORT jfloat JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeOutputPeak(JNIEnv*, jclass, jlong handle) {
    return engine(handle)->synth().outputPeak();
}

JNIEXPORT jint JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeSampleRate(JNIEnv*, jclass, jlong handle) {
    return engine(handle)->sampleRate();
}

JNIEXPORT jdouble JNICALL
Java_com_barname_prism_audio_NativeSynth_nativeLatencyMillis(JNIEnv*, jclass, jlong handle) {
    return engine(handle)->latencyMillis();
}

} // extern "C"
