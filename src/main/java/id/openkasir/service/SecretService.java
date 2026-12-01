package id.openkasir.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Enkripsi rahasia (mis. Server Key Midtrans) dengan AES-256-GCM.
 * Kunci enkripsi dibuat acak per instalasi dan disimpan di file terpisah (secret.key)
 * yang tidak ikut backup, sehingga data backup saja tidak cukup untuk membuka rahasia.
 */
public final class SecretService {
    private static final String PREFIX = "v1:";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKey key;

    public SecretService(Path keyFile) throws IOException {
        this.key = loadOrCreate(keyFile);
    }

    public String encrypt(String plain) {
        try {
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Enkripsi gagal", e);
        }
    }

    /** Kosong bila format salah atau kunci enkripsi tidak cocok (mis. data dipindah ke komputer lain). */
    public Optional<String> decrypt(String encrypted) {
        if (encrypted == null || !encrypted.startsWith(PREFIX)) return Optional.empty();
        try {
            byte[] in = Base64.getDecoder().decode(encrypted.substring(PREFIX.length()));
            if (in.length <= IV_BYTES) return Optional.empty();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, in, 0, IV_BYTES));
            byte[] pt = c.doFinal(in, IV_BYTES, in.length - IV_BYTES);
            return Optional.of(new String(pt, java.nio.charset.StandardCharsets.UTF_8));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static SecretKey loadOrCreate(Path file) throws IOException {
        if (Files.exists(file)) {
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length == KEY_BYTES) return new SecretKeySpec(bytes, "AES");
        }
        byte[] bytes = new byte[KEY_BYTES];
        RANDOM.nextBytes(bytes);
        Files.write(file, bytes);
        restrict(file);
        return new SecretKeySpec(bytes, "AES");
    }

    private static void restrict(Path file) {
        try {
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            } else {
                DosFileAttributeView dos = Files.getFileAttributeView(file, DosFileAttributeView.class);
                if (dos != null) dos.setHidden(true);
            }
        } catch (IOException | UnsupportedOperationException ignored) {
            // best effort
        }
    }
}
