package id.openkasir.model;

import java.io.Serializable;

/** Satu baris item di keranjang / pesanan. Menyimpan snapshot nama dan harga saat transaksi. */
public class OrderLine implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String productId;
    private final String name;
    private final long price;
    private int qty;

    public OrderLine(Product p) {
        this.productId = p.getId();
        this.name = p.getName();
        this.price = p.getPrice();
        this.qty = 1;
    }

    public OrderLine(OrderLine other) {
        this.productId = other.productId;
        this.name = other.name;
        this.price = other.price;
        this.qty = other.qty;
    }

    public String getProductId() { return productId; }
    public String getName() { return name; }
    public long getPrice() { return price; }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
    public long getSubtotal() { return price * qty; }
}
