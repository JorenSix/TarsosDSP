package be.tarsos.dsp.ui.layers;

import be.tarsos.dsp.ui.Axis;
import be.tarsos.dsp.ui.AxisUnit;
import be.tarsos.dsp.ui.CoordinateSystem;
import be.tarsos.dsp.ui.LinkedPanel;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class LayerLifecycleTest {
    private final CoordinateSystem cs = new CoordinateSystem(AxisUnit.AMPLITUDE, -1, 1);

    @Test void timerAndListenersFollowPanelLifetime() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LinkedPanel panel = new LinkedPanel(cs);
            int before = panel.getMouseMotionListeners().length;
            TooltipLayer tooltip = new TooltipLayer(cs);
            MouseEvent move = new MouseEvent(panel, MouseEvent.MOUSE_MOVED, 1, 0, 5, 6, 0, false);
            panel.addLayer(tooltip);
            panel.addLayer(tooltip);
            assertEquals(before+1, panel.getMouseMotionListeners().length);
            tooltip.mouseMoved(move);
            assertTrue(tooltip.pending());
            tooltip.mouseDragged(move);
            assertFalse(tooltip.pending());
            tooltip.mouseMoved(move);
            tooltip.mouseExited(move);
            assertFalse(tooltip.pending());
            tooltip.mouseMoved(move);
            panel.removeLayer(tooltip);
            assertFalse(tooltip.pending());
            assertEquals(before, panel.getMouseMotionListeners().length);
            panel.addLayer(tooltip);
            tooltip.mouseMoved(move);
            panel.removeNotify();
            assertFalse(tooltip.pending());
            assertEquals(before, panel.getMouseMotionListeners().length);
            panel.addNotify();
            assertEquals(before+1, panel.getMouseMotionListeners().length);
            panel.removeLayers();
            panel.removeNotify();
        });
    }

    @Test void staleWorkerCannotPublishAfterReattachment() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch cancelled = new CountDownLatch(1);
        CountDownLatch delivered = new CountDownLatch(1);
        AtomicBoolean onEdt = new AtomicBoolean();
        List<Integer> results = new ArrayList<>();
        AnalysisLayer layer = new AnalysisLayer() {
            int runs;
            @Override void refresh() {
                int id = ++runs;
                submit(task -> {
                    if (id == 1) {
                        started.countDown();
                        try {
                            delivered.await(5, TimeUnit.SECONDS);
                        } catch (InterruptedException stopped) {
                            cancelled.countDown();
                        }
                    }
                    return () -> {
                        onEdt.set(SwingUtilities.isEventDispatchThread());
                        results.add(id);
                        delivered.countDown();
                    };
                });
            }
            @Override public String getName() { return "test"; }
            @Override public void draw(Graphics2D graphics) {}
        };
        LinkedPanel panel = new LinkedPanel(cs);
        SwingUtilities.invokeAndWait(() -> panel.addLayer(layer));
        assertTrue(started.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            panel.removeLayer(layer);
            panel.addLayer(layer);
        });
        assertTrue(cancelled.await(5, TimeUnit.SECONDS));
        assertTrue(delivered.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(List.of(2), results);
            assertTrue(onEdt.get());
            panel.removeLayers();
        });
    }

    @Test void viewportChangesScheduleOneGoertzelAnalysisOutsidePaint() throws Exception {
        CountDownLatch scheduled = new CountDownLatch(1);
        List<Float> views = new ArrayList<>();
        LinkedPanel panel = new LinkedPanel(cs);
        GeneralizedGoertzelLayer layer = new GeneralizedGoertzelLayer(cs, null, 50) {
            @Override public void calculateFeatures() {
                views.add(cs.getMax(Axis.X));
                scheduled.countDown();
            }
        };
        SwingUtilities.invokeAndWait(() -> {
            panel.addLayer(layer);
            Graphics2D g = new java.awt.image.BufferedImage(100, 100,
                    java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics();
            try {
                for (int i = 1; i <= 5; i++) {
                    cs.setMax(Axis.X, 100 * i);
                    layer.draw(g);
                }
                assertTrue(views.isEmpty());
            } finally {
                g.dispose();
            }
        });
        assertTrue(scheduled.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            panel.removeLayers();
            assertEquals(List.of(500f), views);
        });
    }
}
