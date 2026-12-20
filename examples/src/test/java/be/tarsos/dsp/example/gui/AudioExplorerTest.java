package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.ui.Axis;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.*;
import javax.swing.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AudioExplorerTest {
    @Test void defaultExampleLoadsWithoutOutputAndDisposesItsFile() throws Exception {
        var ready = new CountDownLatch(1);
        var ref = new AtomicReference<AudioExplorer.Controls>();
        SwingUtilities.invokeAndWait(() -> {
            var controls = new AudioExplorer.Controls();
            ref.set(controls);
            controls.addContainerListener(new java.awt.event.ContainerAdapter() {
                @Override public void componentAdded(java.awt.event.ContainerEvent event) {
                    if (event.getChild() instanceof ExplorerPlots) ready.countDown();
                }
            });
            controls.load(null, 0);
        });
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            var controls = ref.get();
            File file = controls.audio.wav();
            try {
                assertTrue(file.isFile());
                assertEquals(8000, controls.audio.millis());
                assertFalse(controls.audio.hasNext());
                var plots = controls.plots;
                plots.view(7500, 1000);
                assertEquals(7000, plots.waveform.getCoordinateSystem().getMin(Axis.X));
                assertEquals(7000, plots.spectrum.getCoordinateSystem().getMin(Axis.X));
                plots.reset();
                assertEquals(8000, plots.spectrum.getCoordinateSystem().getDelta(Axis.X));
            } finally {
                controls.dispose();
            }
            assertFalse(file.exists());
        });
    }

    @Test void stereoPagesPreserveSourceRateAndBoundary(@TempDir Path temp) throws Exception {
        File source = temp.resolve("two channels.wav").toFile();
        int page = ExplorerAudio.SECONDS * 8000;
        var samples = ByteBuffer.allocate((page + 1) * 4).order(ByteOrder.LITTLE_ENDIAN);
        samples.position(page * 4);
        samples.putShort((short) 4000).putShort((short) 8000);
        try (var input = new AudioInputStream(new ByteArrayInputStream(samples.array()),
                new AudioFormat(8000, 16, 2, true, false), page + 1)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, source);
        }
        try (var first = ExplorerAudio.load(source, 0);
             var last = ExplorerAudio.load(source, ExplorerAudio.SECONDS);
             var mono = AudioSystem.getAudioInputStream(last.wav())) {
            assertEquals(8000, first.rate());
            assertEquals(page, first.frames());
            assertTrue(first.hasNext());
            assertFalse(last.hasNext());
            assertEquals(1, last.frames());
            assertEquals(1, mono.getFormat().getChannels());
            assertEquals(6000, ByteBuffer.wrap(mono.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN).getShort(), 2);
        }
        assertTrue(source.exists());
    }

    @Test @Tag("ffmpeg")
    void opensCompressedFileAndRestoresExample(@TempDir Path temp) throws Exception {
        File file = temp.resolve("short phrase.flac").toFile();
        try (var example = ExplorerAudio.load(null, 0)) {
            var encoder = new ProcessBuilder("ffmpeg", "-nostdin", "-v", "error", "-i",
                    example.wav().getAbsolutePath(), file.getAbsolutePath()).inheritIO().start();
            assertEquals(0, encoder.waitFor());
        }
        var ready = new CountDownLatch(2);
        var ref = new AtomicReference<AudioExplorer.Controls>();
        var replaced = new AtomicReference<File>();
        SwingUtilities.invokeAndWait(() -> {
            var controls = new AudioExplorer.Controls();
            ref.set(controls);
            controls.addContainerListener(new java.awt.event.ContainerAdapter() {
                @Override public void componentAdded(java.awt.event.ContainerEvent event) {
                    if (!(event.getChild() instanceof ExplorerPlots)) return;
                    if (controls.audio.source() != null) {
                        replaced.set(controls.audio.wav());
                        SwingUtilities.invokeLater(() -> controls.load(null, 0));
                    }
                    ready.countDown();
                }
            });
            controls.load(file, 0);
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            var controls = ref.get();
            try {
                assertNull(controls.audio.source());
                assertFalse(replaced.get().exists());
                assertTrue(file.exists());
            } finally {
                controls.dispose();
            }
        });
    }

    @Test void missingFileReportsReadFailure(@TempDir Path temp) {
        assertThrows(IOException.class, () -> ExplorerAudio.load(temp.resolve("missing.wav").toFile(), 0));
    }
}
