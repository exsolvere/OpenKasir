package id.openkasir.service;

import id.openkasir.model.Order;
import id.openkasir.model.OrderLine;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public final class ReportService {
    private ReportService() {}

    public record Summary(long revenue, int orderCount, long average, int itemsSold,
                          Map<String, Long> byPayment,
                          List<Map.Entry<String, Integer>> topProducts,
                          SortedMap<LocalDate, Long> daily) {}

    public static Summary summarize(List<Order> paidOrders) {
        long revenue = 0;
        int items = 0;
        Map<String, Long> byPayment = new LinkedHashMap<>();
        Map<String, Integer> productQty = new HashMap<>();
        SortedMap<LocalDate, Long> daily = new TreeMap<>();

        for (Order o : paidOrders) {
            if (o.getStatus() != Order.Status.PAID) continue;
            revenue += o.getTotal();
            items += o.itemCount();
            byPayment.merge(o.getPaymentMethod(), o.getTotal(), Long::sum);
            daily.merge(o.getCreatedAt().toLocalDate(), o.getTotal(), Long::sum);
            for (OrderLine l : o.getLines()) productQty.merge(l.getName(), l.getQty(), Integer::sum);
        }
        int count = (int) paidOrders.stream().filter(o -> o.getStatus() == Order.Status.PAID).count();
        long average = count == 0 ? 0 : revenue / count;
        List<Map.Entry<String, Integer>> top = productQty.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(10).collect(Collectors.toList());
        return new Summary(revenue, count, average, items, byPayment, top, daily);
    }

    public static void exportCsv(List<Order> orders, Path file) throws IOException {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("Invoice,Waktu,Meja,Kasir,Metode,Subtotal,Diskon,Layanan,Pajak,Total,Status\n");
            for (Order o : orders) {
                w.write(String.join(",",
                        csv(o.getInvoiceNo()), csv(o.getCreatedAt().format(f)), csv(o.getTable()),
                        csv(o.getCashierName()), csv(o.getPaymentMethod()),
                        String.valueOf(o.getSubtotal()), String.valueOf(o.getDiscount()),
                        String.valueOf(o.getService()), String.valueOf(o.getTax()),
                        String.valueOf(o.getTotal()), o.getStatus().name()));
                w.write("\n");
            }
        }
    }

    private static String csv(String v) {
        return "\"" + (v == null ? "" : v.replace("\"", "\"\"")) + "\"";
    }
}
