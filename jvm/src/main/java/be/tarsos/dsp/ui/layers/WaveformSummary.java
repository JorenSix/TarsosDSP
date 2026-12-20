package be.tarsos.dsp.ui.layers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Interleaved low/high pairs. Each successive level covers twice as much time per pair. */
final class WaveformSummary {
    private static final int BUCKET = 64;
    private final List<float[]> levels = new ArrayList<>();
    private final double framesPerMs;
    private final long frames;

    private WaveformSummary(float rate, long frames, float[] pairs) {
        this.frames = frames;
        framesPerMs = rate / 1000.0;
        levels.add(pairs);
        while (pairs.length > 2) {
            float[] merged = new float[2 * ((pairs.length + 3) / 4)];
            for (int i = 0; i < pairs.length; i += 4) {
                int next = Math.min(i + 2, pairs.length - 2);
                merged[i/2] = Math.min(pairs[i], pairs[next]);
                merged[i/2+1] = Math.max(pairs[i+1], pairs[next+1]);
            }
            pairs = merged;
            levels.add(pairs);
        }
    }

    /** Streaming accumulator, independent of input block size. */
    static final class Builder {
        private float[] pairs = new float[128];
        private long frames;
        private int used;

        void append(float[] input) {
            for (float sample : input) {
                if (frames++ % BUCKET == 0) {
                    if (used == pairs.length) pairs = Arrays.copyOf(pairs, used * 2);
                    pairs[used++] = sample;
                    pairs[used++] = sample;
                } else {
                    pairs[used-2] = Math.min(pairs[used-2], sample);
                    pairs[used-1] = Math.max(pairs[used-1], sample);
                }
            }
        }

        WaveformSummary finish(float rate) {
            return new WaveformSummary(rate, frames, Arrays.copyOf(pairs, used));
        }
    }

    interface Segment {
        void draw(double startMs, double endMs, float low, float high);
    }

    void visible(double startMs, double endMs, double pixelsPerMs, Segment segment) {
        if (frames == 0 || endMs <= startMs || pixelsPerMs <= 0) return;
        int level = 0;
        double width = BUCKET / framesPerMs;
        while (level + 1 < levels.size() && width * pixelsPerMs < 2.0 / 3) {
            width *= 2;
            level++;
        }
        float[] pairs = levels.get(level);
        int start = Math.max(0, (int) Math.floor(startMs / width));
        int end = Math.min(pairs.length / 2, (int) Math.ceil(endMs / width));
        for (int i = start; i < end; i++) {
            double left = Math.max(startMs, i * width);
            double right = Math.min(Math.min(endMs, frames / framesPerMs), (i+1) * width);
            if (right > left) segment.draw(left, right, pairs[2*i], pairs[2*i+1]);
        }
    }
}
