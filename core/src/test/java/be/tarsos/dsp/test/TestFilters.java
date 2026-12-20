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
import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import be.tarsos.dsp.SilenceDetector;
import be.tarsos.dsp.filters.HighPass;
import be.tarsos.dsp.filters.LowPassFS;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertTrue;


public class TestFilters {

	@Test
	public void testFilters() {
		//440Hz sample
		final float[] floatBuffer = TestUtilities.audioBufferSine();
		final AudioDispatcher dispatcher = TestUtilities.dispatcher(floatBuffer, 1024);

		//Filter the signal away
		dispatcher.addAudioProcessor(new LowPassFS(110, 44100));
		dispatcher.addAudioProcessor(new HighPass(1760, 44100));

		//test if it is filtered away
		final SilenceDetector detector = new SilenceDetector(-25,false);
		dispatcher.addAudioProcessor(new AudioProcessor() {
			@Override
			public boolean process(AudioEvent audioEvent) {
				assertTrue(detector.isSilence(audioEvent.getFloatBuffer()));
				return true;
			}

			@Override
			public void processingFinished() {

			}
		});
		dispatcher.run();
	}
}
