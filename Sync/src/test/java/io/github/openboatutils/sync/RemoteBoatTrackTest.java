package io.github.openboatutils.sync;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class RemoteBoatTrackTest {
    private static final long MS = 1_000_000L;

    // update with the boat displayed at x on the first usable state (later calls ignore it)
    private static SyncPredictor.State update(RemoteBoatTrack track, long now, double displayedX) {
        return track.update(now, 0f, null, displayedX, 0, 0, 0f);
    }

    // Scripted straight run on blue ice, holding forward, seen through a 120 ms delay.
    @Test
    void followsStraightIceRunThroughDelay() {
        long senderOffset = 99_000 * MS;
        long receiverOffset = -12_000 * MS;
        long delay = 120 * MS;
        Random random = new Random(1);

        List<SyncPredictor.State> truth = new ArrayList<>();
        SyncPredictor.State state = new SyncPredictor.State();
        state.friction = 0.989f;
        truth.add(state);
        for (int i = 0; i < 400; i++) {
            state = SyncPredictorTest.vanillaTick(state, 0.989f, 0.04f, 0f);
            truth.add(state);
        }

        RemoteBoatTrack track = new RemoteBoatTrack();
        int nextPacket = 0;
        double worst = 0;

        // receiver ticks at a different phase from the sender
        for (long now = 17 * MS; now < 399 * 50 * MS; now += 50 * MS) {
            while (nextPacket < truth.size()) {
                long send = nextPacket * 50 * MS;
                long receive = send + delay + (long) (random.nextDouble() * 2 * MS);
                if (receive > now) break;
                track.onState(send + senderOffset, receive + receiverOffset, 60f, truth.get(nextPacket));
                nextPacket++;
            }

            SyncPredictor.State shown = track.update(now + receiverOffset, 60f, null, 0, 0, 0, 0f);
            if (now < 1_000 * MS) continue;

            assertNotNull(shown);

            double ticks = now / (50.0 * MS);
            int k = (int) Math.floor(ticks);
            double f = ticks - k;
            double trueZ = truth.get(k).z + f * (truth.get(k + 1).z - truth.get(k).z);

            worst = Math.max(worst, Math.abs(shown.z - trueZ));
        }

        assertTrue(worst < 0.3, "worst error " + worst + " blocks");
    }

    @Test
    void newStateIsBlendedNotSnapped() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        assertEquals(0.0, update(track, 0, 0).x, 1e-9);

        // the next state says the boat is really 0.8 blocks further
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 0.8;
        track.onState(MS, MS, 0f, second);

        assertEquals(0.0, update(track, MS, 0).x, 1e-6);
        assertEquals(0.4, update(track, MS, 0).x, 1e-6);
        assertEquals(0.6, update(track, MS, 0).x, 1e-6);
    }

    @Test
    void hitchPastPredictionCapStillBlends() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.vz = 1;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        // the client hitched, the next tick is 520 ms later, the old state is now past the 500 ms cap,
        // the old trajectory stopped at the cap at z = 10 and the new state says 20.4
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.z = 20;
        track.onState(500 * MS, 500 * MS, 0f, second);

        assertEquals(10.0, update(track, 520 * MS, 0).z, 1e-6);
    }

    @Test
    void oldTrajectoryAdvancesByVelocityAndYawRate() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.vx = 1;
        first.yawRate = 2;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        // a tick later the new state is back at the origin, the old trajectory is one tick further on
        SyncPredictor.State second = new SyncPredictor.State(first);
        track.onState(50 * MS, 50 * MS, 0f, second);

        SyncPredictor.State shown = update(track, 50 * MS, 0);
        assertEquals(1.0, shown.x, 1e-6);
        assertEquals(2.0f, shown.yaw, 1e-4f);
    }

    @Test
    void bigCorrectionIsBlendedNotSnapped() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        // 7 blocks is under the teleport limit of 8 blocks for a stationary boat one tick apart
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 7;
        track.onState(MS, MS, 0f, second);

        assertEquals(0.0, update(track, MS, 0).x, 1e-9);
        assertEquals(3.5, update(track, MS, 0).x, 1e-9);
    }

    @Test
    void teleportSnaps() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 9;
        second.yaw = 170;
        track.onState(50 * MS, 50 * MS, 0f, second);

        SyncPredictor.State shown = update(track, 50 * MS, 0);
        assertEquals(9.0, shown.x, 1e-9);
        assertEquals(170f, shown.yaw, 1e-4f);
    }

    @Test
    void teleportLimitGrowsWithSpeedAndStampGap() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.vx = 2;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        // 10 ticks apart at 2 blocks per tick the limit is 2 * 2 * 10 + 8 = 48, so 40 blocks blends
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 40;
        track.onState(500 * MS, 500 * MS, 0f, second);

        // the old trajectory is at 0 + 2 * 10 = 20 while the new state is at 40
        assertEquals(20.0, update(track, 500 * MS, 0).x, 1e-6);
    }

    @Test
    void oldTrajectoryStoppedByAWallIsNotPushedIntoIt() {
        RemoteBoatTrack track = new RemoteBoatTrack();
        // a wall at x = 5
        SyncPredictor.Collider wall = (x, y, z, dx, dy, dz) -> new double[]{Math.min(dx, 5 - x), dy, dz};

        for (int tick = 0; tick < 3; tick++) {
            SyncPredictor.State state = new SyncPredictor.State();
            state.x = 2 * tick;
            state.vx = 2;
            state.friction = 1f;

            // every state is 150 ms old when it is used, three ticks of travel reach past the wall
            track.onState(tick * 50 * MS, tick * 50 * MS, 150f, state);
            assertEquals(5.0, track.update(tick * 50 * MS, 0f, wall, 5, 0, 0, 0f).x, 1e-6);
        }
    }

    @Test
    void oldTrajectoryReachingAWallBetweenUpdatesStopsAtIt() {
        RemoteBoatTrack track = new RemoteBoatTrack();
        // a wall at x = 5
        SyncPredictor.Collider wall = (x, y, z, dx, dy, dz) -> new double[]{Math.min(dx, 5 - x), dy, dz};

        SyncPredictor.State first = new SyncPredictor.State();
        first.x = 4;
        first.vx = 2;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        assertEquals(4.0, track.update(0, 0f, wall, 4, 0, 0, 0f).x, 1e-6);

        // a tick later the driver has hit the wall and stopped there
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 5;
        second.vx = 0;
        track.onState(50 * MS, 50 * MS, 0f, second);
        assertEquals(5.0, track.update(50 * MS, 0f, wall, 4, 0, 0, 0f).x, 1e-6);
    }

    @Test
    void correctionPastTheBlendLimitIsNotBlended() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.vx = 2;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);

        // the client froze for 900 ms, the old trajectory stopped at the cap (x = 20), the boat is at 80
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 80;
        track.onState(900 * MS, 900 * MS, 0f, second);
        assertEquals(80.0, update(track, 900 * MS, 0).x, 1e-6);
    }

    @Test
    void firstStateStartsFromTheDisplayedPosition() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.x = 5;
        first.yaw = 10;
        first.friction = 1f;
        track.onState(0, 0, 0f, first);

        // vanilla showed the boat at x = 3 and yaw 350, 20 degrees behind across the wrap,
        // the first tick already covers half of that
        SyncPredictor.State shown = track.update(0, 0f, null, 3, 0, 0, 350f);
        assertEquals(4.0, shown.x, 1e-9);
        assertEquals(0.0, shown.yaw, 1e-4);

        // then the difference halves away
        assertEquals(4.5, update(track, 0, 0).x, 1e-9);
        assertEquals(4.75, update(track, 0, 0).x, 1e-9);
    }

    @Test
    void stateAfterAResetStartsFromTheDisplayedPositionAgain() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.friction = 1f;
        track.onState(0, 0, 0f, first);
        update(track, 0, 0);
        assertNull(update(track, 2_000 * MS, 0));

        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 6;
        track.onState(2_000 * MS, 2_000 * MS, 0f, second);

        assertEquals(3.5, update(track, 2_000 * MS, 1).x, 1e-9);
    }

    @Test
    void staleStateFallsBackToVanilla() {
        RemoteBoatTrack track = new RemoteBoatTrack();
        assertNull(update(track, 0, 0));

        track.onState(0, 0, 0f, new SyncPredictor.State());
        assertNotNull(update(track, 900 * MS, 0));
        assertNull(update(track, 1_100 * MS, 0));
        assertFalse(track.hasFreshState(1_100 * MS, 0f));
    }

    @Test
    void newDriverWithLowerClockIsAccepted() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.x = 1;
        first.friction = 1f;
        track.onState(900_000 * MS, 10 * MS, 0f, first);
        assertEquals(1.0, update(track, 10 * MS, 1).x, 1e-9);

        // someone else drives now, their nanoTime is far lower than the old driver's
        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 5;
        track.onState(3_000 * MS, 60 * MS, 0f, second);

        assertEquals(5.0, update(track, 60 * MS, 5).x, 1e-9);
    }

    @Test
    void newDriverWithHigherClockIsAccepted() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State first = new SyncPredictor.State();
        first.x = 1;
        first.friction = 1f;
        track.onState(3_000 * MS, 10 * MS, 0f, first);
        update(track, 10 * MS, 1);

        SyncPredictor.State second = new SyncPredictor.State(first);
        second.x = 5;
        track.onState(900_000 * MS, 60 * MS, 0f, second);

        assertEquals(5.0, update(track, 60 * MS, 5).x, 1e-9);
    }

    @Test
    void veryNegativeAgeIsNotUsable() {
        RemoteBoatTrack track = new RemoteBoatTrack();
        SyncPredictor.State state = new SyncPredictor.State();
        state.friction = 1f;
        track.onState(1_000 * MS, 1_000 * MS, 0f, state);

        assertNotNull(update(track, 1_000 * MS - 200 * MS, 0));
        assertNull(update(track, 1_000 * MS - 300 * MS, 0));
        assertFalse(track.hasFreshState(1_000 * MS - 300 * MS, 0f));
    }

    @Test
    void invalidStateIsDropped() {
        RemoteBoatTrack track = new RemoteBoatTrack();
        SyncPredictor.State state = new SyncPredictor.State();
        state.friction = 1f;
        state.vx = Double.NaN;
        track.onState(0, 0, 0f, state);

        assertNull(update(track, 0, 0));
    }

    @Test
    void olderStateIsIgnored() {
        RemoteBoatTrack track = new RemoteBoatTrack();

        SyncPredictor.State newer = new SyncPredictor.State();
        newer.x = 5;
        newer.friction = 1f;
        track.onState(10 * MS, 20 * MS, 0f, newer);

        SyncPredictor.State older = new SyncPredictor.State(newer);
        older.x = 1;
        track.onState(5 * MS, 21 * MS, 0f, older);

        assertEquals(5.0, update(track, 20 * MS, 5).x, 1e-9);
    }
}
