package id.openkasir.payment;

/**
 * Pembayaran non-tunai yang diproses lewat Midtrans (QRIS, Virtual Account).
 * Nominal selalu pas dengan total, jadi tidak ada input uang diterima maupun kembalian.
 */
public abstract class NonCashPayment extends PaymentMethod {
    @Override
    public boolean requiresTendered() { return false; }

    @Override
    public boolean usesGateway() { return true; }

    @Override
    public long computeChange(long total, long tendered) { return 0; }
}
