/*
 *      _______                       _____   _____ _____
 *     |__   __|                     |  __ \ / ____|  __ \
 *        | | __ _ _ __ ___  ___  ___| |  | | (___ | |__) |
 *        | |/ _` | '__/ __|/ _ \/ __| |  | |\___ \|  ___/
 *        | | (_| | |  \__ \ (_) \__ \ |__| |____) | |
 *        |_|\__,_|_|  |___/\___/|___/_____/|_____/|_|
 *
 * -------------------------------------------------------------
 *
 * TarsosDSP is developed by Joren Six at IPEM, University Ghent
 *
 * -------------------------------------------------------------
 *
 *  Info: http://0110.be/tag/TarsosDSP
 *  Github: https://github.com/JorenSix/TarsosDSP
 *  Releases: http://0110.be/releases/TarsosDSP/
 *
 *  TarsosDSP includes modified source code by various authors,
 *  for credits and info, see README.
 *
 */


package be.tarsos.dsp.test;

import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;
import be.tarsos.dsp.io.jvm.JVMAudioInputStream;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.util.Objects;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

final class RecordingFixtures {
    private static File resource(String name) {
        try {
            return new File(Objects.requireNonNull(RecordingFixtures.class.getResource("/" + name), name).toURI());
        } catch (URISyntaxException e) {
            throw new AssertionError(name, e);
        }
    }

    static String readFileFromJar(String name) throws IOException {
        return Files.readString(resource(name).toPath());
    }

    static File sineOf4000Samples() { return resource("4000_samples_of_440Hz_at_44.1kHz.wav"); }
    static File ccirFile() { return resource("CCIR_04221.ogg"); }
    static File onsetsAudioFile() { return resource("NR45.wav"); }
    static File fluteFile() { return resource("flute.novib.ff.A4.wav"); }

    static float[] audioBufferFlute() { return samples(fluteFile()); }
    static float[] audioBufferHighFlute() { return samples(resource("flute.novib.ff.B6.wav")); }
    static float[] audioBufferPiano() { return samples(resource("piano.ff.A4.wav")); }
    static float[] audioBufferLowPiano() { return samples(resource("piano.ff.C3.wav")); }

    private static float[] samples(File file) {
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(file)) {
            float[] data = new float[4096];
            int length = data.length * stream.getFormat().getFrameSize();
            byte[] pcm = stream.readNBytes(length);
            if (pcm.length != length) throw new AssertionError("Short fixture " + file);
            TarsosDSPAudioFloatConverter.getConverter(JVMAudioInputStream.toTarsosDSPFormat(stream.getFormat()))
                    .toFloatArray(pcm, data);
            return data;
        } catch (IOException | UnsupportedAudioFileException e) {
            throw new AssertionError(file.toString(), e);
        }
    }
}
