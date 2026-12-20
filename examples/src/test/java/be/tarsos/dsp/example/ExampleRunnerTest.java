package be.tarsos.dsp.example;

import be.tarsos.dsp.example.gui.DemoStyle;
import fixtures.Starters.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.reflections.Reflections;

import javax.sound.sampled.*;
import javax.swing.*;
import java.io.*;
import java.nio.file.Path;
import java.util.List;

import static be.tarsos.dsp.example.TarsosDSPExampleRunner.*;
import static org.junit.jupiter.api.Assertions.*;

class ExampleRunnerTest {
    private final ByteArrayOutputStream messages = new ByteArrayOutputStream();
    private final PrintStream log = new PrintStream(messages);

    @Test
    void discoverySortsAndSkipsFailedConstructors() {
        var entries = discover(List.of(PitchShift.class, Broken.class, Pitch.class), false, log);
        assertEquals(List.of("pitch", "pitch_shift"), entries.stream().map(TarsosDSPExampleStarter::name).toList());
        assertTrue(messages.toString().contains("missing device"));
        assertThrows(IllegalStateException.class, () -> discover(List.of(Duplicate.class, Pitch.class), false, log));
    }

    @Test
    void handlesMissingAndAmbiguousNamesAndPrefersExactMatch() {
        Pitch first = new Pitch();
        PitchShift second = new PitchShift();
        List<TarsosDSPExampleStarter> entries = List.of(first, second);
        runCommand(List.of(), log, log, "list");
        assertTrue(messages.toString().contains("No command-line examples"));
        runCommand(entries, log, log, "missing");
        assertTrue(messages.toString().contains("Unknown example"));
        runCommand(entries, log, log, "pit");
        assertTrue(messages.toString().contains("Ambiguous example"));
        assertNull(first.arguments);
        assertNull(second.arguments);
        runCommand(entries, log, log, "pitch", "file");
        runCommand(entries, log, log, "pitch_s", "other");
        assertArrayEquals(new String[]{"file"}, first.arguments);
        assertArrayEquals(new String[]{"other"}, second.arguments);
    }

    @Test
    void catalogCanBeBuiltWithoutAWindowOrAudioDevice() throws Exception {
        var types = new Reflections("be.tarsos.dsp").getSubTypesOf(TarsosDSPExampleStarter.class);
        var entries = discover(types, true, log);
        assertTrue(entries.stream().anyMatch(e -> e.name().equals("Pitch detector")));
        assertTrue(entries.stream().anyMatch(e -> e.name().equals("Audio Explorer")));
        SwingUtilities.invokeAndWait(() -> {
            DemoStyle.install();
            assertTrue(chooser(entries).getPreferredSize().height > chooser(List.of()).getPreferredSize().height);
        });
    }

    @Test
    @ResourceLock(Resources.SYSTEM_OUT)
    void listsExamplesDeterministically() {
        String first = launch("list");
        assertEquals(first, launch("list"));
        assertTrue(first.contains("examples-all.jar"));
        assertTrue(first.contains("feature_extractor"));
        assertFalse(first.contains("Pitch detector"));
    }

    @Test
    @Tag("ffmpeg")
    @ResourceLock(Resources.SYSTEM_OUT)
    void pitchCommandReadsGeneratedPcm(@TempDir Path temp) throws IOException {
        File file = temp.resolve("test tone.wav").toFile();
        int rate = 16000;
        int samples = 4 * 1024;
        byte[] pcm = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            short sample = (short) (16000 * Math.sin(2 * Math.PI * 440 * i / rate));
            pcm[i*2] = (byte) sample;
            pcm[i*2+1] = (byte) (sample >> 8);
        }
        try (AudioInputStream input = new AudioInputStream(new ByteArrayInputStream(pcm),
                new AudioFormat(rate, 16, 1, true, false), samples)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, file);
        }
        var rows = launch("feature_extractor", "pitch", file.toString()).lines().toList();
        assertEquals(4, rows.size());
        for (int i = 0; i < rows.size(); i++) {
            String[] fields = rows.get(i).split(",");
            assertEquals(3, fields.length);
            assertEquals(i * 1024.0 / rate, Double.parseDouble(fields[0]), 1e-6);
            assertEquals(440, Double.parseDouble(fields[1]), 2);
            assertTrue(Double.parseDouble(fields[2]) > 0.9);
        }
    }

    private String launch(String... args) {
        PrintStream previous = System.out;
        messages.reset();
        try {
            System.setOut(log);
            TarsosDSPExampleRunner.main(args);
            return messages.toString();
        } finally {
            System.setOut(previous);
        }
    }
}
