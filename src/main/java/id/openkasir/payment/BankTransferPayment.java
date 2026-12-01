package id.openkasir.payment;

/** Virtual Account bank (BCA, BNI, BRI, CIMB, Permata) lewat Midtrans. */
public class BankTransferPayment extends NonCashPayment {
    @Override
    public String getName() { return "Virtual Account"; }
}
