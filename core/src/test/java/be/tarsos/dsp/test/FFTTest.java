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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
