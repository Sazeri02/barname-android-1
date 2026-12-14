# Prism · منشور

Play a scale, bend a note, or voice a whole chord with one finger. The colored keys show the notes in your scale. A ribbon drawn from the live waveform moves as you play.

**[Download Prism in English](https://github.com/Sazeri02/barname-android-1/raw/refs/heads/main/release/Prism.apk)** · **[دریافت منشور به زبان فارسی](https://github.com/Sazeri02/barname-android-1/raw/refs/heads/main/release/Prism-fa.apk)** · [Listen to the six new sounds](https://github.com/Sazeri02/barname-android-1/raw/refs/heads/main/docs/audio/nocturne.mp3)

![Four fingers playing Horizon with the live waveform and four performance sliders](docs/screenshots/chord.png)

## Two editions

The standard edition uses English on every device. The Persian edition has a right-to-left interface, Persian numbers, note and chord names, effect descriptions and accessibility labels. Both keep pitch ascending from left to right. Install them side by side on Android 8.0 or later. Each edition keeps its own settings.

<div dir="rtl" lang="fa">

### منشور

برای نواختن، یکی از پرده‌های رنگی را لمس کنید. انگشتتان را به بالا بکشید تا صدا روشن‌تر شود. برای تغییر زیر و بمی، انگشتتان را به چپ یا راست بلغزانید. با لمس نام صدا، مجموعهٔ سازها باز می‌شود. برای تغییر هم‌زمان پژواک و طنین، «صدا» و سپس «فضا» را برگزینید. در بخش میانی، انگشتتان را برای پژواک بیشتر به چپ و برای طنین بیشتر به بالا بکشید.

</div>

![نمای فارسی ساز و هم‌صدایی‌ها](docs/screenshots/fa/jazz-chords.png)

The APKs use the project's debug signing configuration for direct installation. A build signed with a different key cannot update an existing installation. Uninstalling removes that edition's saved settings.

## Play

- **Touch and slide.** Use the stepped or curved pitch button to switch between Snap and Free. Free starts in tune and bends continuously. Snap follows the scale. The plus and minus buttons shift the range an octave at a time.
- **Build chords.** Tap the notes icon for triads, sevenths, ninths, stacked fourths and power chords. Pick a strum speed to roll the notes. Hold keeps them sounding until your next fresh touch or until you turn it off.
- **Choose a key.** Drag around the circle of fifths. Pick one of 12 scales, adjust lane width or turn off haptics.
- **Shape sound while playing.** Touch or drag the four faders under the keys. They adjust cutoff, echo, reverb and volume independently. You can keep notes sounding with other fingers.
- **Find a sound.** Swipe the preset name for the next or previous sound, or tap it to browse the 30 presets. Loading a preset keeps the master volume. A dot marks edits.

| Chords | Key and scale |
| --- | --- |
| ![Chord selection and strum speeds](docs/screenshots/chords.png) | ![Key wheel and scale selector](docs/screenshots/key-and-scale.png) |
| ![هم‌صدایی‌ها](docs/screenshots/fa/chords.png) | ![پایه و گام](docs/screenshots/fa/key-and-scale.png) |

## Studio

The keys stay playable above the editor. Drag a dial vertically to change it. Move your finger farther to the side while dragging for finer adjustments. Double-tap a dial for its default, or tap **Reset** to restore the loaded preset. Swipe down on the tabs to close.

| Page | Controls |
| --- | --- |
| Sounds | Browse Cinematic, Jazz, Synth and Nocturne. Tap a card to load its settings. |
| Voice | Choose an engine, shape the source, tune the filter and set attack, decay, sustain and release. Scroll sideways on smaller screens. |
| Motion | Adjust glide, vibrato, rotor speed, tremolo depth, chorus and drift rate. |
| Space | Drag across the pad to mix in echo and up for reverb. Set repeat time, feedback, echo tone, hall size, air and shimmer separately. |
| Master | Set tape color, effects blend, stereo width and output volume. At full blend, zero width gives mono. |

![Two-axis echo and reverb control](docs/screenshots/space.png)

| Sound library | Voice editor |
| --- | --- |
| ![Nocturne presets](docs/screenshots/library.png) | ![Mallet controls](docs/screenshots/sound-panel.png) |
| ![مجموعهٔ شبانه](docs/screenshots/fa/library.png) | ![تنظیم ساز](docs/screenshots/fa/sound-panel.png) |

[English screenshot gallery](docs/screenshots/) · [نگارخانهٔ فارسی](docs/screenshots/fa/)

## Sound

[Nocturne audio preview](docs/audio/nocturne.mp3) plays the same phrase through the native engine with each new preset in the order below. The preview runs for about 29 seconds.

| Preset | Engine | Tone |
| --- | --- | --- |
| Silk tide | Analog | Five oscillators, slowly drifting chorus and a soft attack |
| Amber felt | Keys | Electric piano with a rounded attack and gentle tremolo |
| Silver rain | Pluck | A struck string with a clear fundamental and darkening repeats |
| Lanterns | Organ | Drawbars, percussion and a slow rotary speaker |
| Porcelain | Mallet | Four resonating modes spread across the stereo field |
| Night garden | Choir | Vowel formants, octave shimmer and a long release |

Prism runs 24 voices in C++ through Oboe. The audio callback uses preallocated buffers and atomic control values. Each voice has its own pitch, touch brightness, amplitude and filter envelopes. The stereo chain includes rotary modulation, chorus, ping-pong delay, an eight-line reverb, tape and a peak limiter. The reverb keeps low bass dry, separates early reflections from the tail and uses balanced stereo taps. Mix and width changes are smoothed per sample.

## Build and test

Use JDK 17, Android SDK 36, NDK 28.2.13676358 and CMake 3.22.1.

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
./gradlew installStandardDebug
./gradlew installPersianDebug
```

Release APKs are under `app/build/outputs/apk/{standard,persian}/release/`. Run `./gradlew testDebugUnitTest -Pscreenshots` to record both galleries. Robolectric and Roborazzi capture the Compose UI using a silent preview synthesizer. The screenshot tests also check the language of visible and accessible text.

Run the native audio test on a host with a C++17 compiler.

```sh
g++ -std=c++17 -O2 -Wall -Wextra -I app/src/main/cpp \
  app/src/main/cpp/dsp/Synth.cpp app/src/test/cpp/synth_render_test.cpp -o synth_test
./synth_test out.wav
```

It checks tuning, short taps, chords and output levels, then sweeps effect parameters and checks mono output at 44.1, 48 and 96 kHz.

## Fonts

[Unbounded](https://github.com/googlefonts/unbounded), [Barlow Semi Condensed](https://github.com/jpt/barlow) and [Vazirmatn](https://github.com/rastikerdar/vazirmatn) are distributed under the SIL Open Font License. See [licenses](licenses/).
