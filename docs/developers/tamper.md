---
outline: deep
---

# Tamper Verification Packets
### Version <Badge type="tip" text="^0.5.3" />
Plugin Channel Identifier: `openboatutils:tamper` (configuration & play)

::: warning
#### **This page isn't listed in the sidebar.**
If you're seeing this then you're hopefully the target audience, the tamper features aren't meant to be widely known, if you stumble across this please apply some common sense and keep it to yourself.

If you're looking for more details contact @microwavedram on discord
:::

Introduced in `0.5.2`, with first builds signed in `0.5.3` tamper verification is a hurdle to make it more challenging to create hacked / modified versions of openboatutils.

## Implementation
- It's highly recommended to use the `TamperVerifier` in the OpenBoatUtils Protocol module `io.github.openboatutils:protocol:X.X.X` or at least reference it in your own implementation. [(see this)](https://github.com/OpenBoatUtils/OpenBoatUtils/blob/main/Protocol/src/main/java/io/github/openboatutils/protocol/TamperVerifier.java)
- This requires the server to have a collection of known good builds to verify against, the github releases are probably the easiest way to acquire these.
- TamperVerifier's `rotate` function should be called occationally, it caches some byte ranges and reuses them for all players untill that function is called.
- You're only allowed to do one tamper check per join.
- IceStom has an implementation of this which may be useful to reference.
- All official builds get a random keypair generated at build time, the keypair & version is signed by a master key which servers can use to verify builds are authentic.

### The master key:
<a href="/openboatutils.pub.pem" download>Download</a>
```
-----BEGIN PUBLIC KEY-----
MCowBQYDK2VwAyEATNsLSexUIUlG0p/JfOBJLkUoYMQPAzEZQNUfsVePU8Q=
-----END PUBLIC KEY-----
```

## Clientbound
### Challenge
Sends a random 32-byte nonce and a set of jar byte-range descriptors (`8` ranges of `32` bytes each).


| Packet ID | Nonce | Range Count | Ranges (repeated `Range Count` times) |
|-----------|-------|-------------|---------------------------------------|
| 0 (`short`) | `byte[32]` | `1` (`byte`, `max 8`) | `offset` (`int`), `length` (`short`, `RANGE_LENGTH = 32`) |

---

## Serverbound
### Proof Response
Client reply to a `Challenge` packet.

| Packet ID | Version | Public Key | Certificate | Signature |
|-----------|---------|------------|-------------|-----------|
| 0 (`short`) | `varint-prefixed bytes` | `varint-prefixed bytes` (Ed25519 X.509) | `varint-prefixed bytes` (Base64-decoded in jar identity) | `varint-prefixed bytes` (Ed25519) |
