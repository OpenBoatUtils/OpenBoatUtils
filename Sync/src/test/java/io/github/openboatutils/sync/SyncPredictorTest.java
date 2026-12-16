package io.github.openboatutils.sync;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class SyncPredictorTest {

    // One vanilla boat tick with the given inputs (floatBoat, controlBoat, move without collisions).
    static SyncPredictor.State vanillaTick(SyncPredictor.State s, float friction, float acceleration, float turn) {
        SyncPredictor.State next = new SyncPredictor.State(s);

        next.vx *= friction;
        next.vz *= friction;
        next.yawRate *= friction;

        next.yawRate += turn;
        next.yaw += next.yawRate;

        float ax = (float) (Math.sin(-next.yaw * Math.PI / 180.0) * acceleration);
        float az = (float) (Math.cos(next.yaw * Math.PI / 180.0) * acceleration);
        next.vx += ax;
        next.vz += az;

        next.x += next.vx;
        next.y += next.vy;
        next.z += next.vz;

        next.friction = friction;
        next.yawAccel = turn;
        next.ax = ax;
        next.az = az;
        return next;
    }

    @Test
    void matchesVanillaWhileInputsStayHeld() {
        SyncPredictor.State truth = new SyncPredictor.State();
        truth.yaw = 30f;
        truth.yawRate = 6f;

        // turn, then let go of the turn key and keep only forward held
        truth = vanillaTick(truth, 0.989f, 0.04f, 1f);
        truth = vanillaTick(truth, 0.989f, 0.04f, 0f);
        SyncPredictor.State sent = new SyncPredictor.State(truth);

        for (int ticks = 1; ticks <= 10; ticks++) {
            truth = vanillaTick(truth, 0.989f, 0.04f, 0f);

            SyncPredictor.State predicted = SyncPredictor.predict(sent, ticks * 50.0, null);
            assertEquals(truth.x, predicted.x, 1e-4, "x after " + ticks);
            assertEquals(truth.z, predicted.z, 1e-4, "z after " + ticks);
            assertEquals(truth.yaw, predicted.yaw, 1e-3, "yaw after " + ticks);
            assertEquals(truth.vx, predicted.vx, 1e-5, "vx after " + ticks);
        }
    }

    @Test
    void carriesHeldTurnForward() {
        SyncPredictor.State truth = new SyncPredictor.State();
        truth.yaw = -40f;
        truth = vanillaTick(truth, 0.9f, 0.04f, -1f);
        SyncPredictor.State sent = new SyncPredictor.State(truth);

        for (int ticks = 1; ticks <= 10; ticks++) {
            truth = vanillaTick(truth, 0.9f, 0.04f, -1f);

            SyncPredictor.State predicted = SyncPredictor.predict(sent, ticks * 50.0, null);
            assertEquals(truth.x, predicted.x, 1e-4, "x after " + ticks);
            assertEquals(truth.z, predicted.z, 1e-4, "z after " + ticks);
            assertEquals(truth.yaw, predicted.yaw, 1e-3, "yaw after " + ticks);
        }
    }

    @Test
    void speedIsClamped() {
        SyncPredictor.State sent = new SyncPredictor.State();
        sent.vz = 99;
        sent.az = 10;
        sent.friction = 2f;

        SyncPredictor.State predicted = SyncPredictor.predict(sent, 500.0, null);
        assertEquals(1000.0, predicted.z, 1e-6);
        assertEquals(100.0, predicted.vz, 1e-6);
    }

    @Test
    void rejectsImpossibleStates() {
        SyncPredictor.State ok = new SyncPredictor.State();
        ok.friction = 0.9f;
        assertTrue(ok.isValid());

        List<Consumer<SyncPredictor.State>> breakers = List.of(
                s -> s.x = Double.NaN,
                s -> s.z = Double.POSITIVE_INFINITY,
                s -> s.yaw = Float.NaN,
                s -> s.vx = 101,
                s -> s.vy = -101,
                s -> s.vz = Double.NaN,
                s -> s.ax = 11,
                s -> s.az = Float.NaN,
                s -> s.friction = -0.1f,
                s -> s.friction = 2.1f,
                s -> s.friction = Float.NaN,
                s -> s.yawRate = 1001,
                s -> s.yawAccel = -1001,
                s -> s.yawAccel = Float.POSITIVE_INFINITY,
                s -> s.x = 3.0E7 + 1,
                s -> s.x = -3.0E7 - 1,
                s -> s.z = 3.0E7 + 1,
                s -> s.z = -3.0E7 - 1,
                s -> s.y = 1.0E5 + 1,
                s -> s.y = -1.0E5 - 1
        );
        for (int i = 0; i < breakers.size(); i++) {
            SyncPredictor.State broken = new SyncPredictor.State(ok);
            breakers.get(i).accept(broken);
            assertFalse(broken.isValid(), "case " + i);
        }
    }

    @Test
    void acceptsPositionsAtTheWorldLimits() {
        SyncPredictor.State edge = new SyncPredictor.State();
        edge.friction = 0.9f;
        edge.x = -3.0E7;
        edge.z = 3.0E7;
        edge.y = 1.0E5;
        assertTrue(edge.isValid());
    }

    @Test
    void isNearChecksDistanceInThreeDimensions() {
        SyncPredictor.State state = new SyncPredictor.State();
        state.x = 100;
        state.y = 60;
        state.z = -40;

        assertTrue(state.isNear(100, 60, -40, 128));
        assertTrue(state.isNear(100 + 128, 60, -40, 128));
        assertFalse(state.isNear(100 + 128.5, 60, -40, 128));
        assertFalse(state.isNear(100 + 100, 60 + 100, -40, 128));
    }

    @Test
    void fractionalStepInterpolates() {
        SyncPredictor.State sent = new SyncPredictor.State();
        sent.vz = 1;
        sent.friction = 1f;

        SyncPredictor.State predicted = SyncPredictor.predict(sent, 75.0, null);
        assertEquals(1.5, predicted.z, 1e-9);
    }

    @Test
    void ageIsCapped() {
        SyncPredictor.State sent = new SyncPredictor.State();
        sent.vz = 1;
        sent.friction = 1f;

        assertEquals(10.0, SyncPredictor.predict(sent, 5_000.0, null).z, 1e-9);
        assertEquals(0.0, SyncPredictor.predict(sent, -20.0, null).z, 1e-9);
    }

    @Test
    void wallStopsTheBlockedAxis() {
        SyncPredictor.State sent = new SyncPredictor.State();
        sent.x = 8;
        sent.vx = 1;
        sent.vz = 0.5;
        sent.friction = 1f;

        // wall at x = 10
        SyncPredictor.Collider wall = (x, y, z, dx, dy, dz) -> new double[]{Math.min(dx, 10 - x), dy, dz};

        SyncPredictor.State predicted = SyncPredictor.predict(sent, 200.0, wall);
        assertEquals(10.0, predicted.x, 1e-9);
        assertEquals(0.0, predicted.vx, 1e-9);
        assertEquals(2.0, predicted.z, 1e-9);
        assertEquals(0.5, predicted.vz, 1e-9);
    }
}
