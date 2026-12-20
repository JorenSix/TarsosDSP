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

package be.tarsos.dsp.resample;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;


/**
 * Streaming rate conversion for pitch shifting. A factor of 0.5 doubles pitch
 * at the original playback rate, and 2.0 halves it. Only fresh samples enter
 * the filter. Output blocks have no overlap and can vary in length.
 * The filter needs lookahead, so the first blocks may produce no output.
 * For offline conversion with explicit tail flushing use {@link Resampler}.
 * @author Joren Six
 */
public class RateTransposer implements AudioProcessor {
	private volatile double factor;
	private final Resampler resampler = new Resampler(false, 0.1, 4.0);
	private final Buffers buffers = new Buffers();
	private float[] output = new float[0];
	private float[] alternate = output;

	public RateTransposer(double factor) {
		this.factor = factor;
	}

	public void setFactor(double tempo) {
		this.factor = tempo;
	}

	@Override
	public boolean process(AudioEvent audioEvent) {
		buffers.input = audioEvent.getFloatBuffer();
		buffers.position = audioEvent.getOverlap();
		buffers.generated = 0;
		resampler.process(factor, buffers, false);
		buffers.input = null;

		// Fractional ratios commonly alternate between two adjacent block sizes.
		if (output.length != buffers.generated) {
			float[] next = alternate.length == buffers.generated ? alternate : new float[buffers.generated];
			alternate = output;
			output = next;
		}
		System.arraycopy(buffers.workspace, 0, output, 0, output.length);
		audioEvent.setFloatBuffer(output);
		audioEvent.setOverlap(0);
		return output.length != 0;
	}

	@Override
	public void processingFinished() {}

	/** Accept the full result, even if the resampler emits several chunks. */
	private static final class Buffers implements SampleBuffers {
		private float[] input;
		private float[] workspace = new float[0];
		private int position;
		private int generated;

		@Override public int getInputBufferLength() { return input.length - position; }
		@Override public int getOutputBufferLength() { return Integer.MAX_VALUE; }

		@Override
		public void produceInput(float[] array, int offset, int length) {
			System.arraycopy(input, position, array, offset, length);
			position += length;
		}

		@Override
		public void consumeOutput(float[] array, int offset, int length) {
			int required = Math.addExact(generated, length);
			if (workspace.length < required)
				workspace = java.util.Arrays.copyOf(workspace, Math.max(required, workspace.length * 2));
			System.arraycopy(array, offset, workspace, generated, length);
			generated = required;
		}
	}
}
