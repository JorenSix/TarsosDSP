package be.tarsos.dsp;

import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;
import be.tarsos.dsp.io.TarsosDSPAudioInputStream;
import java.io.IOException;
import java.util.Arrays;

/** Converts fresh PCM frames and retains the processed overlap in the float domain. */
final class AudioBlockReader {
    private final TarsosDSPAudioInputStream stream;
    private final TarsosDSPAudioFloatConverter converter;
    private final int frameSize;
    private byte[] bytes;
    private float[] samples;
    private int overlap;
    private boolean first = true;
    private boolean eof;

    AudioBlockReader(TarsosDSPAudioInputStream stream, int size, int overlap) {
        this.stream = stream;
        frameSize = stream.getFormat().getFrameSize();
        converter = TarsosDSPAudioFloatConverter.getConverter(stream.getFormat());
        if (converter == null) throw new IllegalArgumentException("Unsupported PCM format");
        resize(size, overlap);
    }

    static void validate(int size, int overlap) {
        if (size <= 0 || overlap < 0 || overlap >= size)
            throw new IllegalArgumentException("Expected 0 <= overlap < buffer size");
    }

    void resize(int size, int overlap) {
        validate(size, overlap);
        bytes = new byte[Math.multiplyExact(size, frameSize)];
        samples = new float[size];
        this.overlap = overlap;
    }

    void setBuffer(float[] buffer) {
        if (buffer.length != samples.length) resize(buffer.length, overlap);
        samples = buffer;
    }

    int read(AudioEvent event, boolean padFirst, boolean padLast, ProcessorChain chain) throws IOException {
        if (eof) return 0;
        int offset = first && !padFirst ? 0 : overlap;
        int required = (samples.length - offset) * frameSize;
        int count = 0;
        while (count < required && !chain.isStopped()) {
            int n = stream.read(bytes, count, required - count);
            if (n < 0) {
                eof = true;
                break;
            }
            if (n == 0) throw new IOException("Audio stream made no progress");
            count += n;
        }
        if (count == 0 || chain.isStopped()) return 0;
        if (count % frameSize != 0) throw new IOException("Incomplete PCM frame");
        if (!first) System.arraycopy(samples, samples.length - overlap, samples, 0, overlap);
        first = false;
        int frames = count / frameSize;
        converter.toFloatArray(bytes, 0, samples, offset, frames);
        int valid = offset + frames;
        if (valid < samples.length) {
            if (padLast) Arrays.fill(samples, valid, samples.length, 0f);
            else samples = Arrays.copyOf(samples, valid);
        }
        event.setFloatBuffer(samples);
        event.setOverlap(offset);
        event.setBytesProcessing(count);
        return count;
    }
}
