package io.github.openboatutils.sync;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SyncAgeEstimatorTest {
    private static final long MS = 1_000_000L;

    // sender clock = true time + offset, receiver clock = true time + offset
    private static final long SENDER_OFFSET = 7_123_456_789L;
    private static final long RECEIVER_OFFSET = -3_987_654_321L;

    private static final long UP = 20 * MS;
    private static final long DOWN = 15 * MS;
    private static final long JITTER = 3 * MS;
    private static final long TICK = 50 * MS;
    private static final long SENDER_PHASE = 13 * MS;
    // STATE packets reach the server 20 ms (+ jitter) after the sender's tick, 30 ms before a server tick
    private static final long SERVER_PHASE = SENDER_PHASE + UP + 30 * MS;

    // the probe thread's sleep is not exact
    private static final long SLEEP_ERROR = 2 * MS;

    // arrive: when the packet reaches the receiving client, recorded: the receive time the estimator gets
    private record Packet(boolean state, long trueSend, long arrive, long handled, long recorded) {}

    private static long nextServerTick(long t) {
        long k = Math.floorDiv(t - SERVER_PHASE + TICK - 1, TICK);
        return SERVER_PHASE + k * TICK;
    }

    // A relay that holds everything until the next server tick, the worst case probes are there for.
    // clientHold: the receiving client only handles packets once per frame, so the receive time it
    // records is up to that much late when holdInStamp is set.
    static List<Packet> simulate(boolean probes, long clientHold, boolean holdInStamp, long durationNanos, long seed) {
        Random random = new Random(seed);
        List<Packet> packets = new ArrayList<>();

        for (long send = SENDER_PHASE; send < durationNanos; send += TICK) {
            packets.add(deliver(true, send, clientHold, holdInStamp, random));
        }

        if (probes) {
            long start = (long) (random.nextDouble() * TICK);
            for (long k = 0; ; k++) {
                long send = start + SyncAgeEstimator.probeTimeNanos(k) + (long) (random.nextDouble() * SLEEP_ERROR);
                if (send >= durationNanos) break;
                packets.add(deliver(false, send, clientHold, holdInStamp, random));
            }
        }

        packets.sort((a, b) -> Long.compare(a.recorded, b.recorded));
        return packets;
    }

    private static Packet deliver(boolean state, long send, long clientHold, boolean holdInStamp, Random random) {
        long atServer = send + UP + (long) (random.nextDouble() * JITTER);
        long relayed = nextServerTick(atServer);
        long arrive = relayed + DOWN + (long) (random.nextDouble() * JITTER);
        long handled = arrive + (long) (random.nextDouble() * clientHold);
        return new Packet(state, send, arrive, handled, holdInStamp ? handled : arrive);
    }

    static double worstErrorMs(boolean probes, long clientHold, boolean holdInStamp, long seed) {
        long duration = 15_000 * MS;
        List<Packet> packets = simulate(probes, clientHold, holdInStamp, duration, seed);
        SyncAgeEstimator estimator = new SyncAgeEstimator();
        Random random = new Random(seed * 31 + 7);

        float senderHalfRtt = UP / (float) MS;
        float myHalfRtt = DOWN / (float) MS;

        double worst = 0;
        for (Packet packet : packets) {
            long stamp = packet.trueSend + SENDER_OFFSET;
            estimator.addSample(stamp, packet.recorded + RECEIVER_OFFSET, senderHalfRtt);

            if (!packet.state || packet.arrive < 11_000 * MS) continue;

            long trueNow = packet.handled + (long) (random.nextDouble() * TICK);
            long estimated = estimator.ageNanos(stamp, trueNow + RECEIVER_OFFSET, myHalfRtt);
            long actual = trueNow - packet.trueSend;

            worst = Math.max(worst, Math.abs(estimated - actual) / (double) MS);
        }
        return worst;
    }

    // worst age error of each of 200 runs, sorted
    static double[] worstErrorsMs(boolean probes, long clientHold, boolean holdInStamp) {
        double[] worst = new double[200];
        for (int seed = 0; seed < worst.length; seed++) {
            worst[seed] = worstErrorMs(probes, clientHold, holdInStamp, seed + 1);
        }
        Arrays.sort(worst);
        return worst;
    }

    private static double p95(double[] sorted) {
        return sorted[(int) (sorted.length * 0.95)];
    }

    @Test
    void recoversPhaseLockedHoldWithProbes() {
        double[] worst = worstErrorsMs(true, 0, false);
        assertTrue(p95(worst) < 5.0, "95th percentile age error " + p95(worst) + " ms");
        assertTrue(worst[worst.length - 1] < 7.0, "max age error " + worst[worst.length - 1] + " ms");
    }

    @Test
    void recoversPhaseLockedHoldWithClientFrameHold() {
        // server tick hold plus a random 0 to 16 ms wait for the receiving client's next frame,
        // the receive time is taken when the payload is decoded so the wait does not enter it
        double[] worst = worstErrorsMs(true, 16 * MS, false);
        assertTrue(p95(worst) < 5.0, "95th percentile age error " + p95(worst) + " ms");
        assertTrue(worst[worst.length - 1] < 7.0, "max age error " + worst[worst.length - 1] + " ms");
    }

    @Test
    void frameHoldInTheReceiveTimeIsNotRecovered() {
        // documents why the receive time is not taken in the client thread handler
        double[] worst = worstErrorsMs(true, 16 * MS, true);
        assertTrue(p95(worst) > 5.0, "95th percentile age error " + p95(worst) + " ms");
    }

    @Test
    void stateAloneHidesPhaseLockedHold() {
        // documents why probes exist: every STATE carries the same 30 ms hold, so the minimum absorbs it
        double worst = worstErrorMs(false, 0, false, 1);
        assertTrue(worst > 20.0, "worst age error " + worst + " ms");
    }

    @Test
    void oldMinimumLeavesTheWindow() {
        SyncAgeEstimator estimator = new SyncAgeEstimator(1_000 * MS);
        estimator.addSample(0, 10 * MS, 0);
        assertEquals(10 * MS, estimator.getBaseNanos());

        estimator.addSample(500 * MS, 540 * MS, 0);
        assertEquals(10 * MS, estimator.getBaseNanos());

        estimator.addSample(1_500 * MS, 1_530 * MS, 0);
        assertEquals(30 * MS, estimator.getBaseNanos());
    }

    @Test
    void addsBothHalfRoundTrips() {
        SyncAgeEstimator estimator = new SyncAgeEstimator();
        estimator.addSample(1_000 * MS, 5_000 * MS, 25f);

        // received the moment it went out through the fastest path seen: age = 25 + 10 ms
        assertEquals(35 * MS, estimator.ageNanos(1_000 * MS, 5_000 * MS, 10f));
        assertEquals(85 * MS, estimator.ageNanos(1_000 * MS, 5_050 * MS, 10f));
    }

    @Test
    void clockJumpBackResetsBase() {
        SyncAgeEstimator estimator = new SyncAgeEstimator();
        assertFalse(estimator.addSample(0, 10 * MS, 0));
        // a new driver whose clock is far ahead: d drops by much more than 2 s
        assertTrue(estimator.addSample(1_000_000 * MS, 20 * MS, 0));
        assertEquals(20 * MS - 1_000_000 * MS, estimator.getBaseNanos());
    }

    @Test
    void clockJumpForwardResetsBase() {
        SyncAgeEstimator estimator = new SyncAgeEstimator();
        assertFalse(estimator.addSample(1_000_000 * MS, 10 * MS, 0));
        // sender restarted, its clock is now far behind: d rises by much more than 2 s
        assertTrue(estimator.addSample(5 * MS, 20 * MS, 0));
        assertEquals(15 * MS, estimator.getBaseNanos());
    }

    @Test
    void ordinaryDelayIsNotADiscontinuity() {
        SyncAgeEstimator estimator = new SyncAgeEstimator();
        estimator.addSample(0, 10 * MS, 0);
        assertFalse(estimator.addSample(100 * MS, 1_500 * MS, 0));
        assertEquals(10 * MS, estimator.getBaseNanos());
    }
}
