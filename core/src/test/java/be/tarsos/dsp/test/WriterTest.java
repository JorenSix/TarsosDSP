package be.tarsos.dsp.test;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.writer.WriterProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.*;
import java.nio.file.*;

import static org.junit.jupiter.api.Assertions.*;

class WriterTest {
    @TempDir Path directory;

    @Test void padsOddPayloadAndTruncatesPreviousRecording() throws Exception {
        for (int bits : new int[]{8, 16, 24, 32}) {
            Path file = Files.write(directory.resolve("take.wav"), new byte[100]);
            var format = new TarsosDSPAudioFormat(8000, bits, 1, bits != 8, false);
            var output = new RandomAccessFile(file.toFile(), "rw");
            var writer = new WriterProcessor(format, output);
            var event = new AudioEvent(format);
            event.setFloatBuffer(new float[]{0, .5f, -.5f, 0});
            event.setOverlap(1);
            writer.process(event);
            writer.processingFinished();
            assertThrows(IOException.class, output::length);
            ByteBuffer wav = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
            int size = 3 * bits / 8;
            assertEquals(size, wav.getInt(40));
            assertEquals(44 + size + size % 2, wav.capacity());
            assertEquals(wav.capacity() - 8, wav.getInt(4));
        }
    }

    @Test void rejectsUnsupportedFormatBeforeTruncationAndClosesOutput() throws Exception {
        Path file = Files.write(directory.resolve("take.wav"), new byte[]{42});
        var output = new RandomAccessFile(file.toFile(), "rw");
        var format = new TarsosDSPAudioFormat(8000, 16, 1, true, true);
        assertThrows(IllegalArgumentException.class, () -> new WriterProcessor(format, output));
        assertThrows(IOException.class, output::length);
        assertArrayEquals(new byte[]{42}, Files.readAllBytes(file));
    }
}
