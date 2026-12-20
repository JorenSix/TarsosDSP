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

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URL;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.io.MonoAudioInputStream;
import be.tarsos.dsp.io.PipedAudioStream;
import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;
import be.tarsos.dsp.io.TarsosDSPAudioInputStream;

/**
 * The Factory creates {@link AudioDispatcher} objects from various sources: the
 * configured default microphone, PCM wav files or PCM samples piped from a
 * sub-process. It depends on the javax.sound.* packages and does not work on Android.
 * 
 * @author Joren Six
 * @see AudioDispatcher
 */
public class AudioDispatcherFactory {

	/**
	 * Create a new AudioDispatcher connected to the default microphone. The default is defined by the 
	 * Java runtime by calling <pre>AudioSystem.getTargetDataLine(format)</pre>. 
	 * The microphone must support the format: 44100Hz sample rate, 16bits mono, signed big endian.   
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common.
	 * @return An audio dispatcher connected to the default microphone.
	 * @throws LineUnavailableException
	 */
	public static AudioDispatcher fromDefaultMicrophone(final int audioBufferSize, final int bufferOverlap) throws LineUnavailableException {
		return fromDefaultMicrophone(44100, audioBufferSize, bufferOverlap);
	}
	
	/**
	 * Create a new AudioDispatcher connected to the default microphone. The default is defined by the 
	 * Java runtime by calling <pre>AudioSystem.getTargetDataLine(format)</pre>. 
	 * The microphone must support the format of the requested sample rate, 16bits mono, signed big endian.   
	 * @param sampleRate
	 * 			The <b>requested</b> sample rate must be supported by the capture device. Nonstandard sample 
	 * 			rates can be problematic!
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common.
	 * @return An audio dispatcher connected to the default microphone.
	 * @throws LineUnavailableException
	 */
	public static AudioDispatcher fromDefaultMicrophone(final int sampleRate,final int audioBufferSize, final int bufferOverlap) throws LineUnavailableException {
		validate(audioBufferSize, bufferOverlap);
		if (sampleRate <= 0) throw new IllegalArgumentException("Expected a positive sample rate");
		AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, true);
		return capture(AudioSystem.getTargetDataLine(format), format, audioBufferSize, bufferOverlap);
	}

	/** Opens the selected microphone for signed 16-bit mono capture at 44.1 kHz. */
	public static AudioDispatcher fromMicrophone(Mixer.Info mixer, int size, int overlap)
			throws LineUnavailableException {
		validate(size, overlap);
		AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
		return capture(AudioSystem.getTargetDataLine(format, mixer), format, size, overlap);
	}

	static AudioDispatcher capture(TargetDataLine line, AudioFormat format, int size, int overlap)
			throws LineUnavailableException {
		try {
			line.open(format, Math.multiplyExact(size, format.getFrameSize()));
			line.start();
			return new AudioDispatcher(new JVMAudioInputStream(new AudioInputStream(line)), size, overlap);
		} catch (LineUnavailableException | RuntimeException | Error cause) {
			try { line.close(); } catch (RuntimeException close) { cause.addSuppressed(close); }
			throw cause;
		}
	}

	private static void validate(int size, int overlap) {
		if (size <= 0 || overlap < 0 || overlap >= size)
			throw new IllegalArgumentException("Expected 0 <= overlap < buffer size");
	}

	static AudioDispatcher own(TarsosDSPAudioInputStream input, int size, int overlap) {
		try {
			return new AudioDispatcher(input, size, overlap);
		} catch (RuntimeException | Error cause) {
			try { input.close(); } catch (IOException | RuntimeException close) { cause.addSuppressed(close); }
			throw cause;
		}
	}
	
	/**
	 * Create a stream from an array of bytes and use that to create a new
	 * AudioDispatcher.
	 * 
	 * @param byteArray
	 *            An array of bytes, containing audio information.
	 * @param audioFormat
	 *            The format of the audio represented using the bytes.
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common.
	 * @return A new AudioDispatcher.
	 * @throws UnsupportedAudioFileException
	 *             If the audio format is not supported.
	 */
	public static AudioDispatcher fromByteArray(final byte[] byteArray, final AudioFormat audioFormat,
			final int audioBufferSize, final int bufferOverlap) throws UnsupportedAudioFileException {
		final ByteArrayInputStream bais = new ByteArrayInputStream(byteArray);
		final long length = byteArray.length / audioFormat.getFrameSize();
		final AudioInputStream stream = new AudioInputStream(bais, audioFormat, length);
		TarsosDSPAudioInputStream audioStream = new JVMAudioInputStream(stream);
		return own(audioStream, audioBufferSize, bufferOverlap);
	}
	
	
	/**
	 * Create a stream from an URL and use that to create a new AudioDispatcher
	 * 
	 * @param audioURL
	 *            The URL describing the stream..
	 * @param audioBufferSize
	 *            The number of samples used in the buffer.
	 * @param bufferOverlap 
	 * @return A new audio processor.
	 * @throws UnsupportedAudioFileException
	 *             If the audio file is not supported.
	 * @throws IOException
	 *             When an error occurs reading the file.
	 */
	public static AudioDispatcher fromURL(final URL audioURL, final int audioBufferSize,final int bufferOverlap)
	throws UnsupportedAudioFileException, IOException {
		validate(audioBufferSize, bufferOverlap);
		final AudioInputStream stream = AudioSystem.getAudioInputStream(audioURL);
		TarsosDSPAudioInputStream audioStream = new JVMAudioInputStream(stream);
		return own(audioStream, audioBufferSize, bufferOverlap);
	}
	
	/**
	 * Create a stream from a piped sub process and use that to create a new
	 * {@link AudioDispatcher} The sub-process writes a WAV-header and
	 * PCM-samples to standard out. The header is ignored and the PCM samples
	 * are are captured and interpreted. Examples of executables that can
	 * convert audio in any format and write to stdout are ffmpeg and avconv.
	 * 
	 * @param source
	 *            The file or stream to capture.
	 * @param targetSampleRate
	 *            The target sample rate.
	 * @param audioBufferSize
	 *            The number of samples used in the buffer.
	 * @param bufferOverlap
	 * @return A new audioprocessor.
	 */
	public static AudioDispatcher fromPipe(final String source,final int targetSampleRate, final int audioBufferSize,final int bufferOverlap){
		return fromPipe(source, targetSampleRate, audioBufferSize, bufferOverlap,0);
	}
	
	/**
	 * Create a stream from a piped sub process and use that to create a new
	 * {@link AudioDispatcher} The sub-process writes a WAV-header and
	 * PCM-samples to standard out. The header is ignored and the PCM samples
	 * are are captured and interpreted. Examples of executables that can
	 * convert audio in any format and write to stdout are ffmpeg and avconv.
	 * 
	 * @param source
	 *            The file or stream to capture.
	 * @param targetSampleRate
	 *            The target sample rate.
	 * @param audioBufferSize
	 *            The number of samples used in the buffer.
	 * @param bufferOverlap
	 * @param startTimeOffset 
	 * 			  Number of seconds to skip
	 * @return A new audioprocessor.
	 */
	public static AudioDispatcher fromPipe(final String source,final int targetSampleRate, final int audioBufferSize,final int bufferOverlap,final double startTimeOffset){
		return fromPipe(source, targetSampleRate, audioBufferSize, bufferOverlap, startTimeOffset, -1);
	}
	
	/**
	 * Create a stream from a piped sub process and use that to create a new
	 * {@link AudioDispatcher} The sub-process writes a WAV-header and
	 * PCM-samples to standard out. The header is ignored and the PCM samples
	 * are are captured and interpreted. Examples of executables that can
	 * convert audio in any format and write to stdout are ffmpeg and avconv.
	 * 
	 * @param source
	 *            The file or stream to capture.
	 * @param targetSampleRate
	 *            The target sample rate.
	 * @param audioBufferSize
	 *            The number of samples used in the buffer.
	 * @param bufferOverlap
	 * @param startTimeOffset 
	 * 			  Number of seconds to skip
	 * @param numberOfSeconds
	 * 			  Number of seconds to pipe
	 * @return A new audioprocessor.
	 */
	public static AudioDispatcher fromPipe(final String source,final int targetSampleRate, final int audioBufferSize,final int bufferOverlap,final double startTimeOffset,final double numberOfSeconds){
		validate(audioBufferSize, bufferOverlap);
		if (targetSampleRate <= 0 || !Double.isFinite(startTimeOffset) || startTimeOffset < 0
				|| !Double.isFinite(numberOfSeconds))
			throw new IllegalArgumentException("Invalid decoder rate, offset or duration");
		File file = new File(source);
		if (!file.isFile() || !file.canRead()) {
			java.net.URI uri = java.net.URI.create(source);
			if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme())
					|| "https".equalsIgnoreCase(uri.getScheme())))
				throw new IllegalArgumentException("Expected a readable file or HTTP(S) URL");
		}
		PipedAudioStream pipe = new PipedAudioStream(source);
		return own(pipe.getMonoStream(targetSampleRate, startTimeOffset, numberOfSeconds),
				audioBufferSize, bufferOverlap);
	}
	
	
	/**
	 * Create a stream from a file and use that to create a new AudioDispatcher
	 * 
	 * @param audioFile
	 *            The file.
	 * @param audioBufferSize
	 *            The number of samples used in the buffer.
	 * @param bufferOverlap 
	 * @return A new audioprocessor.
	 * @throws UnsupportedAudioFileException
	 *             If the audio file is not supported.
	 * @throws IOException
	 *             When an error occurs reading the file.
	 */
	public static AudioDispatcher fromFile(final File audioFile, final int audioBufferSize,final int bufferOverlap)
			throws UnsupportedAudioFileException, IOException {
		validate(audioBufferSize, bufferOverlap);
		final AudioInputStream stream = AudioSystem.getAudioInputStream(audioFile);
		TarsosDSPAudioInputStream audioStream = new JVMAudioInputStream(stream);
		return own(audioStream, audioBufferSize, bufferOverlap);
	}
	
	/**
	 * Create a stream from an array of floats and use that to create a new
	 * AudioDispatcher.
	 * 
	 * @param floatArray
	 *            An array of floats, containing audio information.
	 * @param sampleRate 
	 * 			  The sample rate of the audio information contained in the buffer.
	 * @param audioBufferSize
	 *            The size of the buffer defines how much samples are processed
	 *            in one step. Common values are 1024,2048.
	 * @param bufferOverlap
	 *            How much consecutive buffers overlap (in samples). Half of the
	 *            AudioBufferSize is common.
	 * @return A new AudioDispatcher.
	 * @throws UnsupportedAudioFileException
	 *             If the audio format is not supported.
	 */
	public static AudioDispatcher fromFloatArray(final float[] floatArray, final int sampleRate, final int audioBufferSize, final int bufferOverlap) throws UnsupportedAudioFileException {
		final AudioFormat audioFormat = new AudioFormat(sampleRate, 16, 1, true, false);		
		final TarsosDSPAudioFloatConverter converter = TarsosDSPAudioFloatConverter.getConverter(JVMAudioInputStream.toTarsosDSPFormat(audioFormat));
		final byte[] byteArray = new byte[floatArray.length * audioFormat.getFrameSize()]; 
		converter.toByteArray(floatArray, byteArray);
		return AudioDispatcherFactory.fromByteArray(byteArray, audioFormat, audioBufferSize, bufferOverlap);
	}
	
	

    /**
     * Dispatch a packed integer PCM file with all channels averaged.
     * @param file packed integer PCM file
     * @param size mono block size in frames
     * @param overlap shared frames between consecutive blocks
     * @return a dispatcher that owns the input stream
     * @throws UnsupportedAudioFileException for unsupported audio formats
     * @throws IOException if the file cannot be opened
     */
    public static AudioDispatcher fromFileMono(File file, int size, int overlap)
            throws UnsupportedAudioFileException, IOException {
        return fromFileMono(file, size, overlap, -1);
    }

    /**
     * Dispatch a single zero-based channel, or -1 for the mean.
     * @param file packed integer PCM file
     * @param size mono block size in frames
     * @param overlap shared frames between consecutive blocks
     * @param channel zero-based channel index or -1 to average all channels
     * @return a dispatcher that owns the input stream
     * @throws UnsupportedAudioFileException for unsupported audio formats
     * @throws IOException if the file cannot be opened
     */
    public static AudioDispatcher fromFileMono(File file, int size, int overlap, int channel)
            throws UnsupportedAudioFileException, IOException {
        validate(size, overlap);
        AudioInputStream stream = AudioSystem.getAudioInputStream(file);
        try {
            AudioFormat format = stream.getFormat();
            if ((!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())
                    && !AudioFormat.Encoding.PCM_UNSIGNED.equals(format.getEncoding()))
                    || format.getFrameSize() != format.getChannels() * ((format.getSampleSizeInBits() + 7) / 8))
                throw new UnsupportedAudioFileException("Expected packed integer PCM");
            return new AudioDispatcher(new MonoAudioInputStream(new JVMAudioInputStream(stream), channel),
                    size, overlap);
        } catch (RuntimeException | UnsupportedAudioFileException ex) {
            try { stream.close(); } catch (IOException close) { ex.addSuppressed(close); }
            throw ex;
        }
    }
}
