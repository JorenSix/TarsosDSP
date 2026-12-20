/*
 *      _______                       _____   _____ _____
 *     |__   __|                     |  __ \ / ____|  __ \
 *        | | __ _ _ __ ___  ___  ___| |  | | (___ | |__) |
 *        | |/ _` | '__/ __|/ _ \/ __| |  | |\___ \|  ___/
 *        | | (_| | |  \__ \ (_) \__ \ |__| |____) | |
 *        |_|\__,_|_|  |___/\___/|___/_____/|_____/|_|
 *
 * -------------------------------------------------------------
 *
 * TarsosDSP is developed by Joren Six at IPEM, University Ghent
 *
 * -------------------------------------------------------------
 *
 *  Info: http://0110.be/tag/TarsosDSP
 *  Github: https://github.com/JorenSix/TarsosDSP
 *  Releases: http://0110.be/releases/TarsosDSP/
 *
 *  TarsosDSP includes modified source code by various authors,
 *  for credits and info, see README.
 *
 */


package be.tarsos.dsp.test;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.io.UniversalAudioInputStream;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TestUtilities {
    static AudioDispatcher dispatcher(float[] samples, int size) {
        TarsosDSPAudioFormat format = new TarsosDSPAudioFormat(44100, 16, 1, true, false);
        assertEquals(2, format.getFrameSize(), "16-bit mono frame size");
        byte[] pcm = new byte[samples.length * format.getFrameSize()];
        TarsosDSPAudioFloatConverter.getConverter(format).toByteArray(samples, pcm);
        return new AudioDispatcher(new UniversalAudioInputStream(new ByteArrayInputStream(pcm), format), size, 0);
    }

    public static float[] audioBufferSine() {
        final double sampleRate = 44100.0;
        final double f0 = 440.0;
        final double amplitudeF0 = 0.5;
        final double seconds = 4.0;
        return audioBufferSine(sampleRate,f0,(int) (sampleRate*seconds), amplitudeF0);
    }

    public static float[] audioBufferSine(double sampleRate, double f0, int numberOfSamples, double amplitudeF0) {
        final float[] buffer = new float[numberOfSamples];
        for (int sample = 0; sample < buffer.length; sample++) {
            final double time = sample / sampleRate;
            buffer[sample] = (float) (amplitudeF0 * Math.sin(2 * Math.PI * f0 * time));
        }
        return buffer;
    }

    static float[] audioBufferSilence() {
        return new float[44100 / 2];
    }
}
