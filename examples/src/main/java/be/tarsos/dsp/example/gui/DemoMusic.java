package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;

/** Shared offline example for playback and analysis. */
final class DemoMusic {
    static final int RATE = 44100;
    static final TarsosDSPAudioFormat FORMAT = new TarsosDSPAudioFormat(RATE, 16, 1, true, false);

    private DemoMusic() {}

    /** Four bars of plucked arpeggios. Each beat fades to zero at both ends. */
    static byte[] pcm() {
        int[][] chords = {{60,64,67,71}, {57,60,64,67}, {53,57,60,64}, {55,59,62,69}};
        int[] pattern = {0, 2, 1, 3, 2, 1, 3, 2};
        int step = RATE / 4;
        float[] samples = new float[chords.length * pattern.length * step];
        int offset = 0;
        for (int[] chord : chords) {
            double bass = 220 * Math.pow(2, (chord[0] - 69) / 12.0);
            for (int index : pattern) {
                double pitch = 440 * Math.pow(2, (chord[index] - 69) / 12.0);
                for (int i = 0; i < step; i++) {
                    double t = i / (double) RATE;
                    double phase = 2 * Math.PI * pitch * t;
                    double envelope = Math.min(1, t * 250) * Math.exp(-7 * t)
                            * Math.min(1, (step - 1 - i) / 512.0);
                    samples[offset++] = (float) (envelope * (0.32 * Math.sin(phase)
                            + 0.12 * Math.sin(2 * phase) + 0.06 * Math.sin(4 * phase)
                            + 0.20 * Math.sin(2 * Math.PI * bass * t)));
                }
            }
        }
        byte[] pcm = new byte[samples.length * FORMAT.getFrameSize()];
        TarsosDSPAudioFloatConverter.getConverter(FORMAT).toByteArray(samples, pcm);
        return pcm;
    }
}
