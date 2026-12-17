package io.github.openboatutils.sync;

import io.github.openboatutils.protocol.channels.OBUSyncPacket;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BoatSyncTest {
    private static final long MS = 1_000_000L;
    private static final int BOAT = 77;

    private final List<ByteBuffer> sent = Collections.synchronizedList(new ArrayList<>());
    private final List<Long> pings = new ArrayList<>();
    private final BoatSync sync = new BoatSync(sent::add, pings::add);

    private void sendState(BoatSync from, long now) {
        from.sendState(1, true, now, 100.5, 64.0, -20.25, 0.5, -0.25, 0.125, 90f, 1.5f, 0.25f, 0.75f, 0.0625f, -0.03125f);
    }

    // what the server relays: the sender's vehicle entity id, then the packet unchanged
    private static ByteBuffer relayed(int entityId, ByteBuffer packet) {
        ByteBuffer out = ByteBuffer.allocate(4 + packet.remaining());
        out.putInt(entityId).put(packet.duplicate()).flip();
        return out;
    }

    @Test
    void stateIsEncodedBigEndianInTheProtocolLayout() {
        sync.sendState(1, true, 123_456_789L, 100.5, 64.0, -20.25, 0.5, -0.25, 0.125, 90f, 1.5f, 0.25f, 0.75f, 0.0625f, -0.03125f);

        assertEquals(1, sent.size());
        ByteBuffer buf = sent.get(0);
        assertEquals(0, buf.position());
        assertEquals(OBUSyncPacket.STATE_LENGTH, buf.remaining());

        assertEquals(0, buf.getShort(0));
        assertEquals(123_456_789L, buf.getLong(2));
        assertEquals(0f, buf.getFloat(10));
        assertEquals(100.5, buf.getDouble(14));
        assertEquals(64.0, buf.getDouble(22));
        assertEquals(-20.25, buf.getDouble(30));
        assertEquals(0.5f, buf.getFloat(38));
        assertEquals(-0.25f, buf.getFloat(42));
        assertEquals(0.125f, buf.getFloat(46));
        assertEquals(90f, buf.getFloat(50));
        assertEquals(1.5f, buf.getFloat(54));
        assertEquals(0.25f, buf.getFloat(58));
        assertEquals(0.75f, buf.getFloat(62));
        assertEquals(0.0625f, buf.getFloat(66));
        assertEquals(-0.03125f, buf.getFloat(70));
        assertEquals(0, buf.get(74));
    }

    @Test
    void stateRoundTripsThroughReceiveAndPredict() {
        BoatSync receiver = new BoatSync(b -> {}, id -> {});
        sendState(sync, 5_000 * MS);

        // arrives 30 ms later on a clock that is 1000 s ahead
        long received = 1_005_030 * MS;
        receiver.receive(relayed(BOAT, sent.get(0)), received, 100, 64, -20);

        assertTrue(receiver.hasFreshState(BOAT, received));
        assertFalse(receiver.hasFreshState(BOAT + 1, received));

        SyncPredictor.State shown = receiver.predict(BOAT, received, null, 100.5, 64.0, -20.25, 90f);
        assertNotNull(shown);
        assertEquals(100.5, shown.x);
        assertEquals(64.0, shown.y);
        assertEquals(-20.25, shown.z);
        assertEquals(0.5, shown.vx);
        assertEquals(-0.25, shown.vy);
        assertEquals(0.125, shown.vz);
        assertEquals(90f, shown.yaw);
        assertEquals(1.5f, shown.yawRate);
        assertEquals(0.25f, shown.yawAccel);
        assertEquals(0.75f, shown.friction);
        assertEquals(0.0625f, shown.ax);
        assertEquals(-0.03125f, shown.az);
    }

    @Test
    void predictionMovesTheBoatAsTheStateAges() {
        BoatSync receiver = new BoatSync(b -> {}, id -> {});
        sync.sendState(1, true, 0, 0, 0, 0, 1.0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
        receiver.receive(relayed(BOAT, sent.get(0)), 0, 0, 0, 0);

        SyncPredictor.State shown = receiver.predict(BOAT, 100 * MS, null, 0, 0, 0, 0f);
        assertNotNull(shown);
        // 2 ticks at 1 block per tick, the displayed position is the start so half of the jump is blended in
        assertEquals(2.0 * 0.5, shown.x, 1e-9);
    }

    @Test
    void sendsEveryIntervalTicksCappedAtFour() {
        for (int i = 0; i < 8; i++) sync.sendState(2, true, i, 0, 0, 0, 0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
        assertEquals(4, sent.size());

        sent.clear();
        for (int i = 0; i < 8; i++) sync.sendState(100, true, i, 0, 0, 0, 0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
        assertEquals(2, sent.size());
    }

    @Test
    void sendsNothingWhenOffOrChannelMissing() {
        for (int i = 0; i < 8; i++) {
            sync.sendState(0, true, i, 0, 0, 0, 0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
            sync.sendState(-1, true, i, 0, 0, 0, 0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
            sync.sendState(1, false, i, 0, 0, 0, 0, 0, 0, 0f, 0f, 0f, 1f, 0f, 0f);
        }
        assertTrue(sent.isEmpty());
    }

    @Test
    void probeIsEncodedAndSentWhileProbing() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (sent.isEmpty() && System.nanoTime() < deadline) {
            sync.tick(System.nanoTime(), true, true);
            Thread.sleep(10);
        }
        assertFalse(sent.isEmpty(), "no probe went out");

        ByteBuffer buf = sent.get(0);
        assertEquals(OBUSyncPacket.PROBE_LENGTH, buf.remaining());
        assertEquals(1, buf.getShort(0));
        assertTrue(buf.getLong(2) != 0);
        assertEquals(0f, buf.getFloat(10));

        // a probe is a valid relayed packet, it only feeds the clock estimate
        BoatSync receiver = new BoatSync(b -> {}, id -> {});
        receiver.receive(relayed(BOAT, buf), buf.getLong(2) + 10 * MS, 0, 0, 0);
        assertFalse(receiver.hasFreshState(BOAT, buf.getLong(2) + 10 * MS));
        assertNull(receiver.predict(BOAT, buf.getLong(2) + 10 * MS, null, 0, 0, 0, 0f));
    }

    @Test
    void noProbesWhileNotProbing() throws Exception {
        long end = System.nanoTime() + 600 * MS;
        while (System.nanoTime() < end) {
            sync.tick(System.nanoTime(), true, false);
            Thread.sleep(10);
        }
        assertTrue(sent.isEmpty());
    }

    @Test
    void dropsPacketsThatAreNotValid() {
        sendState(sync, 0);
        ByteBuffer good = sent.get(0);

        BoatSync receiver = new BoatSync(b -> {}, id -> {});

        // too short for the header, wrong length, unknown packet id
        receiver.receive(ByteBuffer.allocate(5), 0, 0, 0, 0);
        ByteBuffer truncated = relayed(BOAT, good);
        truncated.limit(truncated.limit() - 1);
        receiver.receive(truncated, 0, 100, 64, -20);
        ByteBuffer unknown = relayed(BOAT, good);
        unknown.putShort(4, (short) 9);
        receiver.receive(unknown, 0, 100, 64, -20);
        assertFalse(receiver.hasFreshState(BOAT, 0));

        // farther than 128 blocks from where the server last put the boat
        receiver.receive(relayed(BOAT, good), 0, 100 + 129, 64, -20);
        assertFalse(receiver.hasFreshState(BOAT, 0));

        // a state no well behaved client could send
        ByteBuffer nan = relayed(BOAT, good);
        nan.putDouble(4 + 14, Double.NaN);
        receiver.receive(nan, 0, 100, 64, -20);
        assertFalse(receiver.hasFreshState(BOAT, 0));

        // and the untouched one still goes through
        receiver.receive(relayed(BOAT, good), 0, 100, 64, -20);
        assertTrue(receiver.hasFreshState(BOAT, 0));
    }

    @Test
    void receiveReadsFromThePositionOfTheBuffer() {
        sendState(sync, 0);
        ByteBuffer padded = ByteBuffer.allocate(3 + 4 + OBUSyncPacket.STATE_LENGTH);
        padded.position(3).put(relayed(BOAT, sent.get(0))).position(3);

        assertEquals(BOAT, BoatSync.entityId(padded).getAsInt());

        BoatSync receiver = new BoatSync(b -> {}, id -> {});
        receiver.receive(padded, 0, 100, 64, -20);
        assertTrue(receiver.hasFreshState(BOAT, 0));
        assertTrue(BoatSync.entityId(ByteBuffer.allocate(5)).isEmpty());
    }

    @Test
    void pingsEveryTwentyTicksAndTheRoundTripIsTheWindowMinimum() {
        for (int i = 0; i < 19; i++) sync.tick(i * 50 * MS, true, false);
        assertTrue(pings.isEmpty());
        sync.tick(19 * 50 * MS, true, false);
        assertEquals(List.of(19 * 50 * MS), pings);

        long first = pings.get(0);
        assertFalse(sync.onPong(first + 1, first + 100 * MS), "not our ping");
        assertEquals(0f, sync.getHalfRttMs());

        assertTrue(sync.onPong(first, first + 80 * MS));
        assertEquals(40f, sync.getHalfRttMs());
        assertFalse(sync.onPong(first, first + 90 * MS), "answered once");

        // a slower one does not raise the minimum, a faster one lowers it
        for (int i = 0; i < 20; i++) sync.tick((1000 + i * 50) * MS, true, false);
        long second = pings.get(1);
        assertTrue(sync.onPong(second, second + 120 * MS));
        assertEquals(40f, sync.getHalfRttMs());

        for (int i = 0; i < 20; i++) sync.tick((3000 + i * 50) * MS, true, false);
        long third = pings.get(2);
        assertTrue(sync.onPong(third, third + 20 * MS));
        assertEquals(10f, sync.getHalfRttMs());
    }

    @Test
    void lostPingsExpireAndInactiveTicksDoNotPing() {
        for (int i = 0; i < 40; i++) sync.tick(i * 50 * MS, false, false);
        assertTrue(pings.isEmpty());

        for (int i = 0; i < 20; i++) sync.tick(i * 50 * MS, true, false);
        long lost = pings.get(0);
        // 5 s later the next ping removes the lost one
        for (int i = 0; i < 20; i++) sync.tick(lost + 6_000 * MS + i * 50 * MS, true, false);
        assertFalse(sync.onPong(lost, lost + 6_000 * MS));
    }

    @Test
    void halfRttGoesIntoSentPackets() {
        for (int i = 0; i < 20; i++) sync.tick(i * 50 * MS, true, false);
        sync.onPong(pings.get(0), pings.get(0) + 60 * MS);

        sendState(sync, 0);
        assertEquals(30f, sent.get(0).getFloat(10));
    }

    @Test
    void tracksTimeOutAfterTenSecondsAndClearForgetsEverything() {
        BoatSync receiver = new BoatSync(b -> {}, id -> {});
        sendState(sync, 0);
        receiver.receive(relayed(BOAT, sent.get(0)), 0, 100, 64, -20);
        assertTrue(receiver.hasFreshState(BOAT, 0));

        receiver.tick(9_000 * MS, true, false);
        assertNotNull(receiver.predict(BOAT, 100 * MS, null, 0, 0, 0, 0f));
        receiver.tick(10_001 * MS, true, false);
        assertFalse(receiver.hasFreshState(BOAT, 0));
        assertNull(receiver.predict(BOAT, 0, null, 0, 0, 0, 0f));

        receiver.receive(relayed(BOAT, sent.get(0)), 0, 100, 64, -20);
        receiver.tick(0, false, false);
        assertFalse(receiver.hasFreshState(BOAT, 0));

        List<Long> receiverPings = new ArrayList<>();
        BoatSync pinging = new BoatSync(b -> {}, receiverPings::add);
        pinging.receive(relayed(BOAT, sent.get(0)), 0, 100, 64, -20);
        for (int i = 0; i < 20; i++) pinging.tick(i * 50 * MS, true, false);
        assertTrue(pinging.onPong(receiverPings.get(0), receiverPings.get(0) + 40 * MS));
        assertEquals(20f, pinging.getHalfRttMs());

        pinging.clear();
        assertFalse(pinging.hasFreshState(BOAT, 0));
        assertEquals(0f, pinging.getHalfRttMs());
        assertFalse(pinging.onPong(receiverPings.get(0), receiverPings.get(0) + 40 * MS));
    }

    @Test
    void aFailingSendDoesNotKillTheProbeThread() throws Exception {
        List<Long> attempts = Collections.synchronizedList(new ArrayList<>());
        BoatSync failing = new BoatSync(b -> {
            attempts.add(System.nanoTime());
            throw new IllegalStateException("disconnected");
        }, id -> {});

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (attempts.size() < 2 && System.nanoTime() < deadline) {
            failing.tick(System.nanoTime(), true, true);
            Thread.sleep(10);
        }
        assertTrue(attempts.size() >= 2, "probe thread stopped after a failed send");
    }
}
