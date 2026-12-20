package be.tarsos.dsp.test;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.effects.FlangerEffect;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class FlangerEffectTest {
    @Test void drySetterComplementsWetLevel() {
        FlangerEffect effect = new FlangerEffect(0.004, 1, 1000, 250);
        effect.setDry(0.25);
        AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(1000, 16, 1, true, false));
        event.setFloatBuffer(new float[]{1, 1, 1, 0});
        effect.process(event);
        assertArrayEquals(new float[]{1, 0.25f, 0.25f, 0.75f}, event.getFloatBuffer(), 1e-6f);
    }
}
