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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class MFCCTest {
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
