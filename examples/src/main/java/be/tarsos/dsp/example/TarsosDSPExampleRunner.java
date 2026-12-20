package be.tarsos.dsp.example;

import be.tarsos.dsp.example.gui.DemoStyle;
import org.reflections.Reflections;

import javax.swing.*;
import java.awt.*;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Runs either GUI or CLI example applications. */
public class TarsosDSPExampleRunner {
    public static class TarsosDSPExampleChooser extends JFrame {
        public TarsosDSPExampleChooser(List<TarsosDSPExampleStarter> starters) {
            super("TarsosDSP examples");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setContentPane(chooser(starters));
        }
    }

    static JPanel chooser(List<TarsosDSPExampleStarter> starters) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(DemoStyle.header("Audio examples"), BorderLayout.NORTH);
        JPanel rows = new JPanel(new GridLayout(0, 1));
        rows.setBorder(BorderFactory.createEmptyBorder(0, 24, 12, 24));
        for (TarsosDSPExampleStarter starter : starters) {
            JPanel row = new JPanel(new BorderLayout(16, 0));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, DemoStyle.RULE),
                    BorderFactory.createEmptyBorder(13, 0, 13, 0)));
            JPanel labels = new JPanel(new BorderLayout(0, 4));
            JLabel title = new JLabel(starter.name());
            title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
            labels.add(title, BorderLayout.NORTH);
            labels.add(new JLabel(starter.description()), BorderLayout.CENTER);
            row.add(labels, BorderLayout.CENTER);
            JButton launch = DemoStyle.button("Open  →");
            launch.getAccessibleContext().setAccessibleName("Open " + starter.name());
            launch.addActionListener(event -> starter.start());
            row.add(launch, BorderLayout.EAST);
            rows.add(row);
        }
        if (starters.isEmpty()) rows.add(new JLabel("No graphical examples found."));
        JPanel body = new JPanel(new BorderLayout());
        body.add(rows, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    static List<TarsosDSPExampleStarter> discover(
            Collection<Class<? extends TarsosDSPExampleStarter>> types, boolean gui, PrintStream errors) {
        Map<String, TarsosDSPExampleStarter> byName = new TreeMap<>();
        for (var type : types.stream().sorted(Comparator.comparing(Class::getName)).toList()) {
            TarsosDSPExampleStarter starter;
            try {
                starter = type.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException | LinkageError e) {
                errors.println("Skipping " + type.getName() + " (" + (e.getCause() == null ? e : e.getCause()) + ")");
                continue;
            }
            if (starter.hasGUI() != gui) continue;
            if (byName.putIfAbsent(starter.name(), starter) != null) {
                throw new IllegalStateException("Duplicate example name: " + starter.name());
            }
        }
        return List.copyOf(byName.values());
    }

    static void runCommand(List<TarsosDSPExampleStarter> examples, PrintStream out, PrintStream errors,
                           String... args) {
        if (examples.isEmpty()) {
            errors.println("No command-line examples found.");
            return;
        }
        String name = args[0];
        if (name.equalsIgnoreCase("list")) {
            out.println("TarsosDSP command-line examples");
            for (var example : examples) out.println("\t" + example.name() + "\t" + example.description());
            out.println("Usage: java -jar examples-all.jar <example> [arguments]");
            return;
        }
        var matches = examples.stream().filter(s -> s.name().startsWith(name)).toList();
        var selected = matches.stream().filter(s -> s.name().equals(name)).findFirst();
        if (selected.isPresent() || matches.size() == 1) {
            selected.orElseGet(() -> matches.get(0)).start(Arrays.copyOfRange(args, 1, args.length));
        } else {
            errors.println((matches.isEmpty() ? "Unknown example: " : "Ambiguous example: ") + name);
            for (var example : matches.isEmpty() ? examples : matches) errors.println("\t" + example.name());
        }
    }

    public static void main(String... args) {
        boolean gui = args.length == 0;
        var types = new Reflections("be.tarsos.dsp").getSubTypesOf(TarsosDSPExampleStarter.class);
        var examples = discover(types, gui, System.err);
        if (gui) {
            SwingUtilities.invokeLater(() -> {
                DemoStyle.install();
                var frame = new TarsosDSPExampleChooser(examples);
                frame.pack();
                frame.setSize(680, Math.min(frame.getHeight(), 680));
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
            });
        } else {
            runCommand(examples, System.out, System.err, args);
        }
    }
}
