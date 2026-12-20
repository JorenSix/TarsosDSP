package be.tarsos.dsp.example.gui;

import be.tarsos.dsp.ui.*;
import be.tarsos.dsp.ui.layers.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.function.IntConsumer;

/** Two analysis panels with one horizontal viewport in milliseconds. */
final class ExplorerPlots extends JPanel {
    final LinkedPanel waveform = new LinkedPanel(new CoordinateSystem(AxisUnit.AMPLITUDE, -1000, 1000));
    final LinkedPanel spectrum = new LinkedPanel(new CoordinateSystem(AxisUnit.FREQUENCY, 3000, 9600));
    private final int duration;
    private static final Color PITCH = new Color(0xc33819);

    ExplorerPlots(ExplorerAudio audio, IntConsumer seek) {
        super(new BorderLayout(0, 12));
        duration = audio.millis();
        reset();
        var upper = waveform.getCoordinateSystem();
        waveform.addLayer(new BackgroundLayer(upper));
        waveform.addLayer(new WaveFormLayer(upper, audio.wav()));
        waveform.addLayer(new TimeAxisLayer(upper));
        var beats = new BeatLayer(upper, audio.wav(), true, false);
        var showBeats = new JCheckBox("Show beats");
        showBeats.setOpaque(false);
        showBeats.addActionListener(e -> {
            if (showBeats.isSelected()) waveform.addLayer(beats);
            else waveform.removeLayer(beats);
        });
        var lower = spectrum.getCoordinateSystem();
        spectrum.addLayer(new BackgroundLayer(lower));
        spectrum.addLayer(new FFTLayer(lower, audio.wav(), 4096, 3072));
        spectrum.addLayer(new VerticalFrequencyAxisLayer(lower));
        spectrum.addLayer(new TimeAxisLayer(lower));
        var pitch = new PitchContourLayer(lower, audio.wav(), PITCH, 2048, 1536);
        spectrum.addLayer(pitch);
        var showPitch = new JCheckBox("Pitch contour", true);
        showPitch.setForeground(PITCH);
        showPitch.setOpaque(false);
        showPitch.addActionListener(e -> {
            if (showPitch.isSelected()) spectrum.addLayer(pitch);
            else spectrum.removeLayer(pitch);
        });
        waveform.setPreferredSize(new Dimension(500, 140));
        add(section("01    Waveform", waveform, showBeats), BorderLayout.NORTH);
        add(section("02    FFT spectrogram", spectrum, showPitch), BorderLayout.CENTER);
        for (var panel : new LinkedPanel[]{waveform, spectrum}) {
            var mouse = new Navigation(panel, seek);
            panel.addMouseWheelListener(mouse);
            panel.addMouseListener(mouse);
            panel.addMouseMotionListener(mouse);
        }
    }

    private static JPanel section(String title, LinkedPanel plot, JCheckBox option) {
        JPanel section = new JPanel(new BorderLayout(0, 4));
        JPanel header = new JPanel(new BorderLayout());
        header.add(new JLabel(title), BorderLayout.WEST);
        header.add(option, BorderLayout.EAST);
        section.add(header, BorderLayout.NORTH);
        section.add(plot);
        return section;
    }

    void reset() { view(0, duration); }

    void view(float start, float width) {
        width = Math.min(duration, Math.max(100, width));
        start = Math.max(0, Math.min(start, duration - width));
        for (var panel : new LinkedPanel[]{waveform, spectrum}) {
            panel.getCoordinateSystem().setMin(Axis.X, start);
            panel.getCoordinateSystem().setMax(Axis.X, start + width);
            panel.repaint();
        }
    }

    void dispose() {
        waveform.removeLayers();
        spectrum.removeLayers();
    }

    private final class Navigation extends MouseAdapter {
        private final LinkedPanel panel;
        private final CoordinateSystem cs;
        private final IntConsumer seek;
        private int anchor;
        private float start;

        Navigation(LinkedPanel panel, IntConsumer seek) {
            this.panel = panel;
            this.cs = panel.getCoordinateSystem();
            this.seek = seek;
        }

        private float fraction(int x) { return x / (float) Math.max(1, panel.getWidth()); }

        @Override public void mousePressed(MouseEvent e) {
            anchor = e.getX();
            start = cs.getMin(Axis.X);
        }

        @Override public void mouseDragged(MouseEvent e) {
            float width = cs.getDelta(Axis.X);
            view(start + fraction(anchor - e.getX()) * width, width);
        }

        @Override public void mouseClicked(MouseEvent e) {
            seek.accept(Math.round(cs.getMin(Axis.X) + fraction(e.getX()) * cs.getDelta(Axis.X)));
        }

        @Override public void mouseWheelMoved(MouseWheelEvent e) {
            float width = cs.getDelta(Axis.X);
            float next = (float) (width * Math.pow(1.2, e.getPreciseWheelRotation()));
            next = Math.min(duration, Math.max(100, next));
            view(cs.getMin(Axis.X) + fraction(e.getX()) * (width - next), next);
        }
    }
}
