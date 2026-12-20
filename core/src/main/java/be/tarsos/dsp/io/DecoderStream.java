package be.tarsos.dsp.io;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Owns the child and drains diagnostics concurrently with caller-driven PCM reads. */
final class DecoderStream extends FilterInputStream {
    private final Process child;
    private final String resource;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Thread drainer;
    private final byte[] tail = new byte[16384];
    private int cursor;
    private boolean wrapped;

    DecoderStream(Process child, int size, String resource) throws IOException {
        this(child, size, resource, false);
    }

    private DecoderStream(Process child, int size, String resource, boolean mergedOutput) throws IOException {
        super(new BufferedInputStream(child.getInputStream(), size));
        this.child = child;
        this.resource = resource;
        drainer = new Thread(() -> drain(mergedOutput ? in : child.getErrorStream()), "TarsosDSP decoder diagnostics");
        drainer.setDaemon(true);
        try {
            child.getOutputStream().close();
            drainer.start();
        } catch (IOException | RuntimeException e) {
            try { close(); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
    }

    private void drain(InputStream err) {
        try (err) {
            int n;
            while ((n = err.read(tail, cursor, tail.length - cursor)) >= 0) {
                cursor += n;
                if (cursor == tail.length) {
                    wrapped = true;
                    cursor = 0;
                }
            }
        } catch (IOException ignored) {
            // Cancellation closes the child's pipes.
        }
    }

    private String diagnostics() throws InterruptedException, IOException {
        drainer.join(2000);
        if (drainer.isAlive()) throw new IOException("Decoder diagnostics did not finish");
        String prefix = wrapped ? new String(tail, cursor, tail.length - cursor, StandardCharsets.UTF_8) : "";
        return prefix + new String(tail, 0, cursor, StandardCharsets.UTF_8);
    }

    static String probe(String... args) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(args);
        boolean version = "-version".equals(args[1]);
        if (version) builder.redirectErrorStream(true);
        else builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        Process process = builder.start();
        try (DecoderStream owner = new DecoderStream(process, 1024, "", version)) {
            if (!process.waitFor(10, TimeUnit.SECONDS)) throw new IOException("FFmpeg probe timed out");
            return owner.diagnostics();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted probing FFmpeg", ex);
        }
    }

    @Override public int read() throws IOException { return checked(super.read()); }
    @Override public int read(byte[] b, int off, int len) throws IOException {
        return checked(super.read(b, off, len));
    }

    private int checked(int count) throws IOException {
        if (count >= 0 || closed.get()) return count;
        try {
            if (!child.waitFor(2, TimeUnit.SECONDS)) throw new IOException("Decoder did not exit after EOF");
            if (child.exitValue() != 0 && !closed.get()) {
                String message = diagnostics().replace(resource, "[input]")
                        .replaceAll("(?i)https?://\\S+", "[URL]");
                throw new IOException("Decoder exited with status " + child.exitValue() + ": " + message);
            }
            return -1;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted waiting for decoder", ex);
        }
    }

    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        // Signal first. Closing a pipe while another thread blocks reading it can deadlock.
        boolean interrupted = Thread.interrupted();
        try (InputStream stdout = in; InputStream stderr = child.getErrorStream()) {
            if (child.isAlive()) {
                child.destroy();
                if (!child.waitFor(2, TimeUnit.SECONDS)) {
                    child.destroyForcibly();
                    if (!child.waitFor(2, TimeUnit.SECONDS)) throw new IOException("Cannot stop decoder");
                }
            }
            drainer.join(2000);
        } catch (InterruptedException ex) {
            interrupted = true;
            child.destroyForcibly();
            throw new IOException("Interrupted closing decoder", ex);
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
}
