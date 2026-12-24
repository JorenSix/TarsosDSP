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

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.mfcc.MFCC;
import be.tarsos.dsp.util.fft.HammingWindow;
import be.tarsos.dsp.util.fft.HannWindow;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

public class MFCCTest {
    @Test
    void existingConstructorsUseHamming() {
        AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(16000, 16, 1, true, false));
        event.setFloatBuffer(TestUtilities.audioBufferSine(16000, 440, 512, 0.5));
        MFCC defaults = new MFCC(512, 16000);
        MFCC configured = new MFCC(512, 16000, 30, 30, 133.3334f, 8000);
        MFCC explicit = new MFCC(512, 16000, 30, 30, 133.3334f, 8000, new HammingWindow());
        defaults.process(event);
        configured.process(event);
        explicit.process(event);
        assertArrayEquals(explicit.getMFCC(), defaults.getMFCC());
        assertArrayEquals(explicit.getMFCC(), configured.getMFCC());
    }

    @Test
    void hannMatchesManuallyWindowedInputAcrossFrames() {
        AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(16000, 16, 1, true, false));
        MFCC hann = new MFCC(512, 16000, 13, 26, 100, 7500, new HannWindow());
        MFCC unwindowed = new MFCC(512, 16000, 13, 26, 100, 7500, null);
        for (int frequency : new int[]{440, 880, 440}) {
            float[] samples = TestUtilities.audioBufferSine(16000, frequency, 512, 0.5);
            float[] original = samples.clone();
            event.setFloatBuffer(samples);
            hann.process(event);
            unwindowed.process(event);
            assertArrayEquals(original, samples);
            assertNotEquals(unwindowed.getMFCC()[0], hann.getMFCC()[0], 1e-4f);

            new HannWindow().apply(samples);
            unwindowed.process(event);
            assertArrayEquals(unwindowed.getMFCC(), hann.getMFCC(), 1e-4f);
        }
    }

    @Test
    void filterBankStaysWithinConfiguredFrequencies() {
        MFCC mfcc = new MFCC(1024, 44100, 40, 50, 300, 3000);
        int[] edges = mfcc.getCenterFrequencies();
        int lowest = Math.round(300 / 44100f * 1024);
        int highest = Math.round(3000 / 44100f * 1024);
        assertEquals(lowest, edges[0]);
        assertEquals(highest, edges[edges.length - 1]);

        // Energy outside 300 Hz to 3000 Hz does not reach any filter.
        float[] spectrum = new float[1024];
        Arrays.fill(spectrum, 0, lowest, 1);
        Arrays.fill(spectrum, highest + 1, spectrum.length, 1);
        assertArrayEquals(new float[50], mfcc.melFilter(spectrum, edges));
    }

    @Test
    void filterBankEndsAtNyquistAtMost() {
        for (int size : new int[]{511, 512, 1024}) {
            int[] defaults = new MFCC(size, 16000).getCenterFrequencies();
            assertEquals(size / 2, defaults[defaults.length - 1]);
            int[] tooHigh = new MFCC(size, 16000, 13, 26, 100, 16000).getCenterFrequencies();
            assertEquals(size / 2, tooHigh[tooHigh.length - 1]);
        }
    }

    @Test
    public void coefficientsForSineAndSilence() {
        MFCC mfcc = new MFCC(1024, 44100, 40, 50, 300, 3000);
        AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(44100, 16, 1, true, false));
        float[] sine = TestUtilities.audioBufferSine(44100, 440, 1024, 0.5);
        float[] original = sine.clone();
        event.setFloatBuffer(sine);
        mfcc.process(event);
        assertArrayEquals(original, sine);
        float[] coefficients = mfcc.getMFCC();
        assertEquals(40, coefficients.length);
        for (float coefficient : coefficients) assertTrue(Float.isFinite(coefficient));

        // Doubling the amplitude adds log(2) to each of the 50 log energies.
        for (int i = 0; i < sine.length; i++) sine[i] *= 2;
        mfcc.process(event);
        float[] louder = mfcc.getMFCC();
        assertEquals(50 * Math.log(2), louder[0] - coefficients[0], 1e-4);
        for (int i = 1; i < louder.length; i++) assertEquals(coefficients[i], louder[i], 1e-4f);

        // All 50 filters reach the -50 log floor on silence.
        event.clearFloatBuffer();
        mfcc.process(event);
        float[] expected = new float[40];
        expected[0] = -2500;
        assertArrayEquals(expected, mfcc.getMFCC(), 1e-4f);
    }
}
