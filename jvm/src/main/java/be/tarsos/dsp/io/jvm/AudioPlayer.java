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


package be.tarsos.dsp.io.jvm;

import javax.sound.sampled.*;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;


/**
 * This AudioProcessor can be used to sync events with sound. It uses a pattern
 * described in JavaFX Special Effects Taking Java RIA to the Extreme with
 * Animation, Multimedia, and Game Element Chapter 9 page 185: <blockquote><i>
 * The variable line is the Java Sound object that actually makes the sound. The
 * write method on line is interesting because it blocks until it is ready for
 * more data. </i></blockquote> If this AudioProcessor chained with other
 * AudioProcessors the others should be able to operate in real time or process
 * the signal on a separate thread.
 * 
 * @author Joren Six
 */
public final class AudioPlayer implements AudioProcessor {
	/**
	 * The line to send sound to. Is also used to keep everything in sync.
	 */
	private final SourceDataLine line;

	
	private final AudioFormat format;

	/**
	 * Creates a new audio player.
	 * 
	 * @param format
	 *            The AudioFormat of the buffer.
	 * @throws LineUnavailableException
	 *             If no output line is available.
	 */
	public AudioPlayer(final AudioFormat format)	throws LineUnavailableException {
		this(format,1024);
	}
	
	public AudioPlayer(final AudioFormat format, int bufferSize) throws LineUnavailableException {
		this(format, bufferSize, AudioSystem.getSourceDataLine(format));
	}

	AudioPlayer(AudioFormat format, int bufferSize, SourceDataLine output) throws LineUnavailableException {
		this.format = format;
		line = output;
		try {
			if (bufferSize <= 0) throw new IllegalArgumentException("Expected positive buffer size");
			line.open(format, Math.multiplyExact(bufferSize, format.getFrameSize()));
			line.start();
		} catch (LineUnavailableException | RuntimeException | Error cause) {
			try { line.close(); } catch (RuntimeException close) { cause.addSuppressed(close); }
			throw cause;
		}
	}
	
	public AudioPlayer(final TarsosDSPAudioFormat format, int bufferSize) throws LineUnavailableException {
		this(JVMAudioInputStream.toAudioFormat(format),bufferSize);
	}
	public AudioPlayer(final TarsosDSPAudioFormat format) throws LineUnavailableException {
		this(JVMAudioInputStream.toAudioFormat(format));
	}
	
	public long getMicroSecondPosition(){
		return line.getMicrosecondPosition();
	}
	
	@Override
	public boolean process(AudioEvent audioEvent) {
		int offset = audioEvent.getOverlap() * format.getFrameSize();
		byte[] bytes = audioEvent.getByteBuffer();
		int end = audioEvent.getBufferSize() * format.getFrameSize();
		while (offset < end) {
			int written = line.write(bytes, offset, end - offset);
			if (written <= 0) {
				if (!line.isOpen()) return false;
				throw new IllegalStateException("Audio output made no progress");
			}
			offset += written;
		}
		return true;
	}

	@Override
	public void processingFinished() {
		try (SourceDataLine output = line) {
			try { output.drain(); }
			finally { output.stop(); }
		}
	}
}
