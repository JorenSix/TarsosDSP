package be.tarsos.dsp.test;

import be.tarsos.dsp.*;
import be.tarsos.dsp.io.*;
import be.tarsos.dsp.synthesis.SineGenerator;
import java.io.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PipelineTest {
    private static final TarsosDSPAudioFormat FORMAT = new TarsosDSPAudioFormat(8000, 16, 1, true, false);

    private static byte[] ramp(int frames) {
        byte[] bytes = new byte[frames * 2];
        for (int i = 0; i < frames; i++) bytes[2*i+1] = (byte) (i+1);
        return bytes;
    }

    private static class Source extends UniversalAudioInputStream {
        int closes;
        final int length;
        Source(int frames) {
            super(new ByteArrayInputStream(ramp(frames)), FORMAT);
            length = frames;
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            return super.read(b, off, Math.min(2, len));
        }
        @Override public long skip(long n) throws IOException { return super.skip(Math.min(2, n)); }
        @Override public long getFrameLength() { return length; }
        @Override public void close() { closes++; }
    }

    private static class Processor implements AudioProcessor {
        int finishes;
        int blocks;
        @Override public boolean process(AudioEvent event) { blocks++; return true; }
        @Override public void processingFinished() { finishes++; }
    }

    @Test void allPaddingCombinationsPreserveSamplesAndTiming() {
        for (int length = 0; length <= 11; length++)
            for (int overlap = 0; overlap < 4; overlap++)
                for (boolean first : new boolean[]{true, false})
                    for (boolean last : new boolean[]{true, false})
                        checkBlocks(length, overlap, first, last);
    }

    private void checkBlocks(int length, int overlap, boolean first, boolean last) {
        Source source = new Source(length);
        AudioDispatcher d = new AudioDispatcher(source, 4, overlap);
        d.setZeroPadFirstBuffer(first);
        d.setZeroPadLastBuffer(last);
        DetermineDurationProcessor duration = new DetermineDurationProcessor();
        Processor verifier = new Processor() {
            int cursor;
            @Override public boolean process(AudioEvent e) {
                int prefix = cursor == 0 && !first ? 0 : overlap;
                int count = Math.min(4-prefix, length-cursor);
                assertTrue(count > 0);
                assertEquals(prefix, e.getOverlap());
                assertEquals(length, e.getFrameLength());
                assertEquals(cursor, e.getSamplesProcessed());
                assertEquals(cursor / (double) length, e.getProgress());
                assertEquals(cursor / 8000.0, e.getTimeStamp(), 1e-8);
                assertEquals((cursor+count) / 8000.0, e.getEndTimeStamp(), 1e-8);
                assertEquals(last ? 4 : prefix + count, e.getBufferSize());
                for (int i = 0; i < e.getBufferSize(); i++) {
                    int index = cursor - prefix + i;
                    double expected = index < 0 || index >= length ? 0 : (index+1)*256.0/32767;
                    assertEquals(expected, e.getFloatBuffer()[i], 1e-6);
                }
                cursor += count;
                return true;
            }
        };
        d.addAudioProcessor(verifier);
        d.addAudioProcessor(duration);
        d.run();
        d.stop();
        assertEquals(1, source.closes);
        assertEquals(1, verifier.finishes);
        assertEquals(length, duration.getDurationInSamples());
        assertEquals(length / 8000.0, duration.getDurationInSeconds(), 1e-8);
    }

    @Test void partialSkipAndProcessorGate() {
        AudioDispatcher d = new AudioDispatcher(new Source(10), 4, 0);
        d.skip(2.0 / 8000);
        d.addAudioProcessor(new Processor() {
            @Override public boolean process(AudioEvent e) {
                assertEquals(2 + 4 * blocks++, e.getSamplesProcessed());
                return blocks > 1;
            }
        });
        Processor sink = new Processor();
        d.addAudioProcessor(sink);
        d.run();
        assertEquals(1, sink.blocks);
    }

    @Test void cleanupPreservesOriginalFailure() {
        Source source = new Source(4);
        AudioDispatcher d = new AudioDispatcher(source, 4, 0);
        Processor sink = new Processor();
        RuntimeException failure = new IllegalStateException();
        d.addAudioProcessor(new Processor() {
            @Override public boolean process(AudioEvent e) { throw failure; }
            @Override public void processingFinished() { throw new IllegalArgumentException(); }
        });
        d.addAudioProcessor(sink);
        assertSame(failure, assertThrows(IllegalStateException.class, d::run));
        assertEquals(1, failure.getSuppressed().length);
        assertEquals(1, sink.finishes);
        assertEquals(1, source.closes);
        assertTrue(d.isStopped());
    }

    @Test void concurrentRemovalAndStopWaitForCallback() throws Exception {
        AudioDispatcher d = new AudioDispatcher(new Source(8), 4, 0);
        CountDownLatch start = new CountDownLatch(1), end = new CountDownLatch(1);
        Processor p = new Processor() {
            @Override public boolean process(AudioEvent e) {
                start.countDown();
                try { assertTrue(end.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException ex) { throw new AssertionError(ex); }
                return true;
            }
        };
        Processor sink = new Processor();
        d.addAudioProcessor(p);
        d.addAudioProcessor(sink);
        CompletableFuture<Void> run = CompletableFuture.runAsync(d);
        try {
            assertTrue(start.await(5, TimeUnit.SECONDS));
            d.removeAudioProcessor(p);
            d.removeAudioProcessor(p);
            d.stop();
            assertEquals(0, p.finishes);
        } finally { end.countDown(); }
        run.get(5, TimeUnit.SECONDS);
        assertEquals(1, p.finishes);
        assertEquals(1, sink.finishes);
        assertEquals(0, sink.blocks);
    }

    @Test void generatorPreservesOverlapAndClearsOnlyFreshSamples() {
        AudioGenerator generator = new AudioGenerator(5, 3, 8000);
        // The three-sample overlap spans more than one two-sample hop.
        float[][] expected = {
            {0, 0, 0, 0, 0},
            {0, 1, 2, 0, 0},
            {2, 3, 4, 0, 0},
            {4, 5, 6, 0, 0}
        };
        Processor probe = new Processor() {
            @Override public boolean process(AudioEvent event) {
                assertEquals(3, event.getOverlap());
                float[] samples = event.getFloatBuffer();
                assertArrayEquals(expected[blocks], samples, "Block " + blocks);
                samples[3] = 2 * blocks + 1;
                samples[4] = 2 * blocks + 2;
                if (++blocks == expected.length) generator.stop();
                return true;
            }
        };
        generator.addAudioProcessor(probe);
        generator.run();
        assertEquals(expected.length, probe.blocks);
    }

    @Test void generatorClearsNewSamplesAndPreservesPhaseAcrossResize() {
        AudioGenerator g = new AudioGenerator(4, 0, 8000);
        g.addAudioProcessor(new SineGenerator(1, 2000));
        g.addAudioProcessor(new Processor() {
            @Override public boolean process(AudioEvent e) {
                assertEquals(-1, e.getProgress());
                assertEquals(blocks < 2 ? 4 : 5, e.getBufferSize());
                for (int i = e.getOverlap(); i < e.getBufferSize(); i++) {
                    double t = e.getSamplesProcessed() + i - e.getOverlap();
                    assertEquals(Math.sin(Math.PI * t / 2), e.getFloatBuffer()[i], 1e-6);
                }
                if (++blocks == 2) g.setStepSizeAndOverlap(5, 2);
                if (blocks == 6) g.stop();
                return true;
            }
        });
        g.run();
    }

    @Test void rejectsInvalidInputAndZeroProgress() {
        assertThrows(IllegalArgumentException.class, () -> new AudioGenerator(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new AudioDispatcher(new Source(1), 4, 4));
        Source stalled = new Source(1) {
            @Override public int read(byte[] b, int off, int len) { return 0; }
        };
        assertThrows(UncheckedIOException.class, new AudioDispatcher(stalled, 4, 0)::run);
        assertEquals(1, stalled.closes);
    }

    @Test void wavWriterEmitsEachFrameOnce(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)
            throws IOException {
        File file = temp.resolve("overlap.wav").toFile();
        AudioDispatcher d = new AudioDispatcher(new Source(5), 4, 2);
        d.setZeroPadLastBuffer(false);
        d.addAudioProcessor(new be.tarsos.dsp.writer.WriterProcessor(FORMAT, new RandomAccessFile(file, "rw")));
        d.run();
        byte[] wav = java.nio.file.Files.readAllBytes(file.toPath());
        assertEquals(44 + 10, wav.length);
        assertEquals(10, wav[40]);
        java.nio.ByteBuffer pcm = java.nio.ByteBuffer.wrap(wav).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < 5; i++) assertEquals(256 * (i+1), pcm.getShort(44 + 2*i), 1.0);
    }
}
