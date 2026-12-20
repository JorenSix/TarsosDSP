package be.tarsos.dsp.io;

import java.io.IOException;
import java.util.Objects;

/** Converts interleaved PCM before dispatch. Frame counts and sample rate stay unchanged. */
public final class MonoAudioInputStream implements TarsosDSPAudioInputStream {
    private final TarsosDSPAudioInputStream source;
    private final TarsosDSPAudioFormat mono;
    private final TarsosDSPAudioFloatConverter converter;
    private final int channels, channel, frameSize, sampleSize;
    private final byte[] bytes;
    private final float[] samples;

    /** Average all channels. */
    public MonoAudioInputStream(TarsosDSPAudioInputStream source) {
        this(source, -1);
    }

    /** Select one zero-based channel, or use -1 for the mean. */
    public MonoAudioInputStream(TarsosDSPAudioInputStream source, int channel) {
        this.source = source;
        TarsosDSPAudioFormat input = source.getFormat();
        channels = input.getChannels();
        this.channel = channel;
        if (channels <= 0 || channel < -1 || channel >= channels)
            throw new IllegalArgumentException("Invalid channel " + channel);
        converter = TarsosDSPAudioFloatConverter.getConverter(input);
        frameSize = input.getFrameSize();
        if (converter == null || frameSize <= 0 || frameSize % channels != 0)
            throw new IllegalArgumentException("Expected packed PCM");
        sampleSize = frameSize / channels;
        mono = new TarsosDSPAudioFormat(input.getEncoding(), input.getSampleRate(),
                input.getSampleSizeInBits(), 1, sampleSize, input.getFrameRate(), input.isBigEndian());
        bytes = new byte[1024 * frameSize];
        samples = new float[1024 * channels];
    }

    @Override
    public int read(byte[] out, int offset, int length) throws IOException {
        Objects.checkFromIndexSize(offset, length, out.length);
        int requested = Math.min(1024, length / sampleSize) * frameSize;
        if (requested == 0) return 0;
        int count = 0;
        do {
            int n = source.read(bytes, count, requested - count);
            if (n < 0 && count == 0) return -1;
            if (n <= 0) throw new IOException("Incomplete PCM frame");
            count += n;
        } while (count % frameSize != 0);
        int frames = count / frameSize;
        if (channel >= 0 || channels == 1) {
            for (int i = 0; i < frames; i++)
                System.arraycopy(bytes, i * frameSize + Math.max(0, channel) * sampleSize,
                        out, offset + i * sampleSize, sampleSize);
        } else {
            converter.toFloatArray(bytes, 0, samples, 0, frames * channels);
            for (int i = 0; i < frames; i++) {
                double sum = 0;
                for (int c = 0; c < channels; c++) sum += samples[i * channels + c];
                samples[i] = (float) (sum / channels);
            }
            converter.toByteArray(samples, 0, frames, out, offset);
        }
        return frames * sampleSize;
    }

    @Override
    public long skip(long bytes) throws IOException {
        long skipped = source.skip(Math.multiplyExact(bytes / sampleSize, frameSize));
        if (skipped % frameSize != 0) throw new IOException("Unaligned PCM skip");
        return skipped / frameSize * sampleSize;
    }

    @Override public long getFrameLength() { return source.getFrameLength(); }
    @Override public TarsosDSPAudioFormat getFormat() { return mono; }
    @Override public void close() throws IOException { source.close(); }
}
