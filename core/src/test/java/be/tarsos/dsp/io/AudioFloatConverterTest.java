package be.tarsos.dsp.io;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class AudioFloatConverterTest {
    @Test void signed16BitPcmRoundTripsInBothByteOrders() {
        for (ByteOrder order : new ByteOrder[]{ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN}) {
            TarsosDSPAudioFormat format = new TarsosDSPAudioFormat(48000, 16, 1, true, order == ByteOrder.BIG_ENDIAN);
            TarsosDSPAudioFloatConverter converter = TarsosDSPAudioFloatConverter.getConverter(format);
            float[] samples = new float[1 << 16];
            ByteBuffer input = ByteBuffer.allocate(samples.length * Short.BYTES).order(order);
            for (int value = Short.MIN_VALUE; value <= Short.MAX_VALUE; value++) {
                input.putShort((short) value);
            }

            converter.toFloatArray(input.array(), samples);
            byte[] output = new byte[input.capacity()];
            converter.toByteArray(samples, output);
            assertArrayEquals(input.array(), output, order.toString());
        }
    }
}
