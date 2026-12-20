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

import java.nio.ByteOrder;
import java.util.Arrays;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;

/** Generates silence in the fresh region of each block for additive synthesis. */
public class AudioGenerator implements Runnable {
	private final ProcessorChain chain = new ProcessorChain();
	private final TarsosDSPAudioFormat format;
	private final AudioEvent audioEvent;
	private float[] audioFloatBuffer;
	private int floatOverlap, floatStepSize;
	private volatile long samplesProcessed;

	/**
	 * Create a new generator.
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common (512, 1024) for an FFT.
	 */
	public AudioGenerator(final int audioBufferSize, final int bufferOverlap){

		this(audioBufferSize,bufferOverlap,44100);
	}

	public AudioGenerator(final int audioBufferSize, final int bufferOverlap,final int samplerate){

		format = getTargetAudioFormat(samplerate);

		setStepSizeAndOverlap(audioBufferSize, bufferOverlap);

		audioEvent = new AudioEvent(format);
		audioEvent.setFloatBuffer(audioFloatBuffer);

		samplesProcessed = 0;
	}

	/**
	 * Constructs the target audio format. The audio format is one channel
	 * signed PCM of a given sample rate.
	 * 
	 * @param targetSampleRate
	 *            The sample rate to convert to.
	 * @return The audio format after conversion.
	 */
	private TarsosDSPAudioFormat getTargetAudioFormat(int targetSampleRate) {
		TarsosDSPAudioFormat audioFormat = new TarsosDSPAudioFormat(TarsosDSPAudioFormat.Encoding.PCM_SIGNED, 
	        		targetSampleRate, 
	        		2 * 8, 
	        		1, 
	        		2 * 1, 
	        		targetSampleRate, 
	                ByteOrder.BIG_ENDIAN.equals(ByteOrder.nativeOrder()));
		 return audioFormat;
	}

	/**
	 * Set a new step size and overlap size. Both in number of samples. Watch
	 * out with this method: it should be called after a batch of samples is
	 * processed, not during.
	 * 
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common (512, 1024) for an FFT.
	 */
	public void setStepSizeAndOverlap(final int audioBufferSize, final int bufferOverlap){
		AudioBlockReader.validate(audioBufferSize, bufferOverlap);
		audioFloatBuffer = new float[audioBufferSize];
		floatOverlap = bufferOverlap;
		floatStepSize = audioFloatBuffer.length - floatOverlap;		
	}

	/**
	 * Adds an AudioProcessor to the chain of processors.
	 * 
	 * @param audioProcessor
	 *            The AudioProcessor to add.
	 */
	public void addAudioProcessor(final AudioProcessor audioProcessor) {
		chain.add(audioProcessor);
	}

	/**
	 * Removes an AudioProcessor to the chain of processors and calls processingFinished.
	 * 
	 * @param audioProcessor
	 *            The AudioProcessor to remove.
	 */
	public void removeAudioProcessor(final AudioProcessor audioProcessor) {
		chain.remove(audioProcessor);
	}

	@Override
	public void run() {
		try {
			while (!chain.isStopped()) {
				int step = floatStepSize;
				System.arraycopy(audioFloatBuffer, step, audioFloatBuffer, 0, floatOverlap);
				Arrays.fill(audioFloatBuffer, floatOverlap, audioFloatBuffer.length, 0f);
				audioEvent.setFloatBuffer(audioFloatBuffer);
				audioEvent.setOverlap(floatOverlap);
				audioEvent.setBytesProcessed(samplesProcessed * format.getFrameSize());
				audioEvent.setBytesProcessing(step * format.getFrameSize());
				samplesProcessed += step;
				chain.process(audioEvent);
			}
		} catch (RuntimeException | Error cause) {
			chain.terminate(cause);
			throw cause;
		}
	}

	public void stop() {
		chain.close();
	}

	public void resetTime(){
		samplesProcessed=0;
	}

	public TarsosDSPAudioFormat getFormat(){
		return format;
	}

	/**
	 * 
	 * @return The currently processed number of seconds.
	 */
	public float secondsProcessed(){
		return samplesProcessed / format.getSampleRate() / format.getChannels() ;
	}

}
