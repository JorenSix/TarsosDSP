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

import be.tarsos.dsp.util.fft.FFT;
import be.tarsos.dsp.util.fft.HammingWindow;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FFTTest {
    @Test
    public void testForwardAndBackwardsFFT() {
        for (int size : new int[]{1024, 1000}) {
            FFT fft = new FFT(size);
            int bin = 17;
            float[] original = TestUtilities.audioBufferSine(size, bin, size, 0.5);
            float[] data = original.clone();
            fft.forwardTransform(data);
            // The real FFT packs the positive-frequency sine in the imaginary slot.
            for (int i = 0; i < size; i++) {
                float expected = i == 2 * bin + 1 ? -size / 4f : 0f;
                assertEquals(expected, data[i], 1e-4f, "Packed index " + i);
            }
            fft.backwardsTransform(data);
            assertArrayEquals(original, data, 1e-6f);
        }
    }

    @Test
    void windowedTransformsUseOnlyTheConfiguredSamples() {
        for (int size : new int[]{8, 9}) {
            float[] weights = new HammingWindow().generateCurve(size);
            for (int components : new int[]{1, 2}) {
                int length = components * size;
                float[] data = new float[length + 3];
                float[] reference = new float[length];
                for (int i = 0; i < length; i++) {
                    data[i] = (i + 1) / (float) length;
                    reference[i] = data[i] * weights[i / components];
                }
                Arrays.fill(data, length, data.length, -42f);
                FFT plain = new FFT(size);
                FFT windowed = new FFT(size, new HammingWindow());
                if (components == 1) {
                    plain.forwardTransform(reference);
                    windowed.forwardTransform(data);
                } else {
                    plain.complexForwardTransform(reference);
                    windowed.complexForwardTransform(data);
                }
                assertArrayEquals(reference, Arrays.copyOf(data, length), 1e-6f);
                for (int i = length; i < data.length; i++) assertEquals(-42f, data[i]);
            }
        }
    }

    @Test
    void shortInputsFailBeforeAnySamplesAreChanged() {
        for (FFT fft : new FFT[]{new FFT(9), new FFT(9, new HammingWindow())}) {
            float[] real = new float[8];
            float[] complex = new float[17];
            Arrays.fill(real, 1f);
            Arrays.fill(complex, -1f);
            float[] originalReal = real.clone();
            float[] originalComplex = complex.clone();
            assertThrows(IllegalArgumentException.class, () -> fft.forwardTransform(real));
            assertThrows(IllegalArgumentException.class, () -> fft.complexForwardTransform(complex));
            assertArrayEquals(originalReal, real);
            assertArrayEquals(originalComplex, complex);
        }
    }
}
