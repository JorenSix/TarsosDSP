# TarsosDSP releases

## 2.6.0

Explore a recording in **Audio Explorer**, configure a pitch detector for your instrument, or choose the analysis window for your MFCC features. This release also improves streaming, recording and playback reliability.

### Try it

Download [the standalone examples JAR](https://github.com/JorenSix/TarsosDSP/releases/download/v2.6.0/tarsosdsp-examples-2.6.0.jar) and run it with Java 17 or newer.

```sh
java -jar tarsosdsp-examples-2.6.0.jar
```

Open Audio Explorer for a built-in musical example, linked waveform and spectrogram views, pitch and beat detection. The microphone demos now share a device chooser with explicit Start and Stop controls.

### Use the library

The libraries require Java 11 or newer. Choose core for pure Java DSP or jvm for desktop audio and Swing. The JVM module brings in core automatically. For manual desktop installation, download both library JARs.

```groovy
repositories {
    maven { url = "https://mvn.0110.be/releases" }
}
dependencies {
    implementation 'be.tarsos.dsp:jvm:2.6.0'
}
```

### Changes since 2.5

- Supply a configured `PitchDetector` to `PitchProcessor`. Choose an MFCC window or keep the Hamming default.
- Windowed FFTs now respect transform boundaries and weight both components of complex samples. Short inputs fail before modification.
- Corrected overlap handling, generator buffer reuse and timestamps. Reduced allocations in several processing loops.
- Waveforms use multiresolution summaries. Pitch contours use the source sample rate. Removing a visualization layer cancels its background work.
- Improved decoder shutdown, partial playback writes and audio device cleanup. JVM WAV recording preserves the previous file on processing failure.

### Upgrading

- **Install FFmpeg** for compressed audio and streams. Automatic downloads have been removed. Put FFmpeg on PATH or use `PipeDecoder.forExecutable(path)`.
- For multichannel PCM use `AudioDispatcherFactory.fromFileMono` to average channels or select one. The legacy file dispatcher retains its original layout.
- Timestamps describe newly read frames. Check code that relies on overlapping buffers or fixed output lengths from `RateTransposer`.
- `WaveformWriter` saves on normal completion or intentional stop and requires atomic file replacement. Implement `FailureAwareAudioProcessor` for custom failure handling.

Thanks to @rohankhayech (#215), @HichemMaiza (#222), @jeffmasty (#228), @sjkrsmith (#140) and everyone who reported issues and tested TarsosDSP.

[Guide and Javadoc](https://jorensix.github.io/TarsosDSP/) · [Source history](https://github.com/JorenSix/TarsosDSP/commits/v2.6.0/) · [Earlier releases](https://github.com/JorenSix/TarsosDSP/blob/v2.6.0/README.md#changelog)
