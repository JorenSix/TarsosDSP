package be.tarsos.dsp.example.gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.*;
import java.util.function.Supplier;

import static javax.swing.BorderFactory.*;

/** Paper, ink and a small waveform mark shared with the audio manual. */
public final class DemoStyle {
    static final Color PAPER = new Color(0xf7f6f0);
    static final Color INK = new Color(0x171715);
    public static final Color RULE = new Color(0xaaa9a1);
    private static final Color ACCENT = new Color(0x365865);
    private static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    private static final Font LABEL = BODY.deriveFont(Font.BOLD);

    private DemoStyle() {}

    public static void install() {
        for (String type : new String[]{"Panel", "Label", "RadioButton", "Slider", "Viewport"}) {
            UIManager.put(type + ".background", PAPER);
            UIManager.put(type + ".foreground", INK);
            UIManager.put(type + ".font", BODY);
        }
        UIManager.put("TextArea.background", INK);
        UIManager.put("TextArea.foreground", PAPER);
        UIManager.put("TextArea.font", new Font(Font.MONOSPACED, Font.PLAIN, 13));
        UIManager.put("TextArea.margin", new Insets(10, 12, 10, 12));
        UIManager.put("TitledBorder.titleColor", INK);
        UIManager.put("TitledBorder.font", LABEL);
        UIManager.put("TitledBorder.border", createCompoundBorder(
                createMatteBorder(1, 0, 0, 0, RULE), createEmptyBorder(6, 0, 10, 0)));
        UIManager.put("ScrollPane.border", createEmptyBorder());
        UIManager.put("ProgressBar.foreground", ACCENT);
    }

    public static JPanel header(String title) {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setBackground(INK);
        panel.setBorder(createEmptyBorder(18, 24, 18, 24));
        JLabel brand = new JLabel("TarsosDSP", new WaveIcon(), JLabel.LEFT);
        brand.setIconTextGap(10);
        brand.setForeground(PAPER);
        brand.setFont(LABEL.deriveFont(24f));
        panel.add(brand, BorderLayout.WEST);
        JLabel section = new JLabel(title);
        section.setForeground(PAPER);
        section.setFont(LABEL);
        panel.add(section, BorderLayout.EAST);
        return panel;
    }

    private static class WaveIcon implements Icon {
        private static final int[] HEIGHTS = {5, 14, 24, 11, 19, 9, 4};
        @Override public int getIconWidth() { return 33; }
        @Override public int getIconHeight() { return 24; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(PAPER);
            for (int i = 0; i < HEIGHTS.length; i++) {
                g.fillRoundRect(x + i * 5, y + (24 - HEIGHTS[i]) / 2, 3, HEIGHTS[i], 3, 3);
            }
        }
    }

    public static JButton button(String title) {
        JButton button = new JButton(title);
        button.setUI(new BasicButtonUI());
        button.setFont(LABEL);
        button.setBorder(createEmptyBorder(10, 16, 10, 16));
        button.setForeground(PAPER);
        button.setBackground(INK);
        button.setRolloverEnabled(true);
        button.addChangeListener(event -> button.setBackground(
                !button.isEnabled() ? RULE :
                button.getModel().isRollover() || button.getModel().isPressed() ? ACCENT : INK));
        button.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                button.setBorder(createCompoundBorder(createLineBorder(RULE, 3), createEmptyBorder(7, 13, 7, 13)));
            }
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                button.setBorder(createEmptyBorder(10, 16, 10, 16));
            }
        });
        return button;
    }

    static void append(JTextArea log, String message) {
        log.append(message);
        if (log.getLineCount() > 400) {
            int end = log.getDocument().getDefaultRootElement().getElement(49).getEndOffset();
            log.replaceRange("", 0, end);
        }
        log.setCaretPosition(log.getDocument().getLength());
    }

    static JLabel readout(String name, JSlider slider, String unit, int divisor) {
        JLabel label = new JLabel();
        label.setLabelFor(slider);
        Runnable update = () -> {
            String value = divisor == 1 ? Integer.toString(slider.getValue())
                    : Double.toString(slider.getValue() / (double) divisor);
            label.setText(name + "   " + value + unit);
        };
        slider.addChangeListener(e -> update.run());
        update.run();
        return label;
    }

    static void open(Supplier<JFrame> create, int width, int height) {
        SwingUtilities.invokeLater(() -> {
            install();
            JFrame frame = create.get();
            JPanel panel = new JPanel(new BorderLayout());
            panel.add(header(frame.getTitle()), BorderLayout.NORTH);
            JPanel body = new JPanel(new BorderLayout());
            body.setBorder(createEmptyBorder(18, 20, 20, 20));
            body.add(frame.getContentPane(), BorderLayout.CENTER);
            panel.add(body, BorderLayout.CENTER);
            frame.setContentPane(panel);
            frame.pack();
            frame.setSize(Math.max(width, frame.getWidth()), Math.max(height, frame.getHeight()));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
