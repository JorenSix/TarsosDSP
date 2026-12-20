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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import be.tarsos.dsp.pitch.PitchDetector;
import be.tarsos.dsp.pitch.PitchProcessor.PitchEstimationAlgorithm;
import org.junit.jupiter.api.Test;

public class PitchDetectorTests {
    private static void checkPitch(float[] samples, double hz, double tolerance, int... offsets) {
        for (PitchEstimationAlgorithm algorithm : PitchEstimationAlgorithm.values()) {
            PitchDetector detector = algorithm.getDetector(44100, 1024);
            for (int offset : offsets) {
                float[] frame = Arrays.copyOfRange(samples, offset, offset + 1024);
                assertEquals(hz, detector.getPitch(frame).getPitch(), tolerance, algorithm + " at sample " + offset);
            }
        }
    }

    @Test
    public void testSine() {
        checkPitch(TestUtilities.audioBufferSine(), 440, 1.5, 0, 1024, 2048);
    }

    @Test
    public void testFlute() {
        checkPitch(TestUtilities.audioBufferFlute(), 442, 2, 2048);
    }

    @Test
    public void testPiano() {
        checkPitch(TestUtilities.audioBufferPiano(), 443, 3, 0);
    }

    @Test
    public void testLowPiano() {
        checkPitch(TestUtilities.audioBufferLowPiano(), 130.81, 2, 0);
    }

    @Test
    public void testHighFlute() {
        float[] audioBuffer = TestUtilities.audioBufferHighFlute();
        // A direct Fourier scan of this excerpt peaks at 2012 Hz.
        // Restrict this high-register check to YIN and McLeod methods.
        for (PitchEstimationAlgorithm algorithm : new PitchEstimationAlgorithm[] {
                PitchEstimationAlgorithm.YIN, PitchEstimationAlgorithm.FFT_YIN, PitchEstimationAlgorithm.MPM}) {
            PitchDetector detector = algorithm.getDetector(44100, 1024);
            float[] excerpt = Arrays.copyOfRange(audioBuffer, 3000, 4024);
            assertEquals(2012, detector.getPitch(excerpt).getPitch(), 5, "High flute " + algorithm);
        }
    }
}
