package io.github.openboatutils.sync;

import io.github.openboatutils.protocol.channels.OBUSyncPacket;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

// Client side of openboatutils:sync without any game code: the wire format, the remote boat tracks,
// the round trip time and the probe thread. The mod gives it plain values and two send callbacks,
// see README.md. All times are System.nanoTime() values.
//
// Threads: everything is for the client thread except onPong (network thread), getHalfRttMs (any
// thread) and the probe thread this class starts itself.
public final class BoatSync {
    // entity id int + packet id short, the least a relayed packet can hold
    public static final int MIN_RELAYED_BYTES = 6;

    private static final long TRACK_TIMEOUT_NANOS = 10_000_000_000L;
    private static final long PING_TIMEOUT_NANOS = 5_000_000_000L;
    private static final int RTT_SAMPLES = 10;
    private static final double MAX_SERVER_DISTANCE = 128.0;
    private static final int MAX_SEND_INTERVAL = 4;

    private final Consumer<ByteBuffer> sendSync;
    private final LongConsumer sendPing;

    // entity id -> track, client thread only
    private final Map<Integer, RemoteBoatTrack> tracks = new HashMap<>();

    // The pong handler (network thread) and the probe thread are the only things off the client thread.
    // ping request time value -> send time (the same value, kept to expire lost pings)
    private final Map<Long, Long> pendingPings = new ConcurrentHashMap<>();
    private final long[] rtts = new long[RTT_SAMPLES];
    private int rttCount = 0;
    private int rttNext = 0;
    private volatile float halfRttMs = 0;

    private volatile boolean probing = false;
    private volatile long probingUpdatedNanos = 0;
    private Thread probeThread;

    private int pingTicks = 0;
    private int sendTicks = 0;

    // sendSync: gets one complete serverbound sync packet (packet id included) in a fresh buffer,
    // position 0, big-endian, and must send it. It runs on the client thread and the probe thread
    // and may throw, a failed probe is dropped.
    // sendPing: sends a ping request carrying this value, client thread.
    public BoatSync(Consumer<ByteBuffer> sendSync, LongConsumer sendPing) {
        this.sendSync = sendSync;
        this.sendPing = sendPing;
    }

    public float getHalfRttMs() {
        return halfRttMs;
    }

    // End of every client tick. active = connected and sync on. probe = the local player drives a
    // boat this client simulates and the server accepts the sync channel.
    public void tick(long nowNanos, boolean active, boolean probe) {
        if (!active) {
            probing = false;
            tracks.clear();
            return;
        }

        if (++pingTicks >= 20) {
            pingTicks = 0;
            pendingPings.values().removeIf(sent -> nowNanos - sent > PING_TIMEOUT_NANOS);
            pendingPings.put(nowNanos, nowNanos);
            sendPing.accept(nowNanos);
        }

        probing = probe;
        probingUpdatedNanos = nowNanos;
        if (probing) ensureProbeThread();

        tracks.values().removeIf(track -> nowNanos - track.getLastReceiveNanos() > TRACK_TIMEOUT_NANOS);
    }

    // Disconnect or join: forget everything.
    public void clear() {
        tracks.clear();
        pendingPings.clear();
        synchronized (rtts) {
            rttCount = 0;
            rttNext = 0;
        }
        halfRttMs = 0;
        probing = false;
        sendTicks = 0;
    }

    // Network thread. Returns true if the pong answered one of our pings (vanilla must not see it).
    public boolean onPong(long id, long nowNanos) {
        Long sent = pendingPings.remove(id);
        if (sent == null) return false;

        synchronized (rtts) {
            rtts[rttNext] = nowNanos - sent;
            rttNext = (rttNext + 1) % RTT_SAMPLES;
            rttCount = Math.min(rttCount + 1, RTT_SAMPLES);

            long min = Long.MAX_VALUE;
            for (int i = 0; i < rttCount; i++) min = Math.min(min, rtts[i]);
            halfRttMs = min / 2_000_000f;
        }

        return true;
    }

    // Sending

    // End of the driven boat's tick. interval = the boat sync setting (a state goes out every
    // min(interval, 4) ticks, nothing for 0 or less).
    public void sendState(int interval, boolean canSend, long nowNanos, double x, double y, double z,
                          double vx, double vy, double vz, float yaw,
                          float yawRate, float yawAccel, float friction, float ax, float az) {
        interval = Math.min(interval, MAX_SEND_INTERVAL);
        if (interval <= 0 || !canSend) return;

        // a state every interval ticks
        if (++sendTicks < interval) return;
        sendTicks = 0;

        ByteBuffer buf = ByteBuffer.allocate(OBUSyncPacket.STATE_LENGTH);
        buf.putShort((short) 0);
        buf.putLong(nowNanos);
        buf.putFloat(halfRttMs);
        buf.putDouble(x);
        buf.putDouble(y);
        buf.putDouble(z);
        buf.putFloat((float) vx);
        buf.putFloat((float) vy);
        buf.putFloat((float) vz);
        buf.putFloat(yaw);
        buf.putFloat(yawRate);
        buf.putFloat(yawAccel);
        buf.putFloat(friction);
        buf.putFloat(ax);
        buf.putFloat(az);
        buf.put((byte) 0);

        buf.flip();
        sendSync.accept(buf);
    }

    private void ensureProbeThread() {
        if (probeThread != null) return;

        probeThread = new Thread(this::probeLoop, "OpenBoatUtils Boat Sync Probe");
        probeThread.setDaemon(true);
        probeThread.start();
    }

    // Probes go out about 8 times a second spread over the tick phase, see SyncAgeEstimator.probeTimeNanos.
    private void probeLoop() {
        long start = System.nanoTime();
        long k = 0;

        while (true) {
            try {
                long wait = start + SyncAgeEstimator.probeTimeNanos(++k) - System.nanoTime();
                if (wait < 0) {
                    // fell behind (stall or suspend), restart the schedule from now
                    start = System.nanoTime();
                    k = 0;
                    continue;
                }
                Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));

                if (!probing || System.nanoTime() - probingUpdatedNanos > 250_000_000L) continue;

                ByteBuffer buf = ByteBuffer.allocate(OBUSyncPacket.PROBE_LENGTH);
                buf.putShort((short) 1);
                buf.putLong(System.nanoTime());
                buf.putFloat(halfRttMs);

                buf.flip();
                sendSync.accept(buf);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                // disconnected between the check and the send, try again later
            }
        }
    }

    // Receiving

    // The entity id a relayed packet is for (its first 4 bytes), empty if there are too few bytes.
    // The mod needs it to find the boat before calling receive.
    public static OptionalInt entityId(ByteBuffer data) {
        if (data.remaining() < MIN_RELAYED_BYTES) return OptionalInt.empty();
        return OptionalInt.of(data.getInt(data.position()));
    }

    // Client thread. data = int vehicle entity id + the sender's serverbound packet, read from its
    // position (big-endian). receivedNanos is when the packet came off the network, the handler itself
    // waits for a frame. serverX/Y/Z = the last position the server sent for that entity, a relayed
    // state can not be far from it.
    public void receive(ByteBuffer data, long receivedNanos, double serverX, double serverY, double serverZ) {
        if (data.remaining() < MIN_RELAYED_BYTES) return;

        int entityId = data.getInt();
        short packetId = data.getShort();
        int remaining = data.remaining();

        if (packetId == 0 && remaining == OBUSyncPacket.STATE_LENGTH - 2) {
            long stamp = data.getLong();
            float senderHalfRtt = data.getFloat();

            SyncPredictor.State state = new SyncPredictor.State();
            state.x = data.getDouble();
            state.y = data.getDouble();
            state.z = data.getDouble();
            state.vx = data.getFloat();
            state.vy = data.getFloat();
            state.vz = data.getFloat();
            state.yaw = data.getFloat();
            state.yawRate = data.getFloat();
            state.yawAccel = data.getFloat();
            state.friction = data.getFloat();
            state.ax = data.getFloat();
            state.az = data.getFloat();
            data.get(); // flags, reserved

            if (!state.isValid()) return;

            if (!state.isNear(serverX, serverY, serverZ, MAX_SERVER_DISTANCE)) return;

            track(entityId).onState(stamp, receivedNanos, senderHalfRtt, state);
        } else if (packetId == 1 && remaining == OBUSyncPacket.PROBE_LENGTH - 2) {
            long stamp = data.getLong();
            float senderHalfRtt = data.getFloat();

            track(entityId).onProbe(stamp, receivedNanos, senderHalfRtt);
        }
    }

    private RemoteBoatTrack track(int entityId) {
        return tracks.computeIfAbsent(entityId, unused -> new RemoteBoatTrack());
    }

    // Predicting

    // Whether the entity has a track whose newest state is recent enough to be shown.
    public boolean hasFreshState(int entityId, long nowNanos) {
        RemoteBoatTrack track = tracks.get(entityId);
        return track != null && track.hasFreshState(nowNanos, halfRttMs);
    }

    // Where the entity's boat should be shown at nowNanos, or null when there is no track or no usable
    // state (leave the boat to vanilla). x/y/z/yaw = where it is shown now. The collider moves a boat
    // through blocks only and may be null.
    public SyncPredictor.State predict(int entityId, long nowNanos, SyncPredictor.Collider collider,
                                       double x, double y, double z, float yaw) {
        RemoteBoatTrack track = tracks.get(entityId);
        if (track == null) return null;
        return track.update(nowNanos, halfRttMs, collider, x, y, z, yaw);
    }
}
