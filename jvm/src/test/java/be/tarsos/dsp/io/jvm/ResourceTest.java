package be.tarsos.dsp.io.jvm;

import be.tarsos.dsp.AudioEvent;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.*;
import java.io.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResourceTest {
    private final AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
    private final List<String> calls = new ArrayList<>();

    private <T> T line(Class<T> type, String failure) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> {
                    String name = method.getName();
                    calls.add(name);
                    if (name.equals(failure)) throw new IllegalStateException(name);
                    if (name.equals("open")) assertEquals(8, args[1]);
                    if (name.equals("write")) {
                        assertEquals(2 * (int) calls.stream().filter("write"::equals).count(), args[1]);
                        return 2;
                    }
                    return null;
                }));
    }

    @Test void closesLinesAfterSetupFailure() {
        assertThrows(IllegalStateException.class, () -> AudioDispatcherFactory.capture(
                line(TargetDataLine.class, "start"), format, 4, 1));
        assertEquals(List.of("open", "start", "close"), calls);
        calls.clear();
        assertThrows(IllegalStateException.class, () -> new AudioPlayer(format, 4,
                line(SourceDataLine.class, "open")));
        assertEquals(List.of("open", "close"), calls);
    }

    @Test void finishesPartialWritesAndClosesEvenWhenDrainFails() throws Exception {
        AudioPlayer player = new AudioPlayer(format, 4, line(SourceDataLine.class, "drain"));
        AudioEvent event = new AudioEvent(JVMAudioInputStream.toTarsosDSPFormat(format));
        event.setFloatBuffer(new float[4]);
        event.setOverlap(1);
        assertTrue(player.process(event));
        assertThrows(IllegalStateException.class, player::processingFinished);
        assertEquals(List.of("open", "start", "write", "write", "write", "drain", "stop", "close"), calls);
    }

    @Test void suppressesCloseFailureOnInvalidDispatcher() {
        IOException close = new IOException();
        AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(new byte[0]), format, 0) {
            @Override public void close() throws IOException { throw close; }
        };
        Exception failure = assertThrows(IllegalArgumentException.class, () ->
                AudioDispatcherFactory.own(new JVMAudioInputStream(stream), 4, 4));
        assertArrayEquals(new Throwable[]{close}, failure.getSuppressed());
    }
}
