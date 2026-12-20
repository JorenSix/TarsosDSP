package be.tarsos.dsp.util;

import java.io.File;
import java.util.regex.Pattern;

/**
 * Compatibility lookup for locally installed FFmpeg. Never downloads software.
 * @deprecated Use {@link be.tarsos.dsp.io.PipeDecoder#forExecutable(java.nio.file.Path)}
 * or install ffmpeg on PATH.
 */
@Deprecated
public class FFMPEGDownloader {
    /** @return an executable path or null if FFmpeg is unavailable */
    public String ffmpegBinary() {
        return findExecutable(System.getenv("PATH"));
    }

    static String findExecutable(String path) {
        if (path == null) return null;
        String name = File.separatorChar == '\\' ? "ffmpeg.exe" : "ffmpeg";
        for (String dir : path.split(Pattern.quote(File.pathSeparator))) {
            if (dir.isEmpty()) continue;
            File file = new File(dir, name);
            if (file.isFile() && file.canExecute()) return file.getAbsolutePath();
        }
        return null;
    }
}
