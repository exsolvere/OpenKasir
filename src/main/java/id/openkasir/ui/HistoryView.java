package id.openkasir.ui;

import id.openkasir.model.Order;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class HistoryView implements View {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Store store = Store.get();
    private final VBox root = new VBox(14);
    private final DatePicker from = new DatePicker(LocalDate.now());
    private final DatePicker to = new DatePicker(LocalDate.now());
    private final TableView<Order> table = new TableView<>();
    private final Label summary = Ui.label("", "muted");

    public HistoryView() {
        root.setPadding(new Insets(24));
        from.valueProperty().addListener((o, a, b) -> load());
        to.valueProperty().addListener((o, a, b) -> load());
        Button today = Ui.button("Hari ini", "", () -> {
            from.setValue(LocalDate.now());
            to.setValue(LocalDate.now());
        });
        HBox head = new HBox(10, Ui.label("Riwayat", "title"), Ui.grow(),
                Ui.label("Dari", "muted"), from, Ui.label("sampai", "muted"), to, today);
        head.setAlignment(Pos.CENTER_LEFT);

        table.getColumns().add(Ui.<Order>textCol("No. Invoice", Order::getInvoiceNo, 160));
        table.getColumns().add(Ui.<Order>textCol("Waktu", o -> o.getCreatedAt().format(TIME), 140));
        table.getColumns().add(Ui.<Order>textCol("Meja", Order::getTable, 80));
        table.getColumns().add(Ui.<Order>textCol("Kasir", Order::getCashierName, 110));
        table.getColumns().add(Ui.<Order>textCol("Metode", Order::getPaymentMethod, 110));
        table.getColumns().add(Ui.<Order>numCol("Total", Order::getTotal, Money::format, 120));
        table.getColumns().add(Ui.<Order>textCol("Status", o -> o.getStatus() == Order.Status.VOID ? "Batal" : "Lunas", 80));
        Ui.fitColumns(table);
        table.setPlaceholder(new Label("Tidak ada transaksi pada rentang ini"));
        table.setRowFactory(tv -> {
            TableRow<Order> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) ReceiptDialog.show(row.getItem(), false);
            });
            return row;
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        HBox actions = new HBox(8, Ui.button("Lihat struk", "", this::view));
        if (store.currentUser().canManage()) {
            actions.getChildren().add(Ui.button("Batalkan transaksi", "btn-danger", this::voidSelected));
        }
        actions.getChildren().addAll(Ui.grow(), summary);
        actions.setAlignment(Pos.CENTER_LEFT);

        root.getChildren().addAll(head, table, actions);
    }

    @Override
    public Parent root() { return root; }

    @Override
    public void onShow() { load(); }

    private void load() {
        LocalDate f = from.getValue() == null ? LocalDate.now() : from.getValue();
        LocalDate t = to.getValue() == null ? f : to.getValue();
        if (t.isBefore(f)) t = f;
        List<Order> orders = store.orders(f, t, true);
        table.setItems(FXCollections.observableArrayList(orders));
        long paid = orders.stream().filter(o -> o.getStatus() == Order.Status.PAID).count();
        long sum = orders.stream().filter(o -> o.getStatus() == Order.Status.PAID).mapToLong(Order::getTotal).sum();
        summary.setText(paid + " transaksi  ·  " + Money.format(sum));
    }

    private void view() {
        Order o = table.getSelectionModel().getSelectedItem();
        if (o == null) Ui.toast("Pilih transaksi dulu");
        else ReceiptDialog.show(o, false);
    }

    private void voidSelected() {
        Order o = table.getSelectionModel().getSelectedItem();
        if (o == null) {
            Ui.toast("Pilih transaksi dulu");
            return;
        }
        if (o.getStatus() != Order.Status.PAID) {
            Ui.toast("Transaksi ini sudah dibatalkan");
            return;
        }
        if (Ui.confirm("Batalkan " + o.getInvoiceNo() + "? Stok akan dikembalikan.", "Batalkan")) {
            store.voidOrder(o);
            load();
        }
    }
}
