package io.github.openboatutils.protocol;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.zip.ZipFile;

/**
 * Verifies that a client is running one of the official OBU jars.
 * Send {@link #challenge(io.github.openboatutils.protocol.OBUChannel.Phase phase)}, keep it for that player, and pass the reply to {@link #verify} once.
 * Timeouts and discarding used challenges are up to the caller.
 */
public final class TamperVerifier {
    private static final int RANGES = 8, RANGE_LENGTH = 32; // 256 bytes in total

    private record Jar(String version, PublicKey key, byte[] bytes) {}
    private record Round(int[] offsets, Map<String, byte[]> hashes) {}

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Jar> jars = new HashMap<>(); // by base64 build public key
    private volatile Round round;

    /**
     * Loads every jar in the directory, rejecting any not certified by the master key.
     *
     * @param masterPublicKey PEM file, e.g. master.pub.pem
     */
    public TamperVerifier(Path jarDirectory, Path masterPublicKey) throws IOException, GeneralSecurityException {
        String pem = Files.readString(masterPublicKey).replaceAll("-----[^-]+-----|\\s", "");
        PublicKey master = publicKey(pem);
        try (DirectoryStream<Path> files = Files.newDirectoryStream(jarDirectory, "*.jar")) {
            for (Path file : files) load(file, master);
        }
        if (jars.isEmpty()) throw new IOException("No jars in " + jarDirectory);
        rotate();
    }

    /** Rotate the byte ranges used for verification, worth calling semi-frequently **/
    public void rotate() {
        int[] offsets = random.ints(RANGES).toArray();
        Map<String, byte[]> hashes = new HashMap<>();
        jars.forEach((key, jar) -> hashes.put(key, hash(jar.bytes(), offsets)));
        round = new Round(offsets, hashes);
    }

    public Challenge challenge(OBUChannel.Phase phase) {
        byte[] nonce = new byte[32];
        random.nextBytes(nonce);
        return new Challenge(nonce, round, phase);
    }

    /** @return the official mod version, or empty if the response is not valid */
    public Optional<String> verify(Challenge challenge, UUID player, byte[] response) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(response));
            if (in.readShort() != 0) return Optional.empty();
            readBytes(in); // version
            String key = Base64.getEncoder().encodeToString(readBytes(in));
            readBytes(in); // cert
            byte[] signature = readBytes(in);

            Jar jar = jars.get(key);
            if (jar == null || in.available() != 0) return Optional.empty();

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream message = new DataOutputStream(bytes);
            message.writeUTF("openboatutils-proof-v1");
            message.write(challenge.nonce);
            message.writeLong(player.getMostSignificantBits());
            message.writeLong(player.getLeastSignificantBits());
            message.write(challenge.round.hashes().get(key));

            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(jar.key());
            verifier.update(bytes.toByteArray());
            return verifier.verify(signature) ? Optional.of(jar.version()) : Optional.empty();
        } catch (IOException | GeneralSecurityException e) {
            return Optional.empty();
        }
    }

    private void load(Path file, PublicKey master) throws IOException, GeneralSecurityException {
        Properties identity = new Properties();
        try (ZipFile zip = new ZipFile(file.toFile())) {
            var entry = zip.getEntry("openboatutils-identity.properties");
            if (entry == null) throw new IOException("Not an official build: " + file);
            try (InputStream in = zip.getInputStream(entry)) {
                identity.load(in);
            }
        }
        String version = identity.getProperty("version");
        String key = identity.getProperty("public");
        String cert = identity.getProperty("cert");
        if (version == null || key == null || cert == null) throw new IOException("Incomplete identity: " + file);
        PublicKey publicKey = publicKey(key);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream message = new DataOutputStream(bytes);
        message.writeUTF("openboatutils-cert-v1");
        message.writeUTF(version);
        message.write(publicKey.getEncoded());

        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(master);
        verifier.update(bytes.toByteArray());
        if (!verifier.verify(Base64.getDecoder().decode(cert))) {
            throw new GeneralSecurityException("Not signed by the master key: " + file);
        }
        jars.put(key, new Jar(version, publicKey, Files.readAllBytes(file)));
    }

    private static PublicKey publicKey(String base64) throws GeneralSecurityException {
        return KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(base64)));
    }

    private static byte[] hash(byte[] jar, int[] offsets) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (int offset : offsets) {
                digest.update(ByteBuffer.allocate(8).putInt(offset).putInt(RANGE_LENGTH).array());
                int start = Math.floorMod(offset, jar.length);
                for (int i = 0; i < RANGE_LENGTH; i++) digest.update(jar[(int) (((long) start + i) % jar.length)]);
            }
            return digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    private static byte[] readBytes(DataInputStream in) throws IOException {
        int length = 0, shift = 0, b;
        do {
            b = in.readUnsignedByte();
            length |= (b & 0x7F) << shift;
            shift += 7;
        } while ((b & 0x80) != 0 && shift < 21);
        if (length > in.available()) throw new EOFException();
        return in.readNBytes(length);
    }

    public static final class Challenge implements OBUPacket {
        private final byte[] nonce;
        private final Round round;

        private final OBUChannel.Phase phase;

        private Challenge(byte[] nonce, Round round, OBUChannel.Phase phase) {
            this.nonce = nonce;
            this.round = round;
            this.phase = phase;
        }

        @Override public short getPacketId() { return 0; }
        @Override public short getProtocolVersion() { return 23; }
        @Override public OBUChannel getChannel() {
            return switch (phase) {
                case PLAY -> OBUChannel.CHALLENGE_PLAY;
                case CONFIGURATION -> OBUChannel.CHALLENGE_CONFIGURATION;
            };
        };

        @Override
        public void write(PacketWriter writer) throws IOException {
            OBUPacket.super.write(writer);
            for (byte b : nonce) writer.writeByte(b);
            writer.writeByte((byte) RANGES);
            for (int offset : round.offsets()) {
                writer.writeInt(offset);
                writer.writeShort((short) RANGE_LENGTH);
            }
        }
    }
}