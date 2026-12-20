package be.tarsos.dsp.ui.layers;

import be.tarsos.dsp.ui.LinkedPanel;

/**
 * An optional lifecycle for layers that own background work or timers.
 * Panels call these methods on the Swing event thread. A detached layer
 * can be attached again when a panel is redisplayed.
 */
public interface ManagedLayer extends Layer {
    /** Start work for the given panel. */
    void attach(LinkedPanel panel);

    /** Cancel work and release references to the panel without blocking. */
    void detach();
}
