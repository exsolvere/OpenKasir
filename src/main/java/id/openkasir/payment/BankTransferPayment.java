package id.openkasir.payment;

public class BankTransferPayment extends NonCashPayment {
    @Override
    public String getName() { return "Transfer Bank"; }
}
