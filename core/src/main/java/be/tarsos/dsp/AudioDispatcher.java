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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.atomic.AtomicBoolean;
import be.tarsos.dsp.io.TarsosDSPAudioInputStream;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;

/** Dispatches one stream on the calling thread. Use mono PCM or wrap interleaved input in {@link be.tarsos.dsp.io.MonoAudioInputStream}. */
public class AudioDispatcher implements Runnable {
	private final ProcessorChain chain = new ProcessorChain();
	private final TarsosDSPAudioFormat format;
	private final AudioEvent audioEvent;
	private final TarsosDSPAudioInputStream audioInputStream;
	private final AudioBlockReader reader;
	private final AtomicBoolean closed = new AtomicBoolean();
	private long bytesToSkip;
	private volatile long bytesProcessed;
	private boolean zeroPadFirstBuffer;
	private boolean zeroPadLastBuffer = true;

	/**
	 * Create a new dispatcher from a stream.
	 * 
	 * @param stream
	 *            The stream to read data from.
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common (512, 1024) for an FFT.
	 */
	public AudioDispatcher(final TarsosDSPAudioInputStream stream, final int audioBufferSize, final int bufferOverlap){
		audioInputStream = stream;
		format = stream.getFormat();
		reader = new AudioBlockReader(stream, audioBufferSize, bufferOverlap);
		audioEvent = new AudioEvent(format);
		audioEvent.setFrameLength(stream.getFrameLength());
	}
	/**
	 * Skip a number of seconds before processing the stream.
	 * @param seconds The number of seconds to skip
	 */
	public void skip(double seconds){
		bytesToSkip = Math.round(seconds * format.getSampleRate()) * format.getFrameSize(); 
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
		reader.resize(audioBufferSize, bufferOverlap);
	}
	
	/**
	 * If enabled, the first block contains one hop of input preceded by zero overlap.
	 * E.g. if the buffer is 2048 and the hop size is 48 then you get 2000x0 and 48 filled audio samples
	 * @param zeroPadFirstBuffer true if the buffer should be zeroPadFirstBuffer, false otherwise.
	 */
	public void setZeroPadFirstBuffer(boolean zeroPadFirstBuffer){
		this.zeroPadFirstBuffer = zeroPadFirstBuffer;		
	}
	
	/**
	 * If zero pad last buffer is true then the last buffer is filled with zeros until the normal amount
	 * of elements are present in the buffer. Otherwise the buffer only contains the last elements and no zeros.
	 * By default it is set to true.
	 * 
	 * @param zeroPadLastBuffer A boolean to control whether the last buffer is zero-padded.
	 */
	public void setZeroPadLastBuffer(boolean zeroPadLastBuffer) {
		this.zeroPadLastBuffer = zeroPadLastBuffer;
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
	 * Removes an AudioProcessor to the chain of processors and calls its <code>processingFinished</code> method.
	 * 
	 * @param audioProcessor
	 *            The AudioProcessor to remove.
	 */
	public void removeAudioProcessor(final AudioProcessor audioProcessor) {
		chain.remove(audioProcessor);
	}

	@Override
	public void run() {
		try (AutoCloseableInput input = this::closeInput) {
			dispatch(chain);
		} catch (RuntimeException | Error cause) {
			chain.terminate(cause);
			throw cause;
		}
		chain.close();
	}

	private void dispatch(ProcessorChain processors) {
		try {
			if (processors.isStopped()) return;
			while (bytesProcessed < bytesToSkip && !processors.isStopped()) {
				long skipped = audioInputStream.skip(bytesToSkip - bytesProcessed);
				if (skipped <= 0) throw new IOException("Cannot skip to requested position");
				bytesProcessed += skipped;
			}
			while (!processors.isStopped()) {
				int count = reader.read(audioEvent, zeroPadFirstBuffer, zeroPadLastBuffer, processors);
				if (count == 0) break;
				audioEvent.setBytesProcessed(bytesProcessed);
				processors.process(audioEvent);
				bytesProcessed += count;
			}
		} catch (IOException ex) {
			if (!cancelled) throw new UncheckedIOException(ex);
		}
	}

	private volatile boolean cancelled;

	private interface AutoCloseableInput extends AutoCloseable {
		void close();
	}

	private void closeInput() {
		if (closed.compareAndSet(false, true)) {
			try {
				audioInputStream.close();
			} catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		}
	}

	/** Cancel processing. An active callback finishes before its cleanup runs. */
	public void stop() {
		cancelled = true;
		try (AutoCloseableInput input = this::closeInput) {
			chain.close();
		}
	}

	/**
	 * The current format used to convert floats to bytes and back.
	 * @return The current format used to convert floats to bytes and back.
	 */
	public TarsosDSPAudioFormat getFormat(){
		return format;
	}
	
	/**
	 * 
	 * @return The currently processed number of seconds.
	 */
	public float secondsProcessed(){
		return bytesProcessed / format.getFrameSize() / format.getSampleRate() ;
	}

	/**
	 * Set a new audio buffer
	 * @param audioBuffer The audio buffer to use.
	 */
	public void setAudioFloatBuffer(float[] audioBuffer){
		reader.setBuffer(audioBuffer);
	}
	/**
	 * @return True if the dispatcher is stopped or the end of stream has been reached.
	 */
	public boolean isStopped(){
		return chain.isStopped();
	}
	
}
