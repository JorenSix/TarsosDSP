package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.example.TarsosDSPExampleStarter;

import javax.sound.sampled.Clip;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.concurrent.ExecutionException;

/** Browse local audio with the JVM analysis layers. Playback is always opt-in. */
public final class AudioExplorer extends TarsosDSPExampleStarter {
    @Override public String name() { return "Audio Explorer"; }
    @Override public String description() { return "Explore waveforms, spectra, pitch and beats in a recording."; }
    @Override public void start(String... args) { main(args); }

    public static void main(String... args) {
        DemoStyle.open(() -> {
            JFrame frame = new JFrame("Audio Explorer");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            Controls controls = new Controls();
            frame.setContentPane(controls);
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosed(WindowEvent e) { controls.dispose(); }
            });
            controls.load(args.length == 0 ? null : new File(args[0]), 0);
            return frame;
        }, 1040, 740);
    }

    static final class Controls extends JPanel {
        private final JButton choose = DemoStyle.button("Open audio…");
        private final JButton sample = DemoStyle.button("Example");
        private final JButton previous = DemoStyle.button("Previous");
        private final JButton next = DemoStyle.button("Next");
        private final JPanel pages = buttons(previous, next);
        private final JButton reset = DemoStyle.button("Reset view");
        private final JButton play = DemoStyle.button("Play");
        private final JLabel source = new JLabel();
        private final JLabel clock = new JLabel();
        private final JSlider position = new JSlider(0, 1, 0);
        private final Timer timer = new Timer(50, e -> tick());
        ExplorerAudio audio;
        ExplorerPlots plots;
        private Clip clip;
        private boolean disposed;
        private boolean updating;

        Controls() {
            super(new BorderLayout(0, 12));
            JPanel files = new JPanel(new BorderLayout(12, 0));
            files.add(buttons(choose, sample), BorderLayout.WEST);
            files.add(source);
            files.add(pages, BorderLayout.EAST);
            add(files, BorderLayout.NORTH);
            JPanel transport = new JPanel(new BorderLayout(12, 8));
            transport.add(play, BorderLayout.WEST);
            transport.add(position);
            transport.add(clock, BorderLayout.EAST);
            JPanel help = new JPanel(new BorderLayout());
            help.add(new JLabel("Click to seek    /    Scroll to zoom    /    Drag to pan"));
            help.add(reset, BorderLayout.EAST);
            transport.add(help, BorderLayout.SOUTH);
            add(transport, BorderLayout.SOUTH);
            choose.addActionListener(e -> {
                JFileChooser chooser = new JFileChooser(audio == null || audio.source() == null ? null : audio.source().getParentFile());
                if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                    load(chooser.getSelectedFile(), 0);
            });
            sample.addActionListener(e -> load(null, 0));
            previous.addActionListener(e -> load(audio.source(), audio.offset() - ExplorerAudio.SECONDS));
            next.addActionListener(e -> load(audio.source(), audio.offset() + ExplorerAudio.SECONDS));
            reset.addActionListener(e -> plots.reset());
            play.addActionListener(e -> togglePlayback());
            position.getAccessibleContext().setAccessibleName("Playback position");
            position.addChangeListener(e -> {
                if (audio == null || updating) return;
                if (clip != null) clip.setMicrosecondPosition(position.getValue() * 1000L);
                updateClock();
            });
            enableControls(false);
        }

        private static JPanel buttons(JButton left, JButton right) {
            JPanel group = new JPanel(new GridLayout(1, 2, 6, 0));
            group.add(left);
            group.add(right);
            return group;
        }

        private void enableControls(boolean ready) {
            choose.setEnabled(ready);
            sample.setEnabled(ready);
            pages.setVisible(audio != null && (audio.hasNext() || audio.offset() > 0));
            previous.setEnabled(ready && audio != null && audio.offset() > 0);
            next.setEnabled(ready && audio != null && audio.hasNext());
            play.setEnabled(ready && audio != null);
            reset.setEnabled(ready && audio != null);
            position.setEnabled(ready && audio != null);
        }

        void load(File file, int offset) {
            pause();
            enableControls(false);
            source.setText("Loading audio…");
            new SwingWorker<ExplorerAudio, Void>() {
                @Override protected ExplorerAudio doInBackground() throws Exception {
                    return ExplorerAudio.load(file, offset);
                }

                @Override protected void done() {
                    try {
                        ExplorerAudio loaded = get();
                        if (disposed) {
                            loaded.close();
                            return;
                        }
                        release();
                        audio = loaded;
                        plots = new ExplorerPlots(audio, position::setValue);
                        add(plots, BorderLayout.CENTER);
                        position.setMaximum(audio.millis());
                        position.setValue(0);
                        updateClock();
                        revalidate();
                        repaint();
                    } catch (ExecutionException ex) {
                        error("Cannot open audio", ex.getCause());
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } finally {
                        if (!disposed) {
                            describe();
                            enableControls(true);
                        }
                    }
                }
            }.execute();
        }

        private void describe() {
            if (audio == null) {
                source.setText("Choose a recording or load the example.");
                return;
            }
            String name = audio.source() == null ? "Built-in arpeggio" : audio.source().getName();
            String range = audio.hasNext() || audio.offset() > 0
                    ? String.format("    ·    %.1f–%.1f s", (double) audio.offset(), audio.offset() + audio.millis()/1000.0) : "";
            source.setText(name + range);
            source.setToolTipText(audio.source() == null
                    ? name : audio.source().getAbsolutePath());
        }

        private void error(String title, Throwable failure) {
            if (!disposed) JOptionPane.showMessageDialog(this, failure.getMessage(), title, JOptionPane.ERROR_MESSAGE);
        }

        private void togglePlayback() {
            if (timer.isRunning()) {
                pause();
            } else if (clip != null) {
                startClip();
            } else {
                enableControls(false);
                play.setText("Opening…");
                ExplorerAudio current = audio;
                new SwingWorker<Clip, Void>() {
                    @Override protected Clip doInBackground() throws Exception { return current.openClip(); }
                    @Override protected void done() {
                        play.setText("Play");
                        try {
                            Clip opened = get();
                            if (disposed) opened.close();
                            else {
                                clip = opened;
                                startClip();
                            }
                        } catch (ExecutionException ex) {
                            error("Cannot start playback", ex.getCause());
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                        } finally {
                            if (!disposed) enableControls(true);
                        }
                    }
                }.execute();
            }
        }

        private void startClip() {
            if (position.getValue() == position.getMaximum()) position.setValue(0);
            clip.setMicrosecondPosition(position.getValue() * 1000L);
            clip.start();
            play.setText("Pause");
            timer.start();
        }

        private void pause() {
            timer.stop();
            if (clip != null) clip.stop();
            play.setText("Play");
        }

        private void tick() {
            if (clip == null || position.getValueIsAdjusting()) return;
            boolean finished = clip.getFramePosition() >= clip.getFrameLength();
            updating = true;
            position.setValue(finished ? audio.millis() : (int) (clip.getMicrosecondPosition() / 1000));
            updating = false;
            updateClock();
            if (finished) pause();
        }

        private void updateClock() {
            clock.setText(String.format("%05.2f / %05.2f s", position.getValue()/1000.0, audio.millis()/1000.0));
        }

        private void release() {
            pause();
            if (clip != null) {
                clip.close();
                clip = null;
            }
            if (plots != null) {
                plots.dispose();
                remove(plots);
                plots = null;
            }
            if (audio != null) {
                audio.close();
                audio = null;
            }
        }

        void dispose() {
            disposed = true;
            release();
        }
    }
}
