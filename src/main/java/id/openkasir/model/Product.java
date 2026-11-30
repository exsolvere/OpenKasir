package id.openkasir.model;

import id.openkasir.exception.OutOfStockException;
import java.io.Serializable;
import java.util.UUID;

public class Product implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id = UUID.randomUUID().toString();
    private String name;
    private String category;
    private long price;
    private boolean trackStock;
    private int stock;
    private int minStock;
    private String imagePath = "";

    public Product(String name, String category, long price, boolean trackStock, int stock, int minStock) {
        setName(name);
        setCategory(category);
        setPrice(price);
        this.trackStock = trackStock;
        setStock(trackStock ? stock : 0);
        setMinStock(minStock);
    }

    @Override
    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public long getPrice() { return price; }
    public boolean isTrackStock() { return trackStock; }
    public int getStock() { return stock; }
    public int getMinStock() { return minStock; }
    public String getImagePath() { return imagePath == null ? "" : imagePath; }

    public void setName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Nama produk wajib diisi");
        this.name = name.trim();
    }

    public void setCategory(String category) {
        this.category = (category == null || category.isBlank()) ? "Umum" : category.trim();
    }

    public void setPrice(long price) {
        if (price < 0) throw new IllegalArgumentException("Harga tidak boleh negatif");
        this.price = price;
    }

    public void setTrackStock(boolean trackStock) {
        this.trackStock = trackStock;
        if (!trackStock) this.stock = 0;
    }

    public void setStock(int stock) {
        if (stock < 0) throw new IllegalArgumentException("Stok tidak boleh negatif");
        this.stock = stock;
    }

    public void setMinStock(int minStock) {
        if (minStock < 0) throw new IllegalArgumentException("Stok minimum tidak boleh negatif");
        this.minStock = minStock;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath == null ? "" : imagePath.trim();
    }

    public boolean isOutOfStock() { return trackStock && stock <= 0; }
    public boolean isLowStock() { return trackStock && stock > 0 && stock <= minStock; }
    public boolean hasEnough(int qty) { return !trackStock || stock >= qty; }

    /** Menambah (delta positif) atau mengurangi (delta negatif) stok. */
    public void adjustStock(int delta) throws OutOfStockException {
        if (stock + delta < 0) throw new OutOfStockException(name, stock);
        stock += delta;
    }

    @Override
    public String toString() { return name; }
}
