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
}
