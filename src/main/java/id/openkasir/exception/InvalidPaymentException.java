package id.openkasir.exception;

/** Dilempar ketika data pembayaran tidak valid (uang kurang, keranjang kosong, dll). */
public class InvalidPaymentException extends Exception {
    public InvalidPaymentException(String message) {
        super(message);
    }
}
