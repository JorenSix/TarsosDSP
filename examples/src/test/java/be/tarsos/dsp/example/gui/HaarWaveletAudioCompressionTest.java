package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.*;
import javax.swing.SwingUtilities;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static be.tarsos.dsp.example.gui.HaarWaveletAudioCompression.*;
import static org.junit.jupiter.api.Assertions.*;

class HaarWaveletAudioCompressionTest {
    @Test void musicIsAudibleAndRepeatsWithoutHardware() throws Exception {
        AudioDispatcher audio = open(null);
        audio.addAudioProcessor(new Effect());
        int repeat = 44100 * 8 / 32;
        AtomicInteger blocks = new AtomicInteger();
        audio.addAudioProcessor(new AudioProcessor() {
            float[] first;
            double power;
            @Override public boolean process(AudioEvent event) {
                int i = blocks.getAndIncrement();
                if (i == 0) first = event.getFloatBuffer().clone();
                power += event.getRMS() * event.getRMS();
                if (i == repeat) {
                    assertArrayEquals(first, event.getFloatBuffer());
                    assertTrue(Math.sqrt(power / repeat) > 0.05);
                    audio.stop();
                }
                return true;
            }
            @Override public void processingFinished() {}
        });
        audio.run();
        assertEquals(repeat + 1, blocks.get());
    }

    @Test void gainCompressionAndDepthApplyToTheNextBlock() {
        Effect effect = new Effect();
        AudioEvent event = new AudioEvent(new TarsosDSPAudioFormat(44100, 16, 1, true, false));
        float[] input = new float[32];
        for (int i = 0; i < input.length; i++) input[i] = (float) Math.sin(i*1.1) / 2;
        event.setFloatBuffer(input.clone());
        effect.settings = new Settings(100, 0, 16);
        effect.process(event);
        assertArrayEquals(input, event.getFloatBuffer(), 0.00004f);
        event.setFloatBuffer(input.clone());
        effect.settings = new Settings(100, 30, 16);
        effect.process(event);
        assertTrue(Math.abs(input[5] - event.getFloatBuffer()[5]) > 0.01);
        event.setFloatBuffer(input.clone());
        effect.settings = new Settings(0, 0, 16);
        effect.process(event);
        assertEquals(0, event.getRMS());
        event.setFloatBuffer(input.clone());
        effect.settings = new Settings(100, 0, 3);
        effect.process(event);
        for (float sample : event.getFloatBuffer()) assertEquals(Math.round(sample * 3), sample * 3, 0.00001);
    }

    @Test void localWavPreservesSampleRateAndPadsFinalBlock(@TempDir Path temp) throws Exception {
        File file = temp.resolve("example audio.wav").toFile();
        AudioFormat stereo = new AudioFormat(8000, 16, 2, true, false);
        try (AudioInputStream input = new AudioInputStream(new ByteArrayInputStream(new byte[132]), stereo, 33)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, file);
        }
        AudioDispatcher audio = open(file.toString());
        assertEquals(8000, audio.getFormat().getSampleRate());
        assertEquals(1, audio.getFormat().getChannels());
        audio.addAudioProcessor(new Effect());
        audio.run();
        assertEquals(33 / 8000.0, audio.secondsProcessed(), 1e-6);
    }

    @Test void stopDuringSetupClosesLateOutput() throws Exception {
        CountDownLatch opening = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        CountDownLatch closed = new CountDownLatch(1);
        Controls[] controls = new Controls[1];
        SwingUtilities.invokeAndWait(() -> {
            controls[0] = new Controls(null, format -> {
                opening.countDown();
                assertTrue(resume.await(5, TimeUnit.SECONDS));
                return new AudioProcessor() {
                    @Override public boolean process(AudioEvent event) { return fail("Unexpected playback"); }
                    @Override public void processingFinished() { closed.countDown(); }
                };
            });
            assertTrue(controls[0].play.isEnabled());
            assertFalse(controls[0].stop.isEnabled());
            controls[0].play.doClick(0);
        });
        assertTrue(opening.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(controls[0]::stop);
        resume.countDown();
        assertTrue(closed.await(5, TimeUnit.SECONDS));
    }
}
