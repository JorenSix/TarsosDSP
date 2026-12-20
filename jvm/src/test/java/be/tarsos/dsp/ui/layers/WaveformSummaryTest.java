package be.tarsos.dsp.ui.layers;

import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;
import be.tarsos.dsp.util.PitchConverter;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class WaveformSummaryTest {
    @Test void emptyAndPartialBucketsRespectRateAndExactDuration() {
        for (int rate : new int[]{8000, 44100, 48000}) {
            WaveformSummary.Builder builder = new WaveformSummary.Builder();
            builder.finish(rate).visible(0, 20, 1, (a, b, low, high) -> fail());
            float[] block = new float[4096];
            block[4095] = -1;
            builder.append(block);
            builder.append(new float[]{1, 0.5f});
            WaveformSummary summary = builder.finish(rate);
            List<Float> extrema = new ArrayList<>();
            summary.visible(4032 * 1000.0 / rate, 1000, 100, (a, b, low, high) -> {
                if (b - a < 0.00001) return;
                extrema.add(low);
                extrema.add(high);
                if (high == 1) assertEquals(4098 * 1000.0 / rate, b, 1e-8);
            });
            assertEquals(List.of(-1f, 0f, 0.5f, 1f), extrema);
            summary.visible(0, 5000, 0.0001, (a, b, low, high) -> {
                assertEquals(-1f, low);
                assertEquals(1f, high);
            });
        }
    }

    @Test void longTrackPreservesBothEndsAndDrawsInProportionToVisiblePixels() {
        int rate = 44100;
        int frames = rate * 60 * 21;
        WaveformSummary.Builder builder = new WaveformSummary.Builder();
        float[] block = new float[4096];
        block[0] = 0.75f;
        for (int pos = 0; pos < frames; pos += block.length) {
            if (pos > 0) block[0] = 0;
            if (frames - pos <= block.length) {
                block[frames - pos - 1] = -1;
                builder.append(Arrays.copyOf(block, frames - pos));
            } else builder.append(block);
        }
        WaveformSummary summary = builder.finish(rate);
        double length = frames * 1000.0 / rate;
        List<Float> peaks = new ArrayList<>();
        summary.visible(0, length, 800 / length, (a, b, low, high) -> peaks.add(low+high));
        assertEquals(0.75f, peaks.get(0));
        assertEquals(-1f, peaks.get(peaks.size()-1));
        assertTrue(peaks.size() <= 1202);
        peaks.clear();
        summary.visible(length-100, length, 1, (a, b, low, high) -> peaks.add(low));
        assertEquals(-1f, peaks.get(peaks.size()-1));
        assertTrue(peaks.size() <= 70);
    }

    @Test void pitchAndLagFollowSourceRate() throws Exception {
        for (int rate : new int[]{8000, 44100, 48000}) {
            float[] samples = new float[8192];
            for (int i = 0; i < samples.length; i++)
                samples[i] = (float) Math.sin(2 * Math.PI * i * 440 / rate);
            TreeMap<Double, Float> contour = PitchContourLayer.analyze(
                    AudioDispatcherFactory.fromFloatArray(samples, rate, 2048, 1024), 2048);
            assertEquals(-2048.0 / rate, contour.firstKey(), 1e-7);
            assertEquals(440, PitchConverter.absoluteCentToHertz(contour.firstEntry().getValue()), 2);
        }
    }
}
