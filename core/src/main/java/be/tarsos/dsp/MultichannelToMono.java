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

package be.tarsos.dsp;

/**
 * Converts interleaved floats to mono, with overlap measured in individual
 * input samples. For PCM streams use {@link be.tarsos.dsp.io.MonoAudioInputStream}
 * before dispatch so the event format also describes mono audio.
 */
public class MultichannelToMono implements AudioProcessor {
	private final int channels;
	private final boolean mean;
	private float[] output;

	public MultichannelToMono(int numberOfChannels, boolean meanOfchannels) {
		if (numberOfChannels <= 0) throw new IllegalArgumentException("Expected positive channel count");
		channels = numberOfChannels;
		mean = meanOfchannels;
	}

	@Override
	public boolean process(AudioEvent audioEvent) {
		float[] buffer = audioEvent.getFloatBuffer();
		if (buffer.length % channels != 0 || audioEvent.getOverlap() % channels != 0)
			throw new IllegalArgumentException("Expected complete interleaved frames");
		int frames = buffer.length / channels;
		if (output == null || output.length != frames) output = new float[frames];
		for (int i = 0; i < frames; i++) {
			int offset = i * channels;
			if (mean) {
				double sum = 0;
				for (int j = 0; j < channels; j++) sum += buffer[offset + j];
				output[i] = (float) (sum / channels);
			} else {
				output[i] = buffer[offset];
			}
		}
		audioEvent.setFloatBuffer(output);
		audioEvent.setOverlap(audioEvent.getOverlap() / channels);
		return true;
	}

	@Override
	public void processingFinished() {}
}
