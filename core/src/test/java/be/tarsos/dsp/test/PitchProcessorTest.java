package be.tarsos.dsp.test;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.pitch.PitchDetectionResult;
import be.tarsos.dsp.pitch.PitchProcessor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PitchProcessorTest {
    private final AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(44100, 16, 1, true, false));

    @Test void forwardsEachBufferAndResultWithoutCopying() {
        List<float[]> inputs = new ArrayList<>();
        List<PitchDetectionResult> outputs = new ArrayList<>();
        PitchDetectionResult first = new PitchDetectionResult();
        PitchDetectionResult second = new PitchDetectionResult();
        PitchProcessor processor = new PitchProcessor(buffer -> {
            inputs.add(buffer);
            return inputs.size() == 1 ? first : second;
        }, (result, received) -> {
            assertSame(event, received);
            outputs.add(result);
        });
        float[] a = {1, 0};
        float[] b = {0, 1};
        event.setFloatBuffer(a);
        assertTrue(processor.process(event));
        event.setFloatBuffer(b);
        assertTrue(processor.process(event));
        assertEquals(List.of(a, b), inputs);
        assertEquals(2, outputs.size());
        assertSame(first, outputs.get(0));
        assertSame(second, outputs.get(1));
    }

    @Test void enumConstructorStillDetectsPitch() {
        event.setFloatBuffer(TestUtilities.audioBufferSine(44100, 440, 2048, 0.5));
        List<Float> pitches = new ArrayList<>();
        PitchProcessor processor = new PitchProcessor(PitchProcessor.PitchEstimationAlgorithm.YIN,
                44100, 2048, (result, received) -> pitches.add(result.getPitch()));
        assertTrue(processor.process(event));
        assertEquals(1, pitches.size());
        assertEquals(440, pitches.get(0), 1.0);
    }
}
