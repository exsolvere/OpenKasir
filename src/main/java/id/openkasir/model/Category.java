package id.openkasir.model;

import java.io.Serializable;
import java.util.UUID;

/** Kategori produk yang dibuat sendiri oleh pengguna (bisa kosong, belum dipakai produk apa pun). */
public class Category implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id = UUID.randomUUID().toString();
    private String name;

    public Category(String name) {
        setName(name);
    }

    @Override
    public String getId() { return id; }
    public String getName() { return name; }

    public void setName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Nama kategori wajib diisi");
        if (name.trim().length() > 30) throw new IllegalArgumentException("Nama kategori maksimal 30 karakter");
        this.name = name.trim();
    }
}
