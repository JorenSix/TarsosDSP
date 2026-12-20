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

import be.tarsos.dsp.util.AudioResourceUtils;
import java.io.InputStream;
import java.util.Objects;

/** Mono PCM decoded by FFmpeg or an application-supplied decoder. */
public class PipedAudioStream {
    private static volatile PipeDecoder defaultDecoder;
    private final String resource;
    private final PipeDecoder decoder;

    /** Set the default for future streams. Null restores PATH lookup. */
    public static void setDecoder(PipeDecoder decoder) {
        defaultDecoder = decoder;
    }

    public PipedAudioStream(String resource) {
        this(resource, defaultDecoder);
    }

    /** An explicit decoder takes precedence over the application default. */
    public PipedAudioStream(String resource, PipeDecoder decoder) {
        this.resource = Objects.requireNonNull(resource);
        this.decoder = decoder == null ? new PipeDecoder() : decoder;
    }

    public TarsosDSPAudioInputStream getMonoStream(int sampleRate, double offset) {
        return getMonoStream(sampleRate, offset, -1);
    }

    /** Offset and duration are in seconds. A nonpositive duration reads to EOF. */
    public TarsosDSPAudioInputStream getMonoStream(int sampleRate, double offset, double duration) {
        String input = AudioResourceUtils.sanitizeResource(resource);
        InputStream stream = decoder.getDecodedStream(input, sampleRate, offset, duration);
        return new UniversalAudioInputStream(stream, PipeDecoder.getTargetAudioFormat(sampleRate));
    }
}
