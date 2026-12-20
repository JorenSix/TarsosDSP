package be.tarsos.dsp.io;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class DecoderTest {
    @Test void literalArgumentsAndLookup() {
        Path java = Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java");
        PipeDecoder d = PipeDecoder.forExecutable(java);
        String url = "https://example.test/å b?q=a&name=%channels%";
        var args = d.command(url, 8000, 0.25, 1);
        assertEquals(url, args.get(args.indexOf("-i")+1));
        assertEquals(java.toString(), args.get(0));
        assertTrue(args.contains("-t"));
        assertFalse(d.command("a b", 8000, 0, -1).contains("-t"));
        assertThrows(IllegalArgumentException.class, () -> d.command(url, 0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> PipeDecoder.forExecutable(java.resolve("missing")));
        assertFalse(PipeDecoder.getTargetAudioFormat(8000).isBigEndian());
    }

    private static PipeDecoder stub(int sample) {
        return new PipeDecoder() {
            @Override public InputStream getDecodedStream(String resource, int rate, double offset, double seconds) {
                return new ByteArrayInputStream(new byte[]{(byte) sample, 0});
            }
        };
    }

    @Test void perStreamSelection() throws Exception {
        PipedAudioStream.setDecoder(stub(1));
        try {
            var a = new PipedAudioStream("audio");
            var b = new PipedAudioStream("audio", stub(2));
            PipedAudioStream.setDecoder(stub(3));
            byte[] data = new byte[2];
            for (var stream : new PipedAudioStream[]{a,b}) {
                var in = stream.getMonoStream(44100, 0);
                assertEquals(2, in.read(data, 0, 2));
                assertEquals(stream == a ? 1 : 2, data[0]);
                in.close();
            }
        } finally { PipedAudioStream.setDecoder(null); }
    }

    private static class FakeProcess extends Process {
        final PipedInputStream stdout = new PipedInputStream();
        final PipedOutputStream writer = new PipedOutputStream(stdout);
        final CountDownLatch done = new CountDownLatch(1);
        final InputStream err = new ByteArrayInputStream(("x".repeat(90000)+"secret").getBytes());
        FakeProcess() throws IOException {}
        public InputStream getInputStream() { return stdout; }
        public InputStream getErrorStream() { return err; }
        public OutputStream getOutputStream() { return OutputStream.nullOutputStream(); }
        public int waitFor() throws InterruptedException { done.await(); return 1; }
        public int exitValue() {
            if (done.getCount() != 0) throw new IllegalThreadStateException();
            return 1;
        }
        public void destroy() {
            done.countDown();
            try { writer.close(); } catch (IOException e) { throw new UncheckedIOException(e); }
        }
    }

    @Test void boundedDiagnosticsAndNonzeroExit() throws Exception {
        FakeProcess child = new FakeProcess();
        child.destroy();
        try (DecoderStream in = new DecoderStream(child, 128, "secret")) {
            IOException e = assertThrows(IOException.class, in::read);
            assertTrue(e.getMessage().contains("[input]"));
            assertTrue(e.getMessage().length() < 16500);
        }
    }

    @Test void closePreservesInterruptAndReapsChild() throws Exception {
        FakeProcess child = new FakeProcess();
        DecoderStream in = new DecoderStream(child, 128, "input");
        Thread.currentThread().interrupt();
        try {
            in.close();
            assertTrue(Thread.currentThread().isInterrupted());
            assertFalse(child.isAlive());
        } finally {
            Thread.interrupted();
        }
    }

    @Test @Timeout(6) void cancelRead() throws Exception {
        FakeProcess child = new FakeProcess();
        DecoderStream in = new DecoderStream(child, 128, "secret");
        FutureTask<Integer> task = new FutureTask<>(() -> {
            try { return in.read(); } catch (IOException closed) { return -1; }
        });
        new Thread(task).start();
        in.close();
        in.close();
        assertEquals(-1, task.get(3, TimeUnit.SECONDS));
        assertFalse(child.isAlive());
    }

    @Test @Tag("ffmpeg") void realDecodeAndDuration(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        assertTrue(DecoderStream.probe("ffmpeg", "-version").contains("ffmpeg version"));
        Path wav = dir.resolve("tone à 440.wav");
        Process generate = new ProcessBuilder("ffmpeg", "-v", "error", "-f", "lavfi", "-i",
                "sine=frequency=440:sample_rate=8000:duration=1", wav.toString()).start();
        assertEquals(0, generate.waitFor());
        PipeDecoder decoder = new PipeDecoder();
        assertEquals(1, decoder.getDuration(wav.toString()), .01);
        try (InputStream in = decoder.getDecodedStream(wav.toString(),8000,.25,.5)) {
            assertEquals(8000, in.readAllBytes().length);
        }
        try (InputStream in = decoder.getDecodedStream(wav+"-missing",8000,0,-1)) {
            assertThrows(IOException.class, in::readAllBytes);
        }
    }
}
