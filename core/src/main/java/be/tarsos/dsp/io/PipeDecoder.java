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

package be.tarsos.dsp.io;

import be.tarsos.dsp.util.FFMPEGDownloader;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.*;

/** Decodes audio as mono signed 16-bit little-endian PCM. Install ffmpeg on PATH
 * or supply its executable with {@link #forExecutable(Path)}. */
public class PipeDecoder {
    private final String executable;
    private final String[] legacy;
    private final int bufferSize;

    public PipeDecoder() {
        this(null, null, 10000);
    }

    private PipeDecoder(String executable, String[] legacy, int bufferSize) {
        if (bufferSize <= 0) throw new IllegalArgumentException("Expected a positive pipe buffer size");
        this.executable = executable;
        this.legacy = legacy;
        this.bufferSize = bufferSize;
    }

    /** Select a specific executable. A bad path never falls back to PATH. */
    public static PipeDecoder forExecutable(Path path) {
        File file = path.toAbsolutePath().toFile();
        if (!file.isFile() || !file.canExecute())
            throw new IllegalArgumentException("Expected an executable FFmpeg file at " + file);
        return new PipeDecoder(file.getPath(), null, 10000);
    }

    /** Legacy shell template. Use only with trusted commands and trusted resources. */
    public PipeDecoder(String pipeEnvironment, String pipeArgument, String pipeCommand,
                       String pipeLogFile, int pipeBuffer) {
        this(null, new String[]{pipeEnvironment, pipeArgument, pipeCommand}, pipeBuffer);
    }

    @SuppressWarnings("deprecation")
    private String binary() {
        if (executable != null) return executable;
        String installed = new FFMPEGDownloader().ffmpegBinary();
        if (installed == null)
            throw new IllegalStateException("Install ffmpeg on PATH or configure PipeDecoder.forExecutable(path)");
        return installed;
    }

    List<String> command(String resource, int rate, double offset, double duration) {
        if (resource == null || resource.isBlank() || rate <= 0 || !Double.isFinite(offset)
                || offset < 0 || !Double.isFinite(duration))
            throw new IllegalArgumentException("Invalid decoder input, sample rate, offset or duration");
        if (legacy != null) {
            String command = legacy[2].replace("%input_seeking%", Double.toString(offset))
                    .replace("%number_of_seconds%", duration > 0 ? "-t " + duration : "")
                    .replace("%sample_rate%", Integer.toString(rate))
                    .replace("%channels%", "1").replace("%resource%", resource);
            return List.of(legacy[0], legacy[1], command);
        }
        List<String> args = new ArrayList<>(List.of(binary(), "-nostdin", "-v", "error",
                "-ss", Double.toString(offset)));
        if (duration > 0) Collections.addAll(args, "-t", Double.toString(duration));
        Collections.addAll(args, "-i", resource, "-vn", "-ar", Integer.toString(rate),
                "-ac", "1", "-f", "s16le", "pipe:1");
        return args;
    }

    public InputStream getDecodedStream(String resource, int rate, double offset, double duration) {
        try {
            return new DecoderStream(new ProcessBuilder(command(resource, rate, offset, duration)).start(),
                    bufferSize, resource);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot start audio decoder", ex);
        }
    }

    private static final Pattern DURATION = Pattern.compile("Duration:\\s+(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)");

    /** Returns seconds, or -1 if duration is unavailable. FFmpeg -i can exit nonzero without an output. */
    public double getDuration(String resource) {
        try {
            Matcher match = DURATION.matcher(DecoderStream.probe(binary(), "-i", resource));
            if (match.find()) return Double.parseDouble(match.group(1)) * 3600
                    + Double.parseDouble(match.group(2)) * 60 + Double.parseDouble(match.group(3));
        } catch (IOException ignored) {
            // Preserve the unknown duration convention.
        }
        return -1;
    }

    public void printBinaryInfo() {
        try {
            System.out.print(DecoderStream.probe(binary(), "-version"));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public static TarsosDSPAudioFormat getTargetAudioFormat(int rate) {
        return new TarsosDSPAudioFormat(rate, 16, 1, true, false);
    }
}
