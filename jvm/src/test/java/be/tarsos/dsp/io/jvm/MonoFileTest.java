package be.tarsos.dsp.io.jvm;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MonoFileTest {
    @Test void stereoFileKeepsEveryFrame(@TempDir Path temp) throws Exception {
        File file = temp.resolve("stereo.wav").toFile();
        AudioFormat stereo = new AudioFormat(8000, 16, 2, true, false);
        byte[] pcm = {0,1,0,3, 0,2,0,4, 0,3,0,5, 0,4,0,6, 0,5,0,7};
        try (AudioInputStream input = new AudioInputStream(new ByteArrayInputStream(pcm), stereo, 5)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, file);
        }
        check(AudioDispatcherFactory.fromFileMono(file, 3, 1), 2);
        check(AudioDispatcherFactory.fromFileMono(file, 3, 1, 0), 1);
        check(AudioDispatcherFactory.fromFileMono(file, 3, 1, 1), 3);
        assertThrows(IllegalArgumentException.class, () -> AudioDispatcherFactory.fromFileMono(file, 3, 1, 2));
    }

    private void check(AudioDispatcher dispatcher, int first) {
        List<Float> samples = new ArrayList<>();
        dispatcher.addAudioProcessor(new AudioProcessor() {
            @Override public boolean process(AudioEvent event) {
                assertEquals(5, event.getFrameLength());
                for (int i = event.getOverlap(); i < event.getBufferSize(); i++)
                    samples.add(event.getFloatBuffer()[i]);
                return true;
            }
            @Override public void processingFinished() {}
        });
        dispatcher.run();
        assertEquals(5, samples.size());
        for (int i = 0; i < samples.size(); i++)
            assertEquals((first+i)*256.0/32767, samples.get(i), 1.1/32767);
    }
}
