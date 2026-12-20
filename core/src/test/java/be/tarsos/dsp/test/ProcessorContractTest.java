package be.tarsos.dsp.test;

import be.tarsos.dsp.*;
import be.tarsos.dsp.io.*;
import be.tarsos.dsp.mfcc.MFCC;
import be.tarsos.dsp.onsets.*;
import be.tarsos.dsp.pitch.*;
import be.tarsos.dsp.util.fft.*;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProcessorContractTest {
    private static final TarsosDSPAudioFormat FORMAT = new TarsosDSPAudioFormat(44100, 16, 1, true, false);

    @Test void analyzersPreserveSamplesAndMetadata() {
        AudioEvent event = new AudioEvent(FORMAT);
        float[] input = new float[1024];
        input[0] = 1;
        event.setFloatBuffer(input);
        event.setOverlap(128);
        for (AudioProcessor analyzer : new AudioProcessor[]{
                new PercussionOnsetDetector(44100, 1024, 128, (t, s) -> {}),
                new GeneralizedGoertzel(44100, 1024, new double[]{440}, (t, a, b, c, d) -> {}),
                new SpectralPeakProcessor(1024, 128, 44100), new ComplexOnsetDetector(1024), new MFCC(1024, 44100), new SilenceDetector()}) {
            float[] expected = input.clone();
            analyzer.process(event);
            assertSame(input, event.getFloatBuffer());
            assertArrayEquals(expected, input);
            assertEquals(128, event.getOverlap());
        }
    }

    @Test void windowedComplexFftAppliesOneWeightPerPair() {
        float[] input = {1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16};
        float[] reference = input.clone();
        float[] weights = new HannWindow().generateCurve(8);
        for (int i = 0; i < reference.length; i++) reference[i] *= weights[i/2];
        new FFT(8).complexForwardTransform(reference);
        new FFT(8, new HannWindow()).complexForwardTransform(input);
        assertArrayEquals(reference, input, 1e-5f);
    }

    @Test void silenceAfterToneHasFiniteConfidence() {
        float[] samples = new float[1024];
        for (PitchProcessor.PitchEstimationAlgorithm a : PitchProcessor.PitchEstimationAlgorithm.values()) {
            PitchDetector detector = a.getDetector(44100, samples.length);
            for (int i = 0; i < samples.length; i++) samples[i] = (float) Math.sin(2*Math.PI*440*i/44100);
            float pitch = detector.getPitch(samples).getPitch();
            assertEquals(pitch, detector.getPitch(samples).getPitch(), 0.01, a.name());
            Arrays.fill(samples, 0);
            PitchDetectionResult silence = detector.getPitch(samples);
            assertFalse(silence.isPitched(), a.name());
            assertTrue(Float.isFinite(silence.getProbability()), a.name());
        }
    }

    @Test void monoPreservesAllFramesAndChannelOrder() throws Exception {
        TarsosDSPAudioFormat stereo = new TarsosDSPAudioFormat(44100, 16, 2, true, false);
        byte[] raw = {0,1,0,3,0,2,0,4,0,3,0,5,0,4,0,6};
        for (int channel = -1; channel < 2; channel++) {
            MonoAudioInputStream mono = new MonoAudioInputStream(
                    new UniversalAudioInputStream(new ByteArrayInputStream(raw), stereo), channel);
            assertEquals(1, mono.getFormat().getChannels());
            byte[] out = new byte[10];
            assertEquals(8, mono.read(out, 2, 8));
            assertEquals(-1, mono.read(out, 0, 2));
            float[] samples = new float[4];
            TarsosDSPAudioFloatConverter.getConverter(FORMAT).toFloatArray(out, 2, samples, 0, 4);
            for (int i = 0; i < samples.length; i++) {
                int value = i + (channel == -1 ? 2 : 1 + channel*2);
                assertEquals(value*256.0/32767, samples[i], 1.1/32767);
            }
        }
    }

    @Test void pitchShifterClearsReusedOutput() {
        AudioEvent e = new AudioEvent(FORMAT);
        PitchShifter shift = new PitchShifter(1, 44100, 512, 384);
        float[] silence = new float[512];
        e.setFloatBuffer(silence);
        shift.process(e);
        float[] output = e.getFloatBuffer();
        Arrays.fill(output, 1);
        e.setFloatBuffer(silence);
        shift.process(e);
        assertSame(output, e.getFloatBuffer());
        assertArrayEquals(silence, output);
    }
}
