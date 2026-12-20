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

package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.AudioEvent;
import be.tarsos.dsp.AudioProcessor;
import be.tarsos.dsp.BitDepthProcessor;
import be.tarsos.dsp.GainProcessor;
import be.tarsos.dsp.example.TarsosDSPExampleStarter;
import be.tarsos.dsp.io.TarsosDSPAudioFormat;
import be.tarsos.dsp.io.TarsosDSPAudioFloatConverter;
import be.tarsos.dsp.io.UniversalAudioInputStream;
import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;
import be.tarsos.dsp.io.jvm.AudioPlayer;
import be.tarsos.dsp.wavelet.HaarWaveletCoder;
import be.tarsos.dsp.wavelet.HaarWaveletDecoder;

import javax.sound.sampled.UnsupportedAudioFileException;
import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class HaarWaveletAudioCompression extends JFrame {
    private static final long serialVersionUID = -7385116325411493047L;
    private static final int RATE = 44100;
    private static final int BLOCK = 32;

    public HaarWaveletAudioCompression(String source) {
        super("Audio compression");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Controls controls = new Controls(source, AudioPlayer::new);
        setContentPane(controls);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) { controls.stop(); }
        });
    }

    /** Four bars of plucked arpeggios. Each beat fades to zero at both ends. */
    private static byte[] music(TarsosDSPAudioFormat format) {
        int[][] chords = {{60,64,67,71}, {57,60,64,67}, {53,57,60,64}, {55,59,62,69}};
        int[] pattern = {0, 2, 1, 3, 2, 1, 3, 2};
        int step = RATE / 4;
        float[] samples = new float[chords.length * pattern.length * step];
        int offset = 0;
        for (int[] chord : chords) {
            double bass = 220 * Math.pow(2, (chord[0] - 69) / 12.0);
            for (int index : pattern) {
                double pitch = 440 * Math.pow(2, (chord[index] - 69) / 12.0);
                for (int i = 0; i < step; i++) {
                    double t = i / (double) RATE;
                    double phase = 2 * Math.PI * pitch * t;
                    double envelope = Math.min(1, t * 250) * Math.exp(-7 * t)
                            * Math.min(1, (step - 1 - i) / 512.0);
                    samples[offset++] = (float) (envelope * (0.32 * Math.sin(phase)
                            + 0.12 * Math.sin(2 * phase) + 0.06 * Math.sin(4 * phase)
                            + 0.20 * Math.sin(2 * Math.PI * bass * t)));
                }
            }
        }
        byte[] pcm = new byte[samples.length * format.getFrameSize()];
        TarsosDSPAudioFloatConverter.getConverter(format).toByteArray(samples, pcm);
        return pcm;
    }

    static AudioDispatcher open(String source) throws Exception {
        if (source == null) {
            var format = new TarsosDSPAudioFormat(RATE, 16, 1, true, false);
            var loop = new ByteArrayInputStream(music(format)) {
                @Override public int read(byte[] b, int off, int len) {
                    if (available() == 0) reset();
                    return super.read(b, off, len);
                }
            };
            return new AudioDispatcher(new UniversalAudioInputStream(loop, format), BLOCK, 0);
        }
        File file = new File(source);
        if (file.isFile()) {
            try {
                return AudioDispatcherFactory.fromFileMono(file, BLOCK, 0);
            } catch (UnsupportedAudioFileException unsupported) {
                // Compressed files and explicit command-line URLs use FFmpeg.
            }
        }
        return AudioDispatcherFactory.fromPipe(source, RATE, BLOCK, 0);
    }

    record Settings(int gain, int compression, int bits) {}

    /** Only the playback thread touches the processors. Apply edits between blocks. */
    static final class Effect implements AudioProcessor {
        private final HaarWaveletCoder coder = new HaarWaveletCoder();
        private final HaarWaveletDecoder decoder = new HaarWaveletDecoder();
        private final GainProcessor gain = new GainProcessor(1);
        private final BitDepthProcessor depth = new BitDepthProcessor();
        volatile Settings settings = new Settings(100, 10, 16);

        @Override public boolean process(AudioEvent event) {
            Settings current = settings;
            if (current.compression() > 0) {
                // The coder uses a zero-based threshold and discards ties.
                coder.setCompression(current.compression() - 1);
                coder.process(event);
                decoder.process(event);
            }
            gain.setGain(current.gain() / 100.0);
            gain.process(event);
            depth.setBitDepth(current.bits());
            return depth.process(event);
        }

        @Override public void processingFinished() {}
    }

    @FunctionalInterface
    interface Output {
        AudioProcessor create(TarsosDSPAudioFormat format) throws Exception;
    }

    private record Source(String title, String path) {
        @Override public String toString() { return title; }
    }

    static final class Controls extends JPanel {
        final JButton play = DemoStyle.button("Play");
        final JButton stop = DemoStyle.button("Stop");
        private final JButton browse = DemoStyle.button("Open file…");
        private final JComboBox<Source> sources = new JComboBox<>();
        final JLabel status = new JLabel();
        private final Output output;
        private final Effect effect = new Effect();
        private Playback current;

        Controls(String source, Output output) {
            super(new BorderLayout(0, 14));
            this.output = output;
            sources.addItem(new Source("Built-in music loop", null));
            if (source != null && !source.isBlank()) select(source);
            sources.addActionListener(e -> ready());
            browse.addActionListener(e -> {
                JFileChooser chooser = new JFileChooser();
                if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                    select(chooser.getSelectedFile().getAbsolutePath());
            });
            JPanel input = new JPanel(new BorderLayout(10, 0));
            input.add(new JLabel("Source"), BorderLayout.WEST);
            input.add(sources);
            input.add(browse, BorderLayout.EAST);
            add(input, BorderLayout.NORTH);

            JSlider gain = new JSlider(0, 200, 100);
            JSlider compression = new JSlider(0, BLOCK - 1, 10);
            // At one bit BitDepthProcessor would divide by zero.
            JSlider depth = new JSlider(2, 16, 16);
            JPanel sliders = new JPanel(new GridLayout(3, 1, 0, 10));
            sliders.add(control("Gain", gain, "%"));
            sliders.add(control("Wavelet compression", compression, " / 31"));
            sliders.add(control("Bit depth", depth, " bits"));
            for (JSlider slider : new JSlider[]{gain, compression, depth})
                slider.addChangeListener(e -> effect.settings =
                        new Settings(gain.getValue(), compression.getValue(), depth.getValue()));
            add(sliders);

            JPanel transport = new JPanel(new BorderLayout(10, 0));
            transport.add(play, BorderLayout.WEST);
            transport.add(stop, BorderLayout.EAST);
            transport.add(status);
            add(transport, BorderLayout.SOUTH);
            play.addActionListener(e -> {
                current = new Playback(selected().path());
                enableSelection(false);
                feedback("Opening audio…");
                current.execute();
            });
            stop.addActionListener(e -> stop());
            enableSelection(true);
            ready();
        }

        private JPanel control(String name, JSlider slider, String unit) {
            JPanel panel = new JPanel(new BorderLayout());
            panel.add(DemoStyle.readout(name, slider, unit, 1), BorderLayout.NORTH);
            panel.add(slider);
            return panel;
        }

        private Source selected() { return (Source) sources.getSelectedItem(); }

        private void select(String path) {
            if (sources.getItemCount() > 1) sources.removeItemAt(1);
            sources.addItem(new Source(path.startsWith("http") ? "Command-line stream" : new File(path).getName(), path));
            sources.setSelectedIndex(1);
        }

        private void ready() {
            feedback(selected().path() == null ? "Ready · 8-second loop" : "Ready · press Play");
        }

        private void feedback(String message) {
            status.setToolTipText(message);
            status.setText(message);
        }

        private void enableSelection(boolean enabled) {
            play.setEnabled(enabled);
            sources.setEnabled(enabled);
            browse.setEnabled(enabled);
            stop.setEnabled(!enabled);
        }

        void stop() {
            if (current == null || current.stopped) return;
            current.stopped = true;
            stop.setEnabled(false);
            feedback("Stopping…");
            AudioDispatcher active = current.active;
            if (active != null) CompletableFuture.runAsync(active::stop);
        }

        private final class Playback extends SwingWorker<Void, Void> {
            private final String path;
            private volatile AudioDispatcher active;
            private volatile boolean stopped;

            Playback(String path) { this.path = path; }

            @Override protected Void doInBackground() throws Exception {
                if (stopped) return null;
                AudioDispatcher dispatcher = open(path);
                try {
                    if (stopped) return null;
                    dispatcher.addAudioProcessor(effect);
                    dispatcher.addAudioProcessor(output.create(dispatcher.getFormat()));
                    active = dispatcher;
                    if (stopped) return null;
                    SwingUtilities.invokeLater(() -> {
                        if (current == this && !stopped)
                            feedback(path == null ? "Playing · music loop" : "Playing");
                    });
                    dispatcher.run();
                } finally {
                    dispatcher.stop();
                }
                return null;
            }

            @Override protected void done() {
                current = null;
                enableSelection(true);
                try {
                    get();
                    feedback(stopped ? "Stopped" : "Finished · press Play to replay");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    feedback("Interrupted");
                } catch (ExecutionException ex) {
                    String message = ex.getCause().getMessage();
                    feedback(stopped ? "Stopped" : "Cannot play · " +
                            (message == null ? ex.getCause().getClass().getSimpleName() : message));
                }
            }
        }
    }

    public static void main(String[] args) throws InvocationTargetException, InterruptedException {
        String source = args.length == 1 ? args[0] : null;
        DemoStyle.open(() -> new HaarWaveletAudioCompression(source), 540, 430);
    }

    public static class HaarWaveletAudioCompressionStarter extends TarsosDSPExampleStarter {
        @Override public String name() { return "Audio compression"; }
        @Override public String description() {
            return "Adjust wavelet compression and bit depth on a music loop or your own file.";
        }
        @Override public void start(String... args) {
            DemoStyle.open(() -> new HaarWaveletAudioCompression(args.length == 1 ? args[0] : null), 540, 430);
        }
    }
}
