package id.openkasir.service;

import id.openkasir.model.Order;
import id.openkasir.model.OrderLine;
import id.openkasir.model.Settings;
import id.openkasir.util.Money;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Menyusun teks struk untuk printer thermal 58mm (32 kolom) atau 80mm (42 kolom). */
public final class ReceiptService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ReceiptService() {}

    public static String buildText(Order o, Settings s) {
        int w = s.getPaperChars();
        StringBuilder sb = new StringBuilder();
        line(sb, center(s.getStoreName(), w));
        if (!s.getAddress().isEmpty()) for (String l : wrap(s.getAddress(), w)) line(sb, center(l, w));
        if (!s.getPhone().isEmpty()) line(sb, center(s.getPhone(), w));
        line(sb, "-".repeat(w));
        line(sb, leftRight("No", o.getInvoiceNo(), w));
        line(sb, leftRight("Tanggal", o.getCreatedAt().format(DATE), w));
        line(sb, leftRight("Kasir", o.getCashierName(), w));
        if (!o.getTable().isEmpty()) line(sb, leftRight("Meja", o.getTable(), w));
        line(sb, "-".repeat(w));

        for (OrderLine l : o.getLines()) {
            for (String part : wrap(l.getName(), w)) line(sb, part);
            line(sb, leftRight("  " + l.getQty() + " x " + Money.num(l.getPrice()),
                    Money.num(l.getSubtotal()), w));
        }
        line(sb, "-".repeat(w));

        line(sb, leftRight("Subtotal", Money.num(o.getSubtotal()), w));
        if (o.getDiscount() > 0) line(sb, leftRight("Diskon", "-" + Money.num(o.getDiscount()), w));
        if (o.getService() > 0) line(sb, leftRight("Layanan", Money.num(o.getService()), w));
        if (o.getTax() > 0) line(sb, leftRight("Pajak", Money.num(o.getTax()), w));
        line(sb, leftRight("TOTAL", Money.format(o.getTotal()), w));
        line(sb, leftRight("Bayar (" + o.getPaymentMethod() + ")", Money.format(o.getTendered()), w));
        if (o.getChange() > 0) line(sb, leftRight("Kembali", Money.format(o.getChange()), w));
        line(sb, "-".repeat(w));

        if (o.getStatus() == Order.Status.VOID) line(sb, center("*** DIBATALKAN ***", w));
        if (!s.getFooter().isEmpty()) for (String l : wrap(s.getFooter(), w)) line(sb, center(l, w));
        line(sb, center("OpenKasir", w));
        return sb.toString();
    }

    private static void line(StringBuilder sb, String text) {
        sb.append(text).append('\n');
    }

    static String center(String text, int w) {
        if (text.length() >= w) return text;
        int pad = (w - text.length()) / 2;
        return " ".repeat(pad) + text;
    }

    static String leftRight(String left, String right, int w) {
        int space = w - left.length() - right.length();
        if (space < 1) {
            int maxLeft = Math.max(1, w - right.length() - 1);
            left = left.substring(0, Math.min(left.length(), maxLeft));
            space = Math.max(1, w - left.length() - right.length());
        }
        return left + " ".repeat(space) + right;
    }

    static List<String> wrap(String text, int w) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split("\\s+")) {
            while (word.length() > w) {
                if (cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); }
                out.add(word.substring(0, w));
                word = word.substring(w);
            }
            if (cur.length() + word.length() + (cur.length() > 0 ? 1 : 0) > w) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(word);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
