package id.openkasir.model;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/** Abstraksi pengguna aplikasi. Hak akses ditentukan oleh subclass (polymorphism). */
public abstract class User implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id = UUID.randomUUID().toString();
    private String username;
    private String displayName;
    private String passwordHash;

    protected User(String username, String displayName, String rawPassword) {
        setUsername(username);
        setDisplayName(displayName);
        setPassword(rawPassword);
    }

    public abstract String getRoleLabel();

    /** true bila boleh mengelola produk, stok, laporan, pengaturan. */
    public abstract boolean canManage();

    @Override
    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }

    public void setUsername(String username) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("Username wajib diisi");
        this.username = username.trim();
    }

    public void setDisplayName(String displayName) {
        this.displayName = (displayName == null || displayName.isBlank()) ? username : displayName.trim();
    }

    public void setPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 4) {
            throw new IllegalArgumentException("Password minimal 4 karakter");
        }
        this.passwordHash = hash(rawPassword);
    }

    public boolean checkPassword(String rawPassword) {
        return rawPassword != null && passwordHash.equals(hash(rawPassword));
    }

    private static String hash(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] out = md.digest(("openkasir:" + raw).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public String toString() { return displayName; }
}
