package id.openkasir.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/** Catatan perubahan stok (restock, penjualan, koreksi). */
public class StockMovement implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id = UUID.randomUUID().toString();
    private final String productId;
    private final String productName;
    private final int delta;
    private final String reason;
    private final String user;
    private final LocalDateTime time = LocalDateTime.now();

    public StockMovement(Product p, int delta, String reason, String user) {
        this.productId = p.getId();
        this.productName = p.getName();
        this.delta = delta;
        this.reason = reason;
        this.user = user;
    }

    @Override
    public String getId() { return id; }
    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getDelta() { return delta; }
    public String getReason() { return reason; }
    public String getUser() { return user; }
    public LocalDateTime getTime() { return time; }
}
