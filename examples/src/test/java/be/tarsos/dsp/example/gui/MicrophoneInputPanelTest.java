package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.io.UniversalAudioInputStream;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.Mixer;
import javax.swing.*;
import java.awt.BorderLayout;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MicrophoneInputPanelTest {
    private static final Mixer.Info MIC = new Mixer.Info("USB mic", "Vendor", "Input", "1") {};

    @Test
    void refreshAndSelectionDoNotStartCapture() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicInteger calls = new AtomicInteger();
            var panel = new MicrophoneInputPanel(512, d -> fail("Unexpected start"),
                    () -> calls.getAndIncrement() == 0 ? List.of() : List.of(MIC));
            var layout = (BorderLayout) panel.getLayout();
            var devices = (JComboBox<?>) layout.getLayoutComponent(BorderLayout.CENTER);
            var actions = (JPanel) layout.getLayoutComponent(BorderLayout.EAST);
            var refresh = (JButton) actions.getComponent(0);
            var start = (JButton) actions.getComponent(1);
            assertFalse(start.isEnabled());
            refresh.doClick(0);
            assertTrue(start.isEnabled());
            assertSame(MIC, devices.getSelectedItem());
            assertEquals("Start", start.getText());
            assertEquals("Microphone off", ((JLabel) layout.getLayoutComponent(BorderLayout.SOUTH)).getText());
        });
    }

    @Test
    void openingFailureAllowsRetry() throws Exception {
        CountDownLatch failure = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            var panel = new MicrophoneInputPanel(512, d -> fail(), () -> List.of(MIC));
            var layout = (BorderLayout) panel.getLayout();
            var status = (JLabel) layout.getLayoutComponent(BorderLayout.SOUTH);
            status.addPropertyChangeListener("text", e -> {
                if (status.getText().contains("unavailable")) {
                    assertTrue(layout.getLayoutComponent(BorderLayout.CENTER).isEnabled());
                    failure.countDown();
                }
            });
            panel.open(() -> { throw new SecurityException("denied"); }, "Listening");
        });
        assertTrue(failure.await(5, TimeUnit.SECONDS));
    }

    @Test
    void stopDuringOpenClosesLateInput() throws Exception {
        CountDownLatch closed = new CountDownLatch(1);
        var source = new UniversalAudioInputStream(new ByteArrayInputStream(new byte[8]),
                new TarsosDSPAudioFormat(44100, 16, 1, true, false)) {
            @Override public void close() { closed.countDown(); }
        };
        SwingUtilities.invokeAndWait(() -> {
            var panel = new MicrophoneInputPanel(512, d -> fail("Unexpected start"), () -> List.of(MIC));
            panel.open(() -> new AudioDispatcher(source, 512, 0), "Listening");
            panel.stop();
        });
        assertTrue(closed.await(5, TimeUnit.SECONDS));
    }
}
