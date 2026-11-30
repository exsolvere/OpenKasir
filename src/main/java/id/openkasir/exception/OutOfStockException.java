package id.openkasir.exception;

/** Dilempar ketika stok produk tidak cukup untuk transaksi / penyesuaian. */
public class OutOfStockException extends Exception {
    public OutOfStockException(String productName, int available) {
        super("Stok \"" + productName + "\" tidak cukup (tersisa " + available + ")");
    }
}
