package id.openkasir.payment;

/**
 * Pembayaran non-tunai (QRIS, transfer bank). Penjual mengonfirmasi sendiri di
 * HP/rekening toko lalu menekan "Selesai", jadi tidak ada integrasi berbayar.
 */
public abstract class NonCashPayment extends PaymentMethod {
    @Override
    public boolean requiresTendered() { return false; }

    @Override
    public long computeChange(long total, long tendered) { return 0; }
}
