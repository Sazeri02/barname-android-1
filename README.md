# Prism

A touch synthesizer for Android. The screen is the instrument: each lane is a
note of the chosen scale, every finger is its own voice, and the sound you make
is drawn across the screen as a beam of light.

![Three notes held at once, with the beam showing the waveform they make together](docs/screenshots/chord.png)

Each octave goes once around the colour wheel, starting with C at red, so a note
keeps its colour in every octave and the root of the key is always easy to find.

## Playing

- **Touch a lane** to play its note. Every finger is its own voice, and each
  note's name blooms where you touch.
- **Height sets the tone.** The higher your finger, the brighter the sound.
  Slide up and down while holding a note to open and close the filter.
- **Snap or Free.** In Snap mode a finger sliding sideways jumps from note to
  note in the scale, with a light tick each time. In Free mode the first touch
  lands in tune and sliding bends smoothly between notes, like a fretless
  string.
- **Hold** keeps your notes sounding after you lift your fingers, marked by
  dashed rings. The next chord you play replaces them; turn Hold off to let them
  go.
- **The minus and plus buttons** shift the range by an octave. The button shows
  the lowest note on screen.
- **The scale button** opens the key and scale picker: 12 keys, 12 scales from
  major to hirajoshi, three lane widths, and haptics on or off.
- **Sound** opens the sound panel. Each group has a live drawing of what it
  does: the waveform, the filter curve, the envelope, vibrato and glide, and the
  echo and reverb tail. Drag a knob up or down to turn it, and double-tap it to
  reset it to the default.

Your sound, key, scale, range, Snap or Free, lane width and haptics setting are
saved when you leave the app.

| Sound panel | Key and scale |
| --- | --- |
| ![Sound panel open over the play surface](docs/screenshots/sound-panel.png) | ![Key and scale picker](docs/screenshots/key-and-scale.png) |

| Free mode with Hold | Tablet |
| --- | --- |
| ![Free mode with three held notes between lanes](docs/screenshots/free-and-hold.png) | ![Tablet layout with the sound panel open](docs/screenshots/tablet.png) |

### Sounds

Eight starting points, all editable: Glass choir, Neon lead, Velvet pad, Night
bass, Rain pluck, Aurora, Hollow square and Moon sine. Switching sounds keeps
your volume.

## Install

Download `release/Prism.apk` from this repository and open it on an Android 8.0
(API 26) or newer device. You will need to allow installing apps from your
browser or file manager. The APK is signed with a debug key, so remove it before
installing a build signed with a different key.

## Building

Requirements: JDK 17, and the Android SDK with platform 36, NDK 28.2.13676358
and CMake 3.22.1.

```bash
./gradlew assembleDebug
```

```bash
./gradlew installDebug
```

`./gradlew assembleRelease` builds a minified APK at
`app/build/outputs/apk/release/app-release.apk`.

## How it works

The sound is made in C++ and played through [Oboe](https://github.com/google/oboe)
on a low-latency exclusive stream. The audio callback never allocates or locks.
The interface talks to it through atomics: one per parameter, one slot per
finger, and a ring buffer that carries the output back for the beam.

Each voice is five detuned oscillators that morph from sine through triangle and
saw to square, with a sub oscillator and noise, a drive stage, and a 4-pole
state-variable low-pass filter with its own envelope. Notes glide in pitch, pick
up vibrato after a short delay, and are panned by pitch. The mix runs through
chorus, ping-pong echo, an 8-line feedback-delay-network reverb and a limiter.

The interface is Jetpack Compose with no Material components. The play surface
is one `Canvas`: lane washes, the beam (the output waveform, triggered on the
lowest note so it stands still), and touches drawn with additive light. It reads
every historical touch sample and asks for unbuffered input, so fast slides stay
smooth, and it stops drawing when nothing is moving.

```
app/src/main/cpp/            audio engine
  dsp/Voice.h                oscillators, filter, envelopes
  dsp/Effects.h              chorus, echo, reverb, limiter
  dsp/Synth.cpp              voice slots, parameters, scope buffer
  AudioEngine.cpp            Oboe stream
  jni_bridge.cpp
app/src/main/java/com/barname/prism/
  audio/                     Kotlin side of the engine
  model/                     parameters, scales, sounds, note colours
  ui/play/                   play surface, touch handling, light, beam
  ui/panel/                  knobs, graphs, sound panel
  ui/                        top bar, key and scale picker, app layout
```

## Tests

Unit tests cover touch handling (slot allocation, voice stealing, Hold, Snap
and Free bends), parameter mapping, scales and colours. Screenshot tests render
the app with Robolectric and Roborazzi.

```bash
./gradlew testDebugUnitTest
```

To re-render the images in `docs/screenshots`:

```bash
./gradlew testDebugUnitTest -Pscreenshots
```

The DSP core also builds on its own, without Android. This test plays a short
scripted performance, writes it to a WAV file, and fails on NaNs, clipping,
silence or a note out of tune:

```bash
g++ -std=c++17 -O2 -I app/src/main/cpp app/src/main/cpp/dsp/Synth.cpp app/src/test/cpp/synth_render_test.cpp -o synth_test && ./synth_test out.wav
```

## Credits

Typefaces: [Unbounded](https://github.com/googlefonts/unbounded) and
[Barlow Semi Condensed](https://github.com/jpt/barlow), both under the SIL Open
Font License. The licence texts are in `licenses/`.
