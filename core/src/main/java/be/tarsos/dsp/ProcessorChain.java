package be.tarsos.dsp;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Single processing thread. Registration changes take effect at block boundaries. */
final class ProcessorChain implements AutoCloseable {
    private final List<AudioProcessor> processors = new ArrayList<>();
    private final List<AudioProcessor> retired = new ArrayList<>();
    private AudioProcessor[] snapshot;
    private volatile boolean stopped;
    private boolean processing;

    synchronized void add(AudioProcessor processor) {
        if (stopped) throw new IllegalStateException("Processing has finished");
        processors.add(Objects.requireNonNull(processor));
        snapshot = null;
    }

    void remove(AudioProcessor processor) {
        synchronized (this) {
            int index = processors.indexOf(processor);
            if (index < 0) return;
            processor = processors.remove(index);
            snapshot = null;
            if (processing) {
                retired.add(processor);
                return;
            }
        }
        processor.processingFinished();
    }

    boolean isStopped() {
        return stopped;
    }

    void process(AudioEvent event) {
        AudioProcessor[] block;
        synchronized (this) {
            if (stopped) return;
            if (processing) throw new IllegalStateException("Concurrent processing");
            processing = true;
            if (snapshot == null) snapshot = processors.toArray(new AudioProcessor[0]);
            block = snapshot;
        }
        Throwable failure = null;
        try {
            for (AudioProcessor processor : block) {
                if (stopped || !processor.process(event)) break;
            }
        } catch (RuntimeException | Error ex) {
            failure = ex;
            throw ex;
        } finally {
            finishBlock(failure);
        }
    }

    private void finishBlock(Throwable original) {
        AudioProcessor[] pending;
        synchronized (this) {
            processing = false;
            if (original != null) retireAll();
            if (retired.isEmpty()) return;
            pending = drain();
        }
        finish(pending, original);
    }

    private AudioProcessor[] drain() {
        AudioProcessor[] pending = retired.toArray(new AudioProcessor[0]);
        retired.clear();
        return pending;
    }

    private void retireAll() {
        stopped = true;
        retired.addAll(processors);
        processors.clear();
        snapshot = null;
    }

    @Override
    public void close() {
        terminate(null);
    }

    void terminate(Throwable cause) {
        AudioProcessor[] pending;
        synchronized (this) {
            if (stopped) return;
            retireAll();
            if (processing) return;
            pending = drain();
        }
        finish(pending, cause);
    }

    private static void finish(AudioProcessor[] pending, Throwable original) {
        Throwable failure = original;
        for (AudioProcessor processor : pending) {
            try {
                if (failure != null && processor instanceof FailureAwareAudioProcessor)
                    ((FailureAwareAudioProcessor) processor).processingFailed(failure);
                else processor.processingFinished();
            } catch (RuntimeException | Error ex) {
                if (failure == null) failure = ex;
                else if (ex != failure) failure.addSuppressed(ex);
            }
        }
        if (original == null && failure != null) {
            if (failure instanceof Error) throw (Error) failure;
            throw (RuntimeException) failure;
        }
    }
}
