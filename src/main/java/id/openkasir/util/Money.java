package id.openkasir.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Utilitas format dan parsing Rupiah. */
public final class Money {
    private static final DecimalFormat FORMAT;

    static {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator('.');
        FORMAT = new DecimalFormat("#,##0", sym);
    }

    private Money() {}

    /** 25000 -> "25.000" */
    public static synchronized String num(long value) {
        return FORMAT.format(value);
    }

    /** 25000 -> "Rp 25.000" */
    public static String format(long value) {
        return value < 0 ? "-Rp " + num(-value) : "Rp " + num(value);
    }

    /** "Rp 25.000" -> 25000. Melempar IllegalArgumentException bila tidak ada angka. */
    public static long parse(String text) {
        String digits = text == null ? "" : text.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            throw new IllegalArgumentException("Nominal harus berupa angka");
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Nominal terlalu besar");
        }
    }
}
