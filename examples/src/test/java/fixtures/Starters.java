package fixtures;

import be.tarsos.dsp.example.TarsosDSPExampleStarter;

/** Outside the discovery package so these fixtures never appear in the real catalog. */
public class Starters {
    public static class Pitch extends TarsosDSPExampleStarter {
        public String[] arguments;
        @Override public String name() { return "pitch"; }
        @Override public boolean hasGUI() { return false; }
        @Override public void start(String... args) { arguments = args; }
    }

    public static class PitchShift extends Pitch {
        @Override public String name() { return "pitch_shift"; }
    }

    public static class Duplicate extends Pitch {}

    public static class Broken extends Pitch {
        public Broken() { throw new IllegalStateException("missing device"); }
    }
}
