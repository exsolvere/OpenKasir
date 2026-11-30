package id.openkasir.payment;

import id.openkasir.exception.InvalidPaymentException;

/**
 * Abstraksi metode pembayaran. Tiap metode menentukan sendiri apakah butuh input
 * uang diterima dan bagaimana kembalian dihitung (polymorphism).
 */
public abstract class PaymentMethod {
    public abstract String getName();

    /** true bila kasir perlu mengisi jumlah uang yang diterima. */
    public abstract boolean requiresTendered();

    /** Menghitung kembalian atau melempar exception bila pembayaran tidak valid. */
    public abstract long computeChange(long total, long tendered) throws InvalidPaymentException;

    @Override
    public String toString() { return getName(); }
}
