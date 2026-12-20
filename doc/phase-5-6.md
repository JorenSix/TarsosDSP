# TarsosDSP 2.x implementation plan for phases 5 and 6

Review baseline `840ed08`. Preserve Java 11 for published libraries, existing public signatures, the three production modules, zero external DSP dependencies and explicit mono conversion. Keep the optional benchmarks and JDK 21 Pages build independent. Use small tested commits on one working branch and review the complete diff before merging.

## Phase 5 — Audio I/O and resource management

### 5.1 Isolate deterministic tests

Ten core test/helper files refer to Java Sound, JVM I/O, pipes or downloads. Split synthetic PCM helpers from file fixtures. Keep algorithm assertions in core with in-memory streams wherever possible. Move JVM-specific integration tests and their recordings to jvm. Remove the reverse core test dependency on jvm after migration.

- Default `test` runs offline and headless with warm dependency caches. Check that `:core:test --dry-run` contains no JVM tasks. Preserve all 37 existing automated cases and their numerical assertions.
- Add a tagged `ffmpegTest` task for local media using an installed binary. Run it in CI on Ubuntu using the distribution FFmpeg package. The current installer failed to parse a README in run 50679412015 and succeeded on retry.
- Keep live downloads outside the default suite and preserve `-PrunManual` for hardware tests. Verify the default suite with no FFmpeg executable and no cached binary.

### 5.2 Resolve decoders per stream

`PipedAudioStream` currently constructs a decoder at class initialization. Add `PipedAudioStream(String, PipeDecoder)` and `PipeDecoder.forExecutable(Path)`. Resolve the default lazily on first use. Retain the static setter for future streams. Each stream snapshots its decoder. Use an explicit executable or PATH only.

- Build default commands with individual ProcessBuilder arguments. Share executable selection between decoding, availability checks, binary info and duration. Keep the legacy command-template constructor for trusted custom commands.
- Delegate all `fromPipe` overloads to one implementation. Accept readable files and HTTP(S) URIs consistently. Preserve the existing unlimited-duration sentinel.
- Test independent concurrent decoders, no side effects on class loading, Unicode and spaced paths, query strings, offsets, duration limits and invalid arguments.

### 5.3 Own the subprocess through shutdown

Replace the detached waiter and stderr readers with one owner per decoded stream. Close unused stdin, drain stderr concurrently into a bounded 16 KiB tail and expose stdout through an idempotent closeable stream. At natural EOF wait for the exit status and surface decode failures with their cause. Treat deliberate cancellation separately. Keep media streaming unbounded. Limit probes to 10 seconds and allow two seconds for graceful termination before forcing termination and reaping. Preserve interruption status.

- Fix the duration probe's direct Thread.run call and race with stderr parsing. Preserve -1 for unknown duration. An information-only FFmpeg invocation can exit nonzero even with valid metadata.
- Exercise fake processes for blocked reads, saturated stderr, startup failure, invalid media, repeated close, interruption and timeout. Verify no remaining children or drain threads. Check known PCM frame counts and early cancellation against installed FFmpeg.

### 5.4 Retire automatic downloads

Deprecate FFMPEGDownloader and retain local lookup only. Provide installation instructions and test missing executables. Avoid implicit execution of cached binaries.

### 5.5 Close streams, lines and WAV files reliably

Apply the ownership transfer used in fromFileMono to all factories. Close newly opened resources if construction fails. Close capture and playback lines on setup failure. Preserve the original exception and attach cleanup failures.

### 5.6 Distinguish cancellation and failure

Add optional FailureAwareAudioProcessor. Save on normal completion or an intentional stop. An active processing failure takes priority over a stop request.

- Create unique temporary files in WaveformWriter. Close raw output before reopening, write the completed WAV to a sibling temporary file and replace the destination only on success. Always clean up temporary files.
- Keep WriterProcessor's caller-supplied random-access file contract. Close even on header failure, report failed writes and reject unsupported encodings or sizes before producing invalid headers.
- Test empty files, partial blocks, overlap, header lengths and failure injection. Assert no leaks and unchanged existing destinations on failed JVM exports. Use fake lines for hardware-independent coverage.

## Phase 6 — Modules, Swing and examples

### 6.1 Make published dependencies match the public API

Apply java-library to jvm, expose core via api and declare requires transitive TarsosDSP.core. Consolidate common publishing, toolchain and manifest configuration while preserving coordinates, repositories and classifiers. MFCC is already exported.

- Publish to an isolated local test repository. Compile classpath and JPMS consumers declaring only jvm and using AudioDispatcher. Inspect the generated POM, sources, Javadoc and Java 11 bytecode. Run the existing JDK matrix and Pages build.

### 6.2 Give visualization layers a lifecycle

LinkedPanel currently detaches listeners on removal. Introduce optional managed-layer hooks for attachment, removal and panel disposal. Cancel active work on detachment, use a generation counter to reject stale completions and publish immutable results on the Swing event dispatch thread. Run blocking stream shutdown off that thread. Dispose copied graphics in finally.

- Replace TooltipLayer's per-instance polling thread with a one-shot Swing timer. Restart on movement and stop on exit, drag or detachment.
- Test remove/re-add cycles, duplicate listener prevention, stale completion, cancellation during analysis and timer disposal. Use latches and the EDT queue instead of sleeps.

### 6.3 Stream waveform summaries and respect sample rates

WaveFormLayer reserves 52,920,000 samples and replaces its display on each block. Read 4,096 frames at a time, accumulate min/max pairs per 64 frames, and merge adjacent pairs into progressively coarser levels. Retain partial end buckets. Render visible buckets at the closest resolution to a pixel. Use the actual stream rate for pitch estimation and lag in PitchContourLayer.

- Verify empty files, impulses at block boundaries, partial blocks, 8/44.1/48 kHz streams and generated inputs longer than 20 minutes. Confirm early and late peaks remain visible. Measure memory growth per minute and rendering cost versus visible pixels.

### 6.4 Make the example launcher deterministic

Keep Reflections in 2.x. Skip failed constructors before registration. Reject duplicate names, sort names deterministically, handle empty lists and ambiguous prefixes, and print the correct JAR name. Separate supported examples from experimental demos in the guide.

- Run the Shadow JAR twice with `java -Djava.awt.headless=true -jar examples/build/libs/examples-all.jar list` and compare output. Test broken starters, unknown names, ambiguous prefixes and pitch extraction from generated PCM.

### 6.5 Demo and guide updates

Use one microphone chooser across the five supported capture demos. Keep capture off until Start. Provide an offline music loop and a file chooser for audio compression. Document source builds separately from published 2.5 APIs.

## Sequence and release checks

Start with 5.1. Run 6.1 and 6.4 independently after test isolation. Complete 5.2 before 5.3 and 5.4. Finish 5.3 before implementing UI cancellation in 6.2, then build 6.3. Writer cleanup can proceed independently after 5.1.

Before release run the full build, FFmpeg integration, example smoke tests, consumer compilation and Javadoc link checks. Document observable I/O failures and local FFmpeg installation. Reserve package moves, removal of custom shell commands, general processor flushing and a new multichannel layout for 3.x.
