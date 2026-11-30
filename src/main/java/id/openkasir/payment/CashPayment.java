package id.openkasir.payment;

import id.openkasir.exception.InvalidPaymentException;
import id.openkasir.util.Money;

public class CashPayment extends PaymentMethod {
    @Override
    public String getName() { return "Tunai"; }

    @Override
    public boolean requiresTendered() { return true; }

    @Override
    public long computeChange(long total, long tendered) throws InvalidPaymentException {
        if (tendered < total) {
            throw new InvalidPaymentException("Uang kurang " + Money.format(total - tendered));
        }
        return tendered - total;
    }
}
