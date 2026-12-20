package be.tarsos.dsp.test;

import be.tarsos.dsp.*;
import be.tarsos.dsp.io.*;
import java.io.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FailureTest {
    private static class Listener implements FailureAwareAudioProcessor {
        int completed, failed;
        Throwable cause;
        public boolean process(AudioEvent event) { return true; }
        public void processingFinished() { completed++; }
        public void processingFailed(Throwable error) { failed++; cause = error; }
    }

    @Test void stopDuringFailingCallbackAbortsOnce() {
        AudioGenerator generator = new AudioGenerator(16, 0);
        Listener listener = new Listener();
        Listener throwing = new Listener() {
            public boolean process(AudioEvent event) {
                generator.stop();
                throw new IllegalStateException();
            }
            public void processingFailed(Throwable error) {
                super.processingFailed(error);
                throw new IllegalArgumentException();
            }
        };
        generator.addAudioProcessor(throwing);
        generator.addAudioProcessor(listener);
        Throwable cause = assertThrows(IllegalStateException.class, generator::run);
        generator.stop();
        assertSame(cause, listener.cause);
        assertEquals(1, cause.getSuppressed().length);
        assertEquals(1, listener.failed);
        assertEquals(1, throwing.failed);
        assertEquals(0, listener.completed);
    }

    @Test void readFailureDoesNotCommit() {
        AudioDispatcher d = new AudioDispatcher(new UniversalAudioInputStream(
                new ByteArrayInputStream(new byte[1]), new TarsosDSPAudioFormat(8000,16,1,true,false)),4,0);
        Listener removed = new Listener(), active = new Listener();
        d.addAudioProcessor(removed);
        d.removeAudioProcessor(removed);
        d.addAudioProcessor(active);
        assertSame(assertThrows(UncheckedIOException.class, d::run), active.cause);
        assertEquals(1, removed.completed);
        assertEquals(0, removed.failed);
        assertEquals(0, active.completed);
        assertEquals(1, active.failed);
    }
}
