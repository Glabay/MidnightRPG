package dev.midnightcoder.server.session;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * How the server is coping: packets in and out, counted from any thread, and how long the game's updates take, timed
 * on the game thread. Every {@link #REPORT_NANOS} it gives a report and starts counting again.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerStats {
    /** An update slower than this is warned of: at 60 a second, each has about 17 ms. */
    static final long SLOW_NANOS = TimeUnit.MILLISECONDS.toNanos(100);
    static final long REPORT_NANOS = TimeUnit.MINUTES.toNanos(1);

    /** How a reporting period went. */
    record Report(
        long updates,
        double averageMillis,
        double slowestMillis,
        double packetsInPerSecond,
        double packetsOutPerSecond
    ) {}

    private final LongAdder packetsIn = new LongAdder();
    private final LongAdder packetsOut = new LongAdder();
    private boolean started;
    private long periodStart;
    private long updates;
    private long totalNanos;
    private long slowestNanos;

    public void packetIn() {
        packetsIn.increment();
    }

    public void packetOut() {
        packetsOut.increment();
    }

    /**
     * Counts an update that ran from {@code startNanos} to {@code endNanos}.
     *
     * @return the report for the period that update ended, if it ended one
     */
    Optional<Report> updated(long startNanos, long endNanos) {
        if (! started) {
            started = true;
            periodStart = startNanos;
        }
        var took = endNanos - startNanos;
        updates++;
        totalNanos += took;
        slowestNanos = Math.max(slowestNanos, took);
        var period = endNanos - periodStart;
        if (period < REPORT_NANOS) {
            return Optional.empty();
        }
        var seconds = period / 1e9;
        var report = new Report(
            updates, millis(totalNanos) / updates, millis(slowestNanos), packetsIn.sumThenReset() / seconds,
                                packetsOut.sumThenReset() / seconds
        );
        periodStart = endNanos;
        updates = 0;
        totalNanos = 0;
        slowestNanos = 0;
        return Optional.of(report);
    }

    static boolean slow(long startNanos, long endNanos) {
        return endNanos - startNanos > SLOW_NANOS;
    }

    private static double millis(long nanos) {
        return nanos / 1e6;
    }
}
