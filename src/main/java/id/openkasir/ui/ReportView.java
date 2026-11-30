package id.openkasir.ui;

import id.openkasir.model.Order;
import id.openkasir.service.ReportService;
import id.openkasir.service.ReportService.Summary;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

public class ReportView implements View {
    private final Store store = Store.get();
    private final VBox root = new VBox(16);
    private final DatePicker from = new DatePicker(LocalDate.now().withDayOfMonth(1));
    private final DatePicker to = new DatePicker(LocalDate.now());
    private final Label revenue = Ui.label("", "stat-value");
    private final Label count = Ui.label("", "stat-value");
    private final Label average = Ui.label("", "stat-value");
    private final Label items = Ui.label("", "stat-value");
    private final CategoryAxis xAxis = new CategoryAxis();
    private final NumberAxis yAxis = new NumberAxis();
    private final BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
    private final TableView<Map.Entry<String, Integer>> top = new TableView<>();
    private final VBox paymentBox = new VBox(8);
    private List<Order> current = List.of();

    public ReportView() {
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        wrapper.getChildren().add(scroll);
        root.setPadding(new Insets(24));

        from.valueProperty().addListener((o, a, b) -> load());
        to.valueProperty().addListener((o, a, b) -> load());
        HBox head = new HBox(8, Ui.label("Laporan", "title"), Ui.grow(),
                Ui.button("Hari ini", "chip", () -> range(0)),
                Ui.button("7 hari", "chip", () -> range(6)),
                Ui.button("30 hari", "chip", () -> range(29)),
                from, Ui.label("sampai", "muted"), to,
                Ui.button("Ekspor CSV", "", this::export));
        head.setAlignment(Pos.CENTER_LEFT);

        HBox stats = new HBox(12, stat("Pendapatan", revenue), stat("Transaksi", count),
                stat("Rata-rata / transaksi", average), stat("Item terjual", items));

        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setBarGap(0);
        chart.setPrefHeight(280);
        yAxis.setTickLabelFormatter(new javafx.util.StringConverter<Number>() {
            @Override public String toString(Number n) { return Money.num(n.longValue()); }
            @Override public Number fromString(String s) { return 0; }
        });
        VBox chartCard = new VBox(8, Ui.label("Pendapatan harian", "subtitle"), chart);
        chartCard.getStyleClass().add("card");

        top.getColumns().add(Ui.<Map.Entry<String, Integer>>textCol("Produk", Map.Entry::getKey, 220));
        top.getColumns().add(Ui.<Map.Entry<String, Integer>>numCol("Terjual", e -> e.getValue(), String::valueOf, 80));
        Ui.fitColumns(top);
        top.setPlaceholder(new Label("Belum ada data"));
        top.setPrefHeight(300);
        VBox topCard = new VBox(8, Ui.label("Produk terlaris", "subtitle"), top);
        HBox.setHgrow(topCard, Priority.ALWAYS);

        VBox payCard = new VBox(10, Ui.label("Per metode pembayaran", "subtitle"), paymentBox);
        payCard.getStyleClass().add("card");
        payCard.setPrefWidth(300);
        payCard.setMinWidth(300);
        payCard.setAlignment(Pos.TOP_LEFT);

        root.getChildren().addAll(head, stats, chartCard, new HBox(16, topCard, payCard));
    }

    private final StackPane wrapper = new StackPane();

    @Override
    public Parent root() { return wrapper; }

    @Override
    public void onShow() { load(); }

    private VBox stat(String title, Label value) {
        VBox box = new VBox(6, Ui.label(title, "muted"), value);
        box.getStyleClass().add("card");
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private void range(int daysBack) {
        to.setValue(LocalDate.now());
        from.setValue(LocalDate.now().minusDays(daysBack));
    }

    private void load() {
        LocalDate f = from.getValue() == null ? LocalDate.now() : from.getValue();
        LocalDate t = to.getValue() == null ? f : to.getValue();
        if (t.isBefore(f)) t = f;
        current = store.orders(f, t, false);
        Summary s = ReportService.summarize(current);

        revenue.setText(Money.format(s.revenue()));
        count.setText(String.valueOf(s.orderCount()));
        average.setText(Money.format(s.average()));
        items.setText(String.valueOf(s.itemsSold()));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM");
        for (LocalDate d = f; !d.isAfter(t); d = d.plusDays(1)) {
            series.getData().add(new XYChart.Data<>(d.format(fmt), s.daily().getOrDefault(d, 0L)));
        }
        chart.setCategoryGap(series.getData().size() > 14 ? 3 : 28);
        chart.getData().setAll(List.of(series));

        top.setItems(FXCollections.observableArrayList(s.topProducts()));

        paymentBox.getChildren().clear();
        if (s.byPayment().isEmpty()) paymentBox.getChildren().add(Ui.label("Belum ada data", "muted"));
        s.byPayment().forEach((method, amount) -> {
            HBox row = new HBox(Ui.label(method, "muted"), Ui.grow(), Ui.label(Money.format(amount), "product-name"));
            paymentBox.getChildren().add(row);
        });
    }

    private void export() {
        if (current.isEmpty()) {
            Ui.toast("Tidak ada transaksi untuk diekspor");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setInitialFileName("laporan-openkasir.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File file = fc.showSaveDialog(Ui.owner());
        if (file == null) return;
        List<Order> snapshot = current;
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                ReportService.exportCsv(snapshot, file.toPath());
                return null;
            }
        };
        task.setOnSucceeded(e -> Ui.toast("Laporan diekspor"));
        task.setOnFailed(e -> Ui.error("Gagal mengekspor: " + task.getException().getMessage()));
        Thread t = new Thread(task, "openkasir-export");
        t.setDaemon(true);
        t.start();
    }
}
