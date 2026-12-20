package be.tarsos.dsp.writer;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.FailureAwareAudioProcessor;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import java.io.*;

/**
 * Writes packed, WAV-compatible integer PCM. Takes ownership of the supplied file
 * and overwrites it in place. Use a separate destination if rollback is needed.
 */
public class WriterProcessor implements FailureAwareAudioProcessor {
    private final RandomAccessFile output;
    private final TarsosDSPAudioFormat format;
    private long audioLen;

    public WriterProcessor(TarsosDSPAudioFormat audioFormat, RandomAccessFile output) {
        this.output = output;
        format = audioFormat;
        try {
            int bits = format.getSampleSizeInBits();
            boolean unsigned = TarsosDSPAudioFormat.Encoding.PCM_UNSIGNED.equals(format.getEncoding());
            boolean signed = TarsosDSPAudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding());
            if (!((bits == 8 && unsigned) || (signed && !format.isBigEndian()
                    && (bits == 16 || bits == 24 || bits == 32)))
                    || format.getChannels() < 1 || format.getChannels() > 65535
                    || format.getFrameSize() != format.getChannels() * bits / 8
                    || format.getFrameSize() > 65535 || !(format.getSampleRate() > 0)
                    || format.getSampleRate() * (double) format.getFrameSize() > Integer.MAX_VALUE)
                throw new IllegalArgumentException("Expected unsigned 8-bit or signed little-endian 16/24/32-bit PCM");
            output.setLength(0);
            output.write(new byte[44]);
        } catch (IOException e) {
            processingFailed(e);
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            processingFailed(e);
            throw e;
        }
    }

    @Override public boolean process(AudioEvent event) {
        byte[] bytes = event.getByteBuffer();
        int offset = event.getOverlap() * format.getFrameSize();
        int length = bytes.length - offset;
        long next = audioLen + length;
        if (36 + next + (next & 1) > 0xffff_ffffL)
            throw new IllegalStateException("Recording exceeds RIFF size limit");
        try {
            output.write(bytes, offset, length);
            audioLen = next;
            return true;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public void processingFinished() {
        try (RandomAccessFile file = output) {
            WaveHeader header = new WaveHeader(WaveHeader.FORMAT_PCM, (short) format.getChannels(),
                    (int) format.getSampleRate(), (short) format.getSampleSizeInBits(), (int) audioLen);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(44);
            header.write(bytes);
            // RIFF counts the pad byte in the container length only.
            if ((audioLen & 1) != 0) file.write(0);
            file.seek(0);
            file.write(bytes.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public void processingFailed(Throwable cause) {
        try { output.close(); } catch (IOException close) { cause.addSuppressed(close); }
    }
}
