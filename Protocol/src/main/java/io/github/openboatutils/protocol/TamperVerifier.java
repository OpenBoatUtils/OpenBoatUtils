package io.github.openboatutils.protocol;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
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
    private static final System.Logger LOGGER = System.getLogger(TamperVerifier.class.getName());
    private static final int RANGES = 8, RANGE_LENGTH = 32; // 256 bytes in total

    public enum Status {
        /** Known official build, proof is valid */
        VERIFIED,
        /** Known official key, but the proof doesn't verify (modified build with official keys) */
        BAD_PROOF,
        /** Key is certified by the master key, but we don't have its jar, so the proof can't be checked */
        UNKNOWN_BUILD,
        /** Key isn't properly certified by the master key */
        UNCERTIFIED_KEY,
        /** Response couldn't be parsed */
        MALFORMED
    }

    public record Result(Status status, Optional<String> version, Optional<String> publicKey, Optional<String> cert) {
        private static Result malformed() {
            return new Result(Status.MALFORMED, Optional.empty(), Optional.empty(), Optional.empty());
        }

        private static Result of(Status status, String version, String publicKey, byte[] cert) {
            return new Result(status, Optional.of(version), Optional.of(publicKey),
                    Optional.of(Base64.getEncoder().encodeToString(cert)));
        }
    }

    private record Jar(String version, PublicKey key, byte[] bytes) {}
    private record Round(int[] offsets, Map<String, byte[]> hashes) {}

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Jar> jars = new HashMap<>(); // by base64 build public key
    private final PublicKey master;
    private volatile Round round;

    /**
     * Loads every jar in the directory, skipping (with a warning) any that isn't an official build.
     *
     * @param masterPublicKey PEM file, e.g. <a href="http://localhost:5173/openboatutils.pub.pem">openboatutils.pub.pem</a>
     */
    public TamperVerifier(Path jarDirectory, Path masterPublicKey) throws IOException, GeneralSecurityException {
        String pem = Files.readString(masterPublicKey).replaceAll("-----[^-]+-----|\\s", "");
        master = publicKey(pem);
        if (Files.isDirectory(jarDirectory)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(jarDirectory, "*.jar")) {
                for (Path file : files) {
                    try {
                        load(file);
                    } catch (IOException | GeneralSecurityException | RuntimeException e) {
                        LOGGER.log(System.Logger.Level.WARNING, "Ignoring jar " + file + ": " + e.getMessage());
                    }
                }
            }
        }
        if (jars.isEmpty()) {
            LOGGER.log(System.Logger.Level.WARNING, "No official jars loaded from " + jarDirectory);
        }
        rotate();
    }

    /** Check if jars have been loaded */
    public boolean hasJars() {
        return !jars.isEmpty();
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

    public Result verify(Challenge challenge, UUID player, byte[] response) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(response));
            if (in.readShort() != 0) return Result.malformed();
            String version = new String(readBytes(in), StandardCharsets.UTF_8);
            byte[] keyBytes = readBytes(in);
            byte[] cert = readBytes(in);
            byte[] signature = readBytes(in);
            if (in.available() != 0) return Result.malformed();

            String key = Base64.getEncoder().encodeToString(keyBytes);
            Jar jar = jars.get(key);
            if (jar == null) {
                Status status = isClaimCertified(version, key, cert) ? Status.UNKNOWN_BUILD : Status.UNCERTIFIED_KEY;
                return Result.of(status, version, key, cert);
            }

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
            Status status = verifier.verify(signature) ? Status.VERIFIED : Status.BAD_PROOF;
            return Result.of(status, jar.version(), key, cert);
        } catch (IOException | GeneralSecurityException e) {
            return Result.malformed();
        }
    }

    private boolean isClaimCertified(String version, String key, byte[] cert) throws IOException {
        try {
            return isCertified(version, publicKey(key), cert);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private boolean isCertified(String version, PublicKey key, byte[] cert) throws IOException, GeneralSecurityException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream message = new DataOutputStream(bytes);
        message.writeUTF("openboatutils-cert-v1");
        message.writeUTF(version);
        message.write(key.getEncoded());

        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(master);
        verifier.update(bytes.toByteArray());
        try {
            return verifier.verify(cert);
        } catch (SignatureException e) {
            return false;
        }
    }

    private void load(Path file) throws IOException, GeneralSecurityException {
        Properties identity = new Properties();
        try (ZipFile zip = new ZipFile(file.toFile())) {
            var entry = zip.getEntry("openboatutils-identity.properties");
            if (entry == null) throw new IOException("Not an official build");
            try (InputStream in = zip.getInputStream(entry)) {
                identity.load(in);
            }
        }
        String version = identity.getProperty("version");
        String key = identity.getProperty("public");
        String cert = identity.getProperty("cert");
        if (version == null || key == null || cert == null) throw new IOException("Incomplete identity");
        PublicKey publicKey = publicKey(key);

        if (!isCertified(version, publicKey, Base64.getDecoder().decode(cert))) {
            throw new GeneralSecurityException("Not signed by the master key");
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
        }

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