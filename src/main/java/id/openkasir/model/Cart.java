package id.openkasir.model;

import id.openkasir.util.Money;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Keranjang belanja yang sedang dikerjakan kasir (tidak disimpan ke disk). */
public class Cart {
    public record Totals(long subtotal, long discount, long service, long tax, long total) {}

    private final List<OrderLine> lines = new ArrayList<>();
    private String discountInput = "";
    private String heldOrderId;

    public List<OrderLine> getLines() { return Collections.unmodifiableList(lines); }
    public boolean isEmpty() { return lines.isEmpty(); }
    public String getDiscountInput() { return discountInput; }
    public String getHeldOrderId() { return heldOrderId; }

    public int quantityOf(Product p) {
        return lines.stream().filter(l -> l.getProductId().equals(p.getId()))
                .mapToInt(OrderLine::getQty).sum();
    }

    public void add(Product p) {
        for (OrderLine l : lines) {
            if (l.getProductId().equals(p.getId())) {
                l.setQty(l.getQty() + 1);
                return;
            }
        }
        lines.add(new OrderLine(p));
    }

    public void changeQty(OrderLine line, int delta) {
        int q = line.getQty() + delta;
        if (q <= 0) lines.remove(line);
        else line.setQty(q);
    }

    public void clear() {
        lines.clear();
        discountInput = "";
        heldOrderId = null;
    }

    /** Format: "5000" (nominal) atau "10%" (persen). Melempar IllegalArgumentException bila salah. */
    public void setDiscountInput(String input) {
        parseDiscount(input, 0);
        this.discountInput = input == null ? "" : input.trim();
    }

    public void loadFrom(Order o) {
        clear();
        for (OrderLine l : o.getLines()) lines.add(new OrderLine(l));
        discountInput = o.getDiscountInput();
        heldOrderId = o.getId();
    }

    public Totals totals(Settings s) {
        long subtotal = lines.stream().mapToLong(OrderLine::getSubtotal).sum();
        long discount = parseDiscount(discountInput, subtotal);
        long base = subtotal - discount;
        long service = Math.round(base * s.getServicePercent() / 100.0);
        long tax = Math.round((base + service) * s.getTaxPercent() / 100.0);
        return new Totals(subtotal, discount, service, tax, base + service + tax);
    }

    static long parseDiscount(String input, long subtotal) {
        if (input == null || input.isBlank()) return 0;
        String s = input.trim().replace(" ", "");
        long d;
        if (s.endsWith("%")) {
            double pct;
            try {
                pct = Double.parseDouble(s.substring(0, s.length() - 1).replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Format persen tidak valid, contoh: 10%");
            }
            if (pct < 0 || pct > 100) throw new IllegalArgumentException("Persen harus antara 0 dan 100");
            d = Math.round(subtotal * pct / 100.0);
        } else {
            d = Money.parse(s);
        }
        return Math.min(d, subtotal);
    }
}
