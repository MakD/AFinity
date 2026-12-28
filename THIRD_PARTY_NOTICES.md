This project is licensed under the GNU General Public License v3.0.

The following third-party assets are included:

---

## Tabler Icons

MIT License

Copyright (c) 2020–2025 Paweł Kuna

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

---

## Plezy

GNU General Public License v3.0

https://github.com/edde746/plezy

The Dolby Vision Profile 7 to HDR10 base layer conversion in
`app/src/main/java/com/makd/afinity/player/dovi/` is adapted from Plezy's
`DoviConvertingTrackOutput`, `BufferedTransformingTrackOutput` and
`DoviExtractorWrapper` (HEVC strip mode).

The mpv video plane setup in
`app/src/main/java/com/makd/afinity/player/mpv/MpvVideoLayout.kt` (separate
video and subtitle/OSD surfaces, video rect sizing) and the decode and output
routing in `MPVPlayer.kt` are adapted from Plezy's Android `MpvVideoView` and
mpv player core.

The mpv surround passthrough checks in
`app/src/main/java/com/makd/afinity/player/mpv/MpvPassthrough.kt` (which Dolby
and DTS formats the audio route and HDMI sink can carry, and the `audio-spdif`
list built from them) are adapted from Plezy's `AudioOutputPolicy`
(commit `6d23e177`).

The Korean subtitle font `go-noto-kurrent-hangul.ttf` is Plezy's subset of Go
Noto Kurrent (see Go Noto Universal below).

---

## Go Noto Universal

SIL Open Font License 1.1

https://github.com/satbyy/go-noto-universal

The mpv subtitle fonts in `app/src/main/assets/subtitle_fonts/` come from the
v7.0 release, which merges Google's Noto fonts
(https://github.com/notofonts). The licence text is in `OFL.txt` beside them.

---

## mpv-build

GNU General Public License v3.0

https://github.com/edde746/mpv-build

AFinity's MPV player uses the prebuilt `mpv-android` AAR (libmpv with the
`mediacodec` direct video output, FFmpeg, libass and their dependencies),
published by mpv-build to https://maven.edde746.dev/ as
`dev.edde746:mpv-android`. The AAR carries each component's licence text.
