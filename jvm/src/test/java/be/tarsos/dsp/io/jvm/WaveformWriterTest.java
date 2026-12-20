package be.tarsos.dsp.io.jvm;

import be.tarsos.dsp.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.sampled.AudioSystem;
import java.io.UncheckedIOException;
import java.nio.file.*;

import static org.junit.jupiter.api.Assertions.*;

class WaveformWriterTest {
    @TempDir Path directory;

    private AudioDispatcher record(Path file, int frames) throws Exception {
        AudioDispatcher d = AudioDispatcherFactory.fromFloatArray(new float[frames], 8000, 4, 2);
        d.setZeroPadLastBuffer(false);
        d.addAudioProcessor(new WaveformWriter(d.getFormat(), file.toString()));
        return d;
    }

    private void checkLength(Path file, int frames) throws Exception {
        try (var input = AudioSystem.getAudioInputStream(file.toFile())) {
            assertEquals(frames, input.getFrameLength());
            assertEquals(frames * 2, input.readAllBytes().length);
        }
    }

    @Test void savesEmptyAndOverlappingRecordings() throws Exception {
        Path file = directory.resolve("take.wav");
        record(file, 0).run();
        checkLength(file, 0);
        record(file, 5).run();
        checkLength(file, 5);
    }

    @Test void savesDeliberateStopButDiscardsFailedTake() throws Exception {
        Path file = directory.resolve("take.wav");
        for (boolean fail : new boolean[]{false, true}) {
            AudioDispatcher d = record(file, 8);
            d.addAudioProcessor(new AudioProcessor() {
                public boolean process(AudioEvent event) {
                    d.stop();
                    if (fail) throw new IllegalStateException();
                    return true;
                }
                public void processingFinished() {}
            });
            if (fail) {
                byte[] original = {1, 2, 3};
                Files.write(file, original);
                assertThrows(IllegalStateException.class, d::run);
                assertArrayEquals(original, Files.readAllBytes(file));
            } else {
                d.run();
                checkLength(file, 4);
            }
        }
    }

    @Test void cleansUpFailedPublication() throws Exception {
        Path target = Files.createDirectory(directory.resolve("occupied"));
        assertThrows(UncheckedIOException.class, record(target, 5)::run);
        assertTrue(Files.isDirectory(target));
        try (var entries = Files.list(directory)) { assertEquals(1, entries.count()); }
    }
}
