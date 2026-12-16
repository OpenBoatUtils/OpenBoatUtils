# Sync

The boat sync algorithm of OpenBoatUtils as plain Java (package `io.github.openboatutils.sync`).
No Minecraft, Fabric or netty on its classpath. Wire bytes are `java.nio.ByteBuffer`, big-endian.
It depends on `:Protocol` only for `OBUSyncPacket.STATE_LENGTH` and `PROBE_LENGTH`.

The mod keeps only the game side (`BoatSyncClient`, the boat mixin): it reads values from the game,
calls `BoatSync`, and applies what comes back.

## What the mod gives `BoatSync`

Construct one `new BoatSync(sendSync, sendPing)` per client.

- `sendSync(ByteBuffer)`: send one serverbound `openboatutils:sync` packet, packet id included. The
  buffer is fresh, at position 0, and can be kept. It is called from the client thread and the probe
  thread, and may throw (a failed probe is dropped).
- `sendPing(long id)`: send a ping request carrying `id` (client thread).
- `tick(now, active, probe)`: end of every client tick. `active` = connected and sync on. `probe` =
  the player drives a boat this client simulates and the server accepts the channel.
- `sendState(interval, canSend, now, x, y, z, vx, vy, vz, yaw, yawRate, yawAccel, friction, ax, az)`:
  end of the driven boat's tick. It sends every `min(interval, 4)` ticks, nothing for 0.
- `BoatSync.entityId(data)` then `receive(data, receivedNanos, serverX, serverY, serverZ)`: a
  clientbound relayed packet (int entity id + the sender's packet). The server position is the last one
  the server sent for that entity, states farther than 128 blocks from it are dropped.
  `receivedNanos` is the time the packet came off the network, not when the handler ran.
- `onPong(id, now)`: a ping answer. Returns true if it was one of ours (vanilla must not see it).
- `clear()`: on join and disconnect.

## What it gives back

- `predict(entityId, now, collider, x, y, z, yaw)`: where that boat should be shown, or `null` to leave
  it to vanilla. `x, y, z, yaw` is where it is shown now. `collider` moves a boat through blocks (may be `null`).
- `hasFreshState(entityId, now)`: whether the predicted position should replace vanilla interpolation.
- `getHalfRttMs()`: the measured half round trip time.

All times are `System.nanoTime()` values.

## Threads

- Client thread: everything except the two below.
- Network thread: `onPong`. `getHalfRttMs` may be read from any thread.
- Probe thread: started by `tick` the first time `probe` is true, a daemon that runs until the JVM
  exits, so create one instance and keep it. It sends a probe about 8 times a second through
  `sendSync`, and only while `probe` was refreshed within the last 250 ms.

## Tests

```
./gradlew :Sync:test
```

`BoatSyncTest` covers the wire format and the round trip, the rest cover the age estimator, the
predictor and the per boat tracks.
