package be.tarsos.dsp.test;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.MultichannelToMono;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.resample.RateTransposer;
import be.tarsos.dsp.resample.Resampler;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransformBufferTest {
    private final AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(44100, 16, 1, true, false));

    @Test
    void monoConvertsOverlapAndReusesStorage() {
        MultichannelToMono mono = new MultichannelToMono(2, true);
        event.setFloatBuffer(new float[]{1, -1, 0, 1});
        event.setOverlap(2);
        mono.process(event);
        float[] output = event.getFloatBuffer();
        assertArrayEquals(new float[]{0, 0.5f}, output);
        assertEquals(1, event.getOverlap());
        event.setFloatBuffer(new float[]{0, 1, 1, 1});
        event.setOverlap(0);
        mono.process(event);
        assertSame(output, event.getFloatBuffer());
        assertArrayEquals(new float[]{0.5f, 1}, output);
        event.setFloatBuffer(new float[]{1});
        assertThrows(IllegalArgumentException.class, () -> mono.process(event));
    }

    @Test
    void transposerPublishesExactlyTheGeneratedSamples() {
        for (double factor : new double[]{0.5, 1, 1.33, 4}) {
            RateTransposer processor = new RateTransposer(factor);
            Resampler reference = new Resampler(false, 0.1, 4);
            for (int length : new int[]{8, 1024, 1024, 9000}) {
                float[] input = new float[length + 3];
                for (int i = 0; i < input.length; i++) input[i] = (float) Math.sin(i * 0.1);
                event.setFloatBuffer(input);
                event.setOverlap(3);
                float[] expected = new float[4 * length + 128];
                Resampler.Result result = reference.process(factor, input, 3, length, false,
                        expected, 0, expected.length);
                assertEquals(length, result.inputSamplesConsumed);
                assertEquals(result.outputSamplesGenerated != 0, processor.process(event));
                assertEquals(0, event.getOverlap());
                assertArrayEquals(Arrays.copyOf(expected, result.outputSamplesGenerated), event.getFloatBuffer());
            }
        }
    }

    @Test
    void steadyRateReusesOutput() {
        RateTransposer processor = new RateTransposer(1);
        float[] input = new float[1024];
        float[] previous = null;
        for (int i = 0; i < 3; i++) {
            event.setFloatBuffer(input);
            assertTrue(processor.process(event));
            if (i == 2) assertSame(previous, event.getFloatBuffer());
            previous = event.getFloatBuffer();
        }
    }
}
