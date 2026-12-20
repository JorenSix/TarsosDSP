package be.tarsos.dsp;

/** Shared level calculations for events and silence detection. */
final class SignalLevel {
    private SignalLevel() {}

    static double rms(float[] samples) {
        double sum = 0;
        for (float sample : samples) sum += sample * sample;
        return Math.sqrt(sum / samples.length);
    }

    static double decibels(float[] samples) {
        return 20.0 * Math.log10(rms(samples));
    }
}
