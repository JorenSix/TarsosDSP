package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.io.PipeDecoder;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.Files;

/** One bounded page shared by the file-based layers and the playback clip. */
record ExplorerAudio(File source, int offset, File wav, int frames, float rate, boolean hasNext)
        implements AutoCloseable {
    static final int SECONDS = 30;

    static ExplorerAudio load(File source, int offset) throws IOException {
        if (source == null) {
            return page(null, 0, DemoMusic.RATE, DemoMusic.pcm());
        }
        if (!source.isFile() || !source.canRead()) throw new IOException("Cannot read the selected file");
        try (AudioInputStream input = AudioSystem.getAudioInputStream(source)) {
            float rate = input.getFormat().getSampleRate();
            if (!(rate >= 1000 && rate <= 96000)) throw new UnsupportedAudioFileException();
            AudioFormat target = mono(rate);
            if (!AudioSystem.isConversionSupported(target, input.getFormat()))
                throw new UnsupportedAudioFileException();
            try (AudioInputStream converted = AudioSystem.getAudioInputStream(target, input)) {
                converted.skipNBytes(Math.round(offset * (double) rate) * 2);
                return page(source, offset, rate, converted.readNBytes(limit(rate) + 2));
            }
        } catch (UnsupportedAudioFileException unsupported) {
            int rate = DemoMusic.RATE;
            try (InputStream decoded = new PipeDecoder().getDecodedStream(
                    source.getAbsolutePath(), rate, offset, SECONDS + 1)) {
                return page(source, offset, rate, decoded.readNBytes(limit(rate) + 2));
            }
        }
    }

    private static AudioFormat mono(float rate) {
        return new AudioFormat(rate, 16, 1, true, false);
    }

    private static int limit(float rate) {
        return Math.round(SECONDS * rate) * 2;
    }

    private static ExplorerAudio page(File source, int offset, float rate, byte[] pcm) throws IOException {
        int frames = Math.min(limit(rate), pcm.length) / 2;
        if (frames == 0) throw new IOException("No audio in this section");
        File wav = Files.createTempFile("tarsos-explorer-", ".wav").toFile();
        try (var input = new AudioInputStream(new ByteArrayInputStream(pcm), mono(rate), frames)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, wav);
            return new ExplorerAudio(source, offset, wav, frames, rate, pcm.length > limit(rate));
        } catch (IOException | RuntimeException e) {
            if (!wav.delete()) wav.deleteOnExit();
            throw e;
        }
    }

    int millis() {
        return Math.max(1, Math.round(frames * 1000f / rate));
    }

    Clip openClip() throws IOException, LineUnavailableException {
        try (var input = AudioSystem.getAudioInputStream(wav)) {
            Clip clip = AudioSystem.getClip();
            try {
                clip.open(input);
                return clip;
            } catch (IOException | LineUnavailableException | RuntimeException e) {
                clip.close();
                throw e;
            }
        } catch (UnsupportedAudioFileException e) {
            throw new IOException(e);
        }
    }

    @Override public void close() {
        if (!wav.delete() && wav.exists()) wav.deleteOnExit();
    }
}
