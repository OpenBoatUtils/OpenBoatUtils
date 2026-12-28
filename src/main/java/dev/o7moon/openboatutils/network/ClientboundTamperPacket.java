package dev.o7moon.openboatutils.network;

import dev.o7moon.openboatutils.OpenBoatUtils;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.*;

/**
 * Identifies official builds to servers on openboatutils:tamper.
 * Forks and local development are welcome, but bypassing this to pass a
 * modified client off as official is not permitted.
 */
public enum ClientboundTamperPacket {
    CHALLENGE;

    private static final int NONCE_BYTES = 32;
    private static final int MAX_RANGES = 32;
    private static final int MAX_TOTAL_BYTES = 4096;

    private static boolean answered; // one challenge per connection

    public static void reset() {
        answered = false;
    }

    public static void handlePacket(FriendlyByteBuf buf, boolean configuration) {
        try {
            short packetID = buf.readShort();

            ClientboundTamperPacket[] packets = ClientboundTamperPacket.values();

            if (packetID < 0 || packetID >= packets.length) return;

            switch (packets[packetID]) {
                case CHALLENGE -> handleChallenge(buf, configuration);
            }
        } catch (Exception e) {
            OpenBoatUtils.LOG.error("Error when handling clientbound openboatutils tamper packet: {}", e.toString());
        }
    }

    private static void handleChallenge(FriendlyByteBuf buf, boolean configuration) throws Exception {
        //? >1.21.6 {
        /*UUID player = Minecraft.getInstance().getGameProfile().id();
        *///? } else {
        UUID player = Minecraft.getInstance().getGameProfile().getId();
        //? }

        Properties identity = loadIdentity();
        Path jar = findJar();
        if (identity == null || jar == null) return;

        byte[] nonce = new byte[NONCE_BYTES];
        buf.readBytes(nonce);

        int count = buf.readUnsignedByte();
        if (count < 1 || count > MAX_RANGES) throw new IllegalArgumentException("Bad range count");

        int[] offsets = new int[count];
        int[] lengths = new int[count];
        int total = 0;
        for (int i = 0; i < count; i++) {
            offsets[i] = buf.readInt();
            lengths[i] = buf.readUnsignedShort();
            total += lengths[i];
            if (lengths[i] == 0 || total > MAX_TOTAL_BYTES) {
                throw new IllegalArgumentException("Bad range length");
            }
        }
        answered = true;

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream message = new DataOutputStream(bytes);
        message.writeUTF("openboatutils-proof-v1");
        message.write(nonce);
        message.writeLong(player.getMostSignificantBits());
        message.writeLong(player.getLeastSignificantBits());
        message.write(hashRanges(jar, offsets, lengths));

        PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(
                new PKCS8EncodedKeySpec(Base64.getDecoder().decode(identity.getProperty("private"))));
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(key);
        signer.update(bytes.toByteArray());

        Base64.Decoder base64 = Base64.getDecoder();
        FriendlyByteBuf packet = PacketByteBufs.create();
        packet.writeShort(ServerboundTamperPacket.RESPONSE.ordinal());
        packet.writeUtf(identity.getProperty("version"));
        packet.writeByteArray(base64.decode(identity.getProperty("public")));
        packet.writeByteArray(base64.decode(identity.getProperty("cert")));
        packet.writeByteArray(signer.sign());

        if (configuration) {
            OpenBoatUtils.TAMPER_CONFIGURATION_CHANNEL.sendPacketC2S(packet);
        } else {
            OpenBoatUtils.TAMPER_CHANNEL.sendPacketC2S(packet);
        }
    }

    static byte[] hashRanges(Path jar, int[] offsets, int[] lengths) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (RandomAccessFile file = new RandomAccessFile(jar.toFile(), "r")) {
            long size = file.length();
            if (size == 0) throw new IOException("Empty jar");

            for (int i = 0; i < offsets.length; i++) {
                digest.update(ByteBuffer.allocate(8).putInt(offsets[i]).putInt(lengths[i]).array());

                byte[] data = new byte[lengths[i]];
                long position = Math.floorMod((long) offsets[i], size);
                for (int done = 0; done < data.length; ) {
                    int chunk = (int) Math.min(data.length - done, size - position);
                    file.seek(position);
                    file.readFully(data, done, chunk);
                    done += chunk;
                    position = 0;
                }
                digest.update(data);
            }
        }
        return digest.digest();
    }

    private static Path findJar() {
        ModOrigin origin = FabricLoader.getInstance()
                .getModContainer(OpenBoatUtils.NAMESPACE)
                .map(ModContainer::getOrigin)
                .orElse(null);
        if (origin == null || origin.getKind() != ModOrigin.Kind.PATH) return null;
        Path path = origin.getPaths().get(0);
        return Files.isRegularFile(path) ? path : null;
    }

    private static Properties loadIdentity() {
        try (InputStream in = ClientboundTamperPacket.class.getResourceAsStream("/openboatutils-identity.properties")) {
            if (in == null) return null;
            Properties properties = new Properties();
            properties.load(in);
            return properties;
        } catch (IOException e) {
            return null;
        }
    }
}
