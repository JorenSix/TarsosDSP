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
import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;

import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** A device selection never opens a microphone. Start is always an explicit action. */
public class MicrophoneInputPanel extends JPanel {
    @FunctionalInterface
    interface Configure {
        void processors(AudioDispatcher dispatcher) throws LineUnavailableException;
    }

    private final JComboBox<Mixer.Info> devices = new JComboBox<>();
    private final JButton toggle = DemoStyle.button("Start");
    private final JButton refresh = DemoStyle.button("Refresh");
    private final JLabel status = new JLabel();
    private final Supplier<List<Mixer.Info>> enumerate;
    private final Configure configure;
    private AudioDispatcher active;
    private int generation;
    private boolean opening;

    /** Legacy property-change picker for experimental examples owning their own dispatcher. */
    public MicrophoneInputPanel() {
        this(1024, null);
    }

    MicrophoneInputPanel(int size, Configure configure) {
        this(size, configure, MicrophoneInputPanel::inputs);
    }

    MicrophoneInputPanel(int size, Configure configure, Supplier<List<Mixer.Info>> enumerate) {
        super(new BorderLayout(8, 8));
        this.enumerate = enumerate;
        this.configure = configure;
        setBorder(new TitledBorder("1. Microphone"));
        devices.getAccessibleContext().setAccessibleName("Microphone");
        devices.setPrototypeDisplayValue(new Mixer.Info("Select microphone", "", "", "") {});
        devices.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setText(value instanceof Mixer.Info info ? info.getName() : "No audio inputs");
                return this;
            }
        });
        devices.addActionListener(e -> {
            Mixer.Info info = (Mixer.Info) devices.getSelectedItem();
            devices.setToolTipText(info == null ? null : info.getName() + " — " + info.getDescription());
        });
        refresh.addActionListener(e -> refresh());
        toggle.addActionListener(e -> {
            if (opening || active != null) {
                stop();
                return;
            }
            Mixer.Info info = (Mixer.Info) devices.getSelectedItem();
            if (info == null) return;
            if (configure == null) {
                try {
                    firePropertyChange("mixer", null, AudioSystem.getMixer(info));
                } catch (RuntimeException ex) {
                    failure(ex);
                }
            } else {
                open(() -> AudioDispatcherFactory.fromMicrophone(info, size, 0), "Listening");
            }
        });
        JPanel actions = new JPanel(new BorderLayout(6, 0));
        actions.add(refresh, BorderLayout.WEST);
        actions.add(toggle, BorderLayout.EAST);
        add(devices, BorderLayout.CENTER);
        add(actions, BorderLayout.EAST);
        add(status, BorderLayout.SOUTH);
        refresh();
    }

    private static List<Mixer.Info> inputs() {
        List<Mixer.Info> inputs = new ArrayList<>();
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            try {
                if (AudioSystem.getMixer(info).getTargetLineInfo(new Line.Info(TargetDataLine.class)).length > 0)
                    inputs.add(info);
            } catch (IllegalArgumentException ignored) {
                // A device may have disconnected during enumeration.
            }
        }
        return inputs;
    }

    private void refresh() {
        Mixer.Info previous = (Mixer.Info) devices.getSelectedItem();
        devices.removeAllItems();
        try {
            for (Mixer.Info info : enumerate.get()) {
                devices.addItem(info);
                if (previous != null && previous.toString().equals(info.toString())) devices.setSelectedItem(info);
            }
            idle();
        } catch (RuntimeException ex) {
            failure(ex);
        }
    }

    private void idle() {
        opening = false;
        boolean available = devices.getItemCount() > 0;
        devices.setEnabled(available);
        refresh.setEnabled(true);
        toggle.setText("Start");
        toggle.setEnabled(available);
        status.setText(available ? (configure == null ? "Choose an input and press Start." : "Microphone off") : "Connect a microphone and choose Refresh.");
        status.setToolTipText(null);
    }

    private void failure(Throwable cause) {
        idle();
        status.setText("Audio unavailable. Check permissions and the device.");
        status.setToolTipText(cause.toString());
    }

    void open(Callable<AudioDispatcher> source, String message) {
        stop();
        int request = generation;
        devices.setEnabled(false);
        refresh.setEnabled(false);
        opening = true;
        toggle.setText("Cancel");
        toggle.setEnabled(true);
        status.setText("Opening audio…");
        new SwingWorker<AudioDispatcher, Void>() {
            @Override protected AudioDispatcher doInBackground() throws Exception {
                return source.call();
            }

            @Override protected void done() {
                try {
                    AudioDispatcher dispatcher = get();
                    if (generation != request) {
                        dispatcher.stop();
                        return;
                    }
                    opening = false;
                    active = dispatcher;
                    configure.processors(dispatcher);
                    toggle.setEnabled(true);
                    toggle.setText("Stop");
                    status.setText(message);
                    new Thread(() -> runAudio(dispatcher, request), "Demo audio").start();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    if (generation == request) failure(ex);
                } catch (ExecutionException | LineUnavailableException | RuntimeException ex) {
                    if (generation == request) {
                        stop();
                        failure(ex.getCause() == null ? ex : ex.getCause());
                    }
                }
            }
        }.execute();
    }

    private void runAudio(AudioDispatcher dispatcher, int request) {
        try {
            dispatcher.run();
            SwingUtilities.invokeLater(() -> {
                if (generation == request) {
                    active = null;
                    idle();
                }
            });
        } catch (RuntimeException ex) {
            SwingUtilities.invokeLater(() -> {
                if (generation == request) {
                    active = null;
                    failure(ex);
                }
            });
        }
    }

    void stop() {
        generation++;
        AudioDispatcher dispatcher = active;
        active = null;
        idle();
        if (dispatcher != null) dispatcher.stop();
    }

    @Override public void removeNotify() {
        stop();
        super.removeNotify();
    }
}
