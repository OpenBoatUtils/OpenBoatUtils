package dev.o7moon.openboatutils.sync;

//? >= 26.1 {
/*import dev.o7moon.openboatutils.ISettingContext;
import dev.o7moon.openboatutils.OpenBoatUtils;
import io.github.openboatutils.sync.BoatSync;
import io.github.openboatutils.sync.SyncPredictor;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalInt;

// Client side of openboatutils:sync, the Minecraft end of BoatSync (the Sync module).
// Only does anything while the active context has boat sync on.
public final class BoatSyncClient {
    private BoatSyncClient() {}

    private static final BoatSync SYNC = new BoatSync(BoatSyncClient::send, BoatSyncClient::sendPing);

    private static int getInterval() {
        @Nullable ISettingContext context = OpenBoatUtils.instance.getActiveContext();
        return context == null ? 0 : context.getBoatSyncInterval();
    }

    public static boolean isEnabled() {
        return getInterval() > 0;
    }

    public static float getHalfRttMs() {
        return SYNC.getHalfRttMs();
    }

    private static boolean canSend() {
        return ClientPlayNetworking.canSend(OpenBoatUtils.SYNC_CHANNEL.getId());
    }

    public static boolean isLocalDriver(AbstractBoat boat) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null
                && boat.level().isClientSide()
                && boat.getControllingPassenger() == player
                && boat.isLocalInstanceAuthoritative();
    }

    // BoatSync's send callbacks. send runs on the client thread and the probe thread.

    private static void send(ByteBuffer bytes) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(bytes.remaining()));
        buf.writeBytes(bytes);
        OpenBoatUtils.SYNC_CHANNEL.sendPacketC2S(buf);
    }

    private static void sendPing(long id) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(new ServerboundPingRequestPacket(id));
    }

    // End of every client tick.
    public static void tick(Minecraft minecraft) {
        boolean active = minecraft.getConnection() != null && isEnabled();

        boolean probe = active
                && minecraft.player != null
                && minecraft.player.getVehicle() instanceof AbstractBoat boat
                && isLocalDriver(boat)
                && canSend();

        SYNC.tick(System.nanoTime(), active, probe);
    }

    public static void clear() {
        SYNC.clear();
    }

    // Network thread. Returns true if the pong answered one of our pings (vanilla must not see it).
    public static boolean onPong(long time, long receiveNanos) {
        return SYNC.onPong(time, receiveNanos);
    }

    // End of the driven boat's tick.
    public static void sendState(AbstractBoat boat, float yawRate, float yawAccel, float friction, float ax, float az) {
        Vec3 position = boat.position();
        Vec3 velocity = boat.getDeltaMovement();

        SYNC.sendState(getInterval(), canSend(), System.nanoTime(),
                position.x, position.y, position.z, velocity.x, velocity.y, velocity.z,
                boat.getYRot(), yawRate, yawAccel, friction, ax, az);
    }

    // Client thread, from the Fabric receiver. Packets are dropped while sync is off.
    // receivedNanos is when the packet came off the network, the handler itself waits for a frame.
    public static void receive(ByteBuf data, long receivedNanos) {
        if (!isEnabled()) return;

        ByteBuffer bytes = data.nioBuffer();
        OptionalInt entityId = BoatSync.entityId(bytes);
        if (entityId.isEmpty()) return;

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        if (!(level.getEntity(entityId.getAsInt()) instanceof AbstractBoat boat)) return;

        // the boat's last server-sent position
        Vec3 base = boat.getPositionCodec().getBase();
        SYNC.receive(bytes, receivedNanos, base.x, base.y, base.z);
    }

    // The boats other players drive. The integrated server's boats share entity ids with the client's.
    private static boolean isSyncedRemote(AbstractBoat boat) {
        return boat.level().isClientSide() && isEnabled() && !boat.isLocalInstanceAuthoritative();
    }

    public static boolean hasFreshState(AbstractBoat boat, long nowNanos) {
        return isSyncedRemote(boat) && SYNC.hasFreshState(boat.getId(), nowNanos);
    }

    // Where the remote boat should be shown now, null to leave it to vanilla.
    public static @Nullable SyncPredictor.State predict(AbstractBoat boat) {
        if (!isSyncedRemote(boat)) return null;

        // blocks only, the boat is not moved and other entities are not collided with
        AABB box = boat.getBoundingBox();
        Vec3 at = boat.position();
        return SYNC.predict(boat.getId(), System.nanoTime(), (x, y, z, dx, dy, dz) -> {
            Vec3 moved = Entity.collideBoundingBox((Entity) null, new Vec3(dx, dy, dz), box.move(x - at.x, y - at.y, z - at.z), boat.level(), List.of());
            return new double[]{moved.x, moved.y, moved.z};
        }, at.x, at.y, at.z, boat.getYRot());
    }
}
*///? }
