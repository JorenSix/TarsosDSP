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

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.FailureAwareAudioProcessor;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import java.io.*;
import java.nio.file.*;
import javax.sound.sampled.*;

/** Records PCM and replaces the destination only on normal completion or deliberate stop. */
public class WaveformWriter implements FailureAwareAudioProcessor {
    private final AudioFormat format;
    private final Path destination;
    private final Path raw;
    private final OutputStream stream;

    public WaveformWriter(AudioFormat format, String fileName) {
        this.format = format;
        destination = Path.of(fileName).toAbsolutePath();
        try {
            raw = Files.createTempFile("tarsos-", ".pcm");
            try {
                stream = new BufferedOutputStream(Files.newOutputStream(raw));
            } catch (IOException | RuntimeException e) {
                delete(raw, e);
                throw e;
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public WaveformWriter(TarsosDSPAudioFormat format, String fileName) {
        this(JVMAudioInputStream.toAudioFormat(format), fileName);
    }

    @Override public boolean process(AudioEvent event) {
        int offset = event.getOverlap() * format.getFrameSize();
        int count = (event.getBufferSize() - event.getOverlap()) * format.getFrameSize();
        try {
            stream.write(event.getByteBuffer(), offset, count);
            return true;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public void processingFinished() {
        Path staged = null;
        try {
            stream.close();
            long size = Files.size(raw);
            if (size > Integer.MAX_VALUE - 44) throw new IOException("Recording exceeds Java Sound WAV size limit");
            staged = Files.createTempFile(destination.getParent(), ".tarsos-", ".wav");
            try (AudioInputStream input = new AudioInputStream(Files.newInputStream(raw), format,
                    size / format.getFrameSize())) {
                AudioSystem.write(input, AudioFileFormat.Type.WAVE, staged.toFile());
            }
            Files.delete(raw);
            Files.move(staged, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            delete(raw, e);
            delete(staged, e);
            throw new UncheckedIOException(e);
        } catch (RuntimeException | Error e) {
            delete(raw, e);
            delete(staged, e);
            throw e;
        }
    }

    @Override public void processingFailed(Throwable cause) {
        try { stream.close(); } catch (IOException e) { cause.addSuppressed(e); }
        delete(raw, cause);
    }

    private static void delete(Path file, Throwable cause) {
        if (file == null) return;
        try { Files.deleteIfExists(file); }
        catch (IOException | RuntimeException e) { cause.addSuppressed(e); }
    }
}
