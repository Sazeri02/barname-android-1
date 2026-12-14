# Prism

A touch synthesizer for Android. The screen is the instrument: each lane is a
note of the chosen scale, every finger is its own voice (or a whole chord), and
the sound you make is drawn across the screen as a beam of light under a night
sky.

![Dm9 and G9 played with one finger each: every chord note glows in its own lane, tied back to the finger that plays it](docs/screenshots/jazz-chords.png)

Each octave goes once around the colour wheel, starting with C at red, so a note
keeps its colour in every octave and the root of the key is always easy to find.

## Playing

- **Touch a lane** to play its note. Every finger is its own voice; the lane
  flashes as it is struck and the note's name blooms above your finger in its
  colour. Fingers that sound together are joined by fine lines, like stars in a
  constellation.
- **Height sets the tone.** The higher your finger, the brighter the sound.
  Slide up and down while holding a note to open and close the filter.
- **Chords.** The chords button turns one finger into a chord built from the
  key: triads, sevenths, jazz ninth voicings, stacked fourths or bare power
  chords. Each chord note lights its own lane and hangs off your finger like a
  satellite, and the chord's name (Cmaj9, Dm7, G9…) blooms above it. Slide
  sideways in Snap mode and the chord re-voices for each step of the scale, so a
  single finger walks the key's harmony. Strum spreads the notes out, from
  quick to a slow harp roll.
- **Snap or Free.** In Snap mode a finger sliding sideways jumps from note to
  note in the scale, with a light tick each time. In Free mode the first touch
  lands in tune and sliding bends smoothly between notes, like a fretless
  string.
- **Hold** keeps your notes sounding after you lift your fingers, marked by
  dashed rings. The next chord you play replaces them; turn Hold off to let them
  go.
- **Swipe the sound's name** sideways to step through the library; tap it to
  open the sound panel. Its glyph shows which engine makes the sound.
- **The minus and plus buttons** shift the range by an octave. The button shows
  the lowest note on screen.
- **The key button** opens the key and scale picker. Keys sit around the circle
  of fifths: tap one, or drag round the ring to scrub through them. The current
  scale is drawn as a shape joining its notes, so you can see at a glance how a
  pentatonic differs from a mode. There are 12 scales from major to hirajoshi,
  three lane widths, and haptics on or off.
- **Sound** opens the sound panel: the whole library filed under Cinematic, Jazz
  and Synth, a choice of six engines, and every knob with a live drawing of what
  its group does. Drag a knob up or down to turn it; the value floats above your
  finger and small haptic ticks mark the travel. Double-tap a knob to reset it.
  Swipe the library down to put the panel away.

The first launch opens with a beam of white light crossing the dark sky and
splitting into the lanes. With animations turned off in Android's settings the
sky stays still and the intro is skipped.

Your sound, key, scale, range, chords, strum, Snap or Free, lane width and
haptics setting are saved when you leave the app.

| Chords | Key and scale |
| --- | --- |
| ![Chord popover listing the chords of F major](docs/screenshots/chords.png) | ![Key wheel on the circle of fifths with the major scale drawn as a shape](docs/screenshots/key-and-scale.png) |

| Sound panel | Free mode with Hold |
| --- | --- |
| ![Sound panel with the mallet engine selected](docs/screenshots/sound-panel.png) | ![Free mode with three held notes between lanes](docs/screenshots/free-and-hold.png) |

| Opening sweep | Tablet |
| --- | --- |
| ![The opening beam of light crossing the surface and lighting the lanes](docs/screenshots/intro.png) | ![Tablet layout with the organ engine in the sound panel](docs/screenshots/tablet.png) |

### Sounds

Six engines make the sound, each with a Color knob that means something
different for it:

| Engine | How it works | Color |
| --- | --- | --- |
| Analog | Five detuned oscillators morphing from sine to square | Shape |
| Keys | Two-operator FM electric piano with a bell-like tine | Bark of the attack |
| Pluck | Karplus-Strong plucked string | Brightness |
| Organ | Nine additive drawbars with percussion and key click | Flute, jazz, gospel, bright and full registrations |
| Mallet | Four tuned modes struck like a bar | Marimba, vibraphone, bell |
| Choir | Unison voices through three vowel formants | Oo, oh, ah, eh, ee |

24 starting points, all editable:

- **Cinematic:** Horizon, Starlight bells, Titan brass, Ether choir, Glass harp,
  Cathedral, Deep pulse.
- **Jazz:** Suitcase keys, Smoky vibes, Club organ, Hollow-body, Muted horn,
  Lo-fi keys, Velvet voices, Upright bass, Rosewood marimba.
- **Synth:** Glass choir, Neon lead, Velvet pad, Night bass, Rain pluck, Aurora,
  Hollow square, Moon sine.

Switching sounds keeps your volume.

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
The interface talks to it through atomics: one per parameter, 24 voice slots
(each finger takes one per chord note, with a start delay for strumming and a
gain so chords sit at the level of a single note), and a ring buffer that
carries the output back for the beam.

Every voice runs one of the six engines into a common path: a sub oscillator
and noise, a drive stage, and a 4-pole state-variable low-pass filter with its
own envelope. Notes glide in pitch, pick up vibrato after a short delay, and are
panned by pitch. The mix runs through a tremolo that turns into a rotary
speaker (loudness and Doppler pitch wobble, with a rotor that speeds up and
slows down), chorus, ping-pong echo, an 8-line feedback-delay-network reverb
with shimmer (an octave-up shifter in its feedback path), tape (saturation,
high-frequency roll-off, and wow and flutter on the voices' pitch) and a
limiter.

The interface is Jetpack Compose with no Material components. The play surface
is one `Canvas`: the star field and the glow of the sky above sounding notes,
lane washes, strike flashes, the beam (the output waveform, triggered on the
lowest note so it stands still), chord satellites and constellations, and
touches drawn with additive light. It reads every historical touch sample and
asks for unbuffered input, so fast slides stay smooth. When nothing is playing
it redraws at a low rate for the twinkle, or not at all with animations off.

```
app/src/main/cpp/            audio engine
  dsp/Voice.h                engines, filter, envelopes
  dsp/Effects.h              tremolo, chorus, echo, reverb, shimmer, tape, limiter
  dsp/Synth.cpp              voice slots, parameters, scope buffer
  AudioEngine.cpp            Oboe stream
  jni_bridge.cpp
app/src/main/java/com/barname/prism/
  audio/                     Kotlin side of the engine
  model/                     parameters, engines, chords, scales, sounds, note colours
  ui/play/                   play surface, touch handling, light, beam
  ui/panel/                  knobs, graphs, sound panel
  ui/                        top bar, chord popover, key wheel, glyphs, app layout
```

## Tests

Unit tests cover touch handling (slot allocation, voice stealing, Hold, Snap
and Free bends, chord voicing and naming, strumming, re-voicing chords as they
slide), parameter mapping, engines, presets, scales and colours. Screenshot
tests render the app with Robolectric and Roborazzi.

```bash
./gradlew testDebugUnitTest
```

To re-render the images in `docs/screenshots`:

```bash
./gradlew testDebugUnitTest -Pscreenshots
```

The DSP core also builds on its own, without Android. This test plays a short
scripted performance through every engine and effect, writes it to a WAV file,
and fails on NaNs, clipping, silence, an engine that makes no sound, or a note
out of tune:

```bash
g++ -std=c++17 -O2 -I app/src/main/cpp app/src/main/cpp/dsp/Synth.cpp app/src/test/cpp/synth_render_test.cpp -o synth_test && ./synth_test out.wav
```

## Credits

Typefaces: [Unbounded](https://github.com/googlefonts/unbounded) and
[Barlow Semi Condensed](https://github.com/jpt/barlow), both under the SIL Open
Font License. The licence texts are in `licenses/`.
