package id.openkasir.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Order implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    public enum Status { PAID, HELD, VOID }

    private final String id;
    private Status status;
    private String invoiceNo = "";
    private LocalDateTime createdAt = LocalDateTime.now();
    private String cashierName = "";
    private String table = "";
    private final List<OrderLine> lines = new ArrayList<>();
    private String discountInput = "";
    private long subtotal, discount, service, tax, total, tendered, change;
    private String paymentMethod = "";
    private String gatewayRef = "";

    public Order(String id, Status status) {
        this.id = id;
        this.status = status;
    }

    public void applyTotals(Cart.Totals t) {
        subtotal = t.subtotal();
        discount = t.discount();
        service = t.service();
        tax = t.tax();
        total = t.total();
    }

    public int itemCount() {
        return lines.stream().mapToInt(OrderLine::getQty).sum();
    }

    @Override
    public String getId() { return id; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCashierName() { return cashierName; }
    public void setCashierName(String cashierName) { this.cashierName = cashierName; }
    public String getTable() { return table; }
    public void setTable(String table) { this.table = table == null ? "" : table.trim(); }
    public List<OrderLine> getLines() { return Collections.unmodifiableList(lines); }
    public void addLine(OrderLine line) { lines.add(line); }
    public String getDiscountInput() { return discountInput; }
    public void setDiscountInput(String discountInput) { this.discountInput = discountInput; }
    public long getSubtotal() { return subtotal; }
    public long getDiscount() { return discount; }
    public long getService() { return service; }
    public long getTax() { return tax; }
    public long getTotal() { return total; }
    public long getTendered() { return tendered; }
    public void setTendered(long tendered) { this.tendered = tendered; }
    public long getChange() { return change; }
    public void setChange(long change) { this.change = change; }
    /** order_id di Midtrans untuk pembayaran QRIS / Virtual Account (kosong untuk tunai). */
    public String getGatewayRef() { return gatewayRef == null ? "" : gatewayRef; }
    public void setGatewayRef(String gatewayRef) { this.gatewayRef = gatewayRef == null ? "" : gatewayRef; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
}
