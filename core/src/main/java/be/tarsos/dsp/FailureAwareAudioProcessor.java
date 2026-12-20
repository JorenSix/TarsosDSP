package be.tarsos.dsp;

/**
 * An optional processor that distinguishes an aborted pipeline from normal completion.
 * A registration receives either {@link #processingFinished()} on EOF, removal or
 * deliberate stop, or {@link #processingFailed(Throwable)} on failure. Both callbacks
 * must release resources. A failure during an active block takes precedence over stop.
 */
public interface FailureAwareAudioProcessor extends AudioProcessor {
    /** Release resources without committing partial output.
     * @param cause the original processing or input failure
     */
    void processingFailed(Throwable cause);
}
