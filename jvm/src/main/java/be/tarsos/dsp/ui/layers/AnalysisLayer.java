package be.tarsos.dsp.ui.layers;

import be.tarsos.dsp.AudioDispatcher;
import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;
import be.tarsos.dsp.ui.LinkedPanel;

import javax.sound.sampled.UnsupportedAudioFileException;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** One current analysis per layer. Mutable accumulators stay on the worker
 * until ownership of the completed result transfers to the EDT. */
abstract class AnalysisLayer implements ManagedLayer {
    private static final Logger LOG = Logger.getLogger(AnalysisLayer.class.getName());
    private LinkedPanel owner;
    private Job job;
    private volatile long generation;

    @Override public final void attach(LinkedPanel panel) {
        owner = panel;
        refresh();
    }

    @Override public void detach() {
        owner = null;
        cancelAnalysis();
    }

    abstract void refresh();

    final void cancelAnalysis() {
        generation++;
        if (job != null) {
            job.abort();
            job = null;
        }
    }

    @FunctionalInterface
    interface Analysis {
        /** Return the short, EDT-only publication step. */
        Runnable compute(Job task) throws Exception;
    }

    final void submit(Analysis analysis) {
        if (!SwingUtilities.isEventDispatchThread()) {
            long requested = generation;
            SwingUtilities.invokeLater(() -> {
                if (requested == generation) submit(analysis);
            });
            return;
        }
        cancelAnalysis();
        job = new Job(analysis, generation);
        job.execute();
    }

    final class Job extends SwingWorker<Runnable, Void> {
        private final Analysis analysis;
        private final long version;
        private volatile AudioDispatcher dispatcher;

        Job(Analysis analysis, long version) {
            this.analysis = analysis;
            this.version = version;
        }

        AudioDispatcher open(File file, int frames, int overlap) throws Exception {
            dispatcher = AudioDispatcherFactory.fromFileMono(file, frames, overlap);
            if (isCancelled()) throw new InterruptedException();
            return dispatcher;
        }

        // Preserve the scalogram's original support for URLs and compressed media.
        AudioDispatcher openMedia(String source, int frames) throws Exception {
            File file = new File(source);
            if (file.isFile()) {
                try {
                    return open(file, frames, 0);
                } catch (UnsupportedAudioFileException unsupported) {
                    // Fall through to the configured pipe decoder.
                }
            }
            if (isCancelled()) throw new InterruptedException();
            dispatcher = AudioDispatcherFactory.fromPipe(source, 44100, frames, 0);
            if (isCancelled()) throw new InterruptedException();
            return dispatcher;
        }

        void abort() {
            cancel(true);
            AudioDispatcher active = dispatcher;
            // Closing a blocked read can itself block. Keep it off the EDT and
            // independent of SwingWorker's potentially saturated worker pool.
            if (active != null && !active.isStopped()) {
                CompletableFuture.runAsync(active::stop).exceptionally(ex -> {
                    LOG.log(Level.WARNING, "Cannot close analysis stream", ex);
                    return null;
                });
            }
        }

        @Override protected Runnable doInBackground() throws Exception {
            try {
                return analysis.compute(this);
            } finally {
                if (dispatcher != null) dispatcher.stop();
            }
        }

        @Override protected void done() {
            if (version != generation || isCancelled()) return;
            job = null;
            try {
                get().run();
                if (owner != null) owner.repaint();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException ex) {
                LOG.log(Level.WARNING, "Cannot analyze " + getName(), ex.getCause());
            }
        }
    }
}
