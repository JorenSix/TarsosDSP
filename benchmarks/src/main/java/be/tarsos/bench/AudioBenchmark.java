package be.tarsos.bench;

import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.mfcc.MFCC;
import be.tarsos.dsp.pitch.FastYin;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode({Mode.Throughput, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class AudioBenchmark {
    @Param({"512", "2048"}) public int size;
    @Param({"44100", "48000"}) public int rate;
    private AudioEvent event;
    private FastYin pitch;
    private MFCC features;

    @Setup
    public void setup() {
        event = new AudioEvent(new TarsosDSPAudioFormat(rate, 16, 1, true, false));
        float[] samples = new float[size];
        for (int i = 0; i < size; i++) samples[i] = (float) Math.sin(2 * Math.PI * 440 * i / rate);
        event.setFloatBuffer(samples);
        pitch = new FastYin(rate, size);
        features = new MFCC(size, rate);
    }

    @Benchmark public float pitch() { return pitch.getPitch(event.getFloatBuffer()).getPitch(); }
    @Benchmark public MFCC mfcc() { features.process(event); return features; }
}
