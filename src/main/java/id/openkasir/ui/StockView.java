package id.openkasir.ui;

import id.openkasir.exception.OutOfStockException;
import id.openkasir.model.Product;
import id.openkasir.model.StockMovement;
import id.openkasir.service.Store;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class StockView implements View {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final Store store = Store.get();
    private final VBox root = new VBox(14);
    private final TableView<Product> table = new TableView<>();
    private final TableView<StockMovement> history = new TableView<>();
    private final CheckBox onlyLow = new CheckBox("Hanya yang menipis / habis");
    private final Label summary = Ui.label("", "muted");

    public StockView() {
        root.setPadding(new Insets(24));

        onlyLow.selectedProperty().addListener((o, a, b) -> loadProducts());
        HBox head = new HBox(16, Ui.label("Stok", "title"), summary, Ui.grow(), onlyLow,
                Ui.button("Ubah stok", "btn-primary", this::adjust));
        head.setAlignment(Pos.CENTER_LEFT);

        table.getColumns().add(Ui.<Product>textCol("Produk", Product::getName, 220));
        table.getColumns().add(Ui.<Product>textCol("Kategori", Product::getCategory, 130));
        table.getColumns().add(Ui.<Product>numCol("Stok", Product::getStock, String::valueOf, 80));
        table.getColumns().add(Ui.<Product>numCol("Minimum", Product::getMinStock, String::valueOf, 80));
        table.getColumns().add(Ui.<Product>textCol("Status", p ->
                p.isOutOfStock() ? "Habis" : p.isLowStock() ? "Menipis" : "Aman", 100));
        Ui.fitColumns(table);
        table.setPlaceholder(new Label("Tidak ada produk dengan stok dilacak"));
        table.setRowFactory(tv -> {
            TableRow<Product> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) adjust();
            });
            return row;
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        history.getColumns().add(Ui.<StockMovement>textCol("Waktu", m -> m.getTime().format(TIME), 110));
        history.getColumns().add(Ui.<StockMovement>textCol("Produk", StockMovement::getProductName, 200));
        history.getColumns().add(Ui.<StockMovement>numCol("Perubahan", StockMovement::getDelta,
                v -> (v > 0 ? "+" : "") + v, 90));
        history.getColumns().add(Ui.<StockMovement>textCol("Alasan", StockMovement::getReason, 200));
        history.getColumns().add(Ui.<StockMovement>textCol("Oleh", StockMovement::getUser, 110));
        Ui.fitColumns(history);
        history.setPlaceholder(new Label("Belum ada pergerakan stok"));
        history.setPrefHeight(230);

        root.getChildren().addAll(head, table, Ui.label("Riwayat pergerakan stok", "subtitle"), history);
    }

    @Override
    public Parent root() { return root; }

    @Override
    public void onShow() {
        loadProducts();
        history.setItems(FXCollections.observableArrayList(
                store.movements().stream().limit(200).collect(Collectors.toList())));
    }

    private void loadProducts() {
        List<Product> tracked = store.products().stream().filter(Product::isTrackStock).collect(Collectors.toList());
        long low = tracked.stream().filter(Product::isLowStock).count();
        long out = tracked.stream().filter(Product::isOutOfStock).count();
        summary.setText(low + " menipis  ·  " + out + " habis");
        table.setItems(FXCollections.observableArrayList(tracked.stream()
                .filter(p -> !onlyLow.isSelected() || p.isLowStock() || p.isOutOfStock())
                .collect(Collectors.toList())));
    }

    private void adjust() {
        Product p = table.getSelectionModel().getSelectedItem();
        if (p == null) {
            Ui.toast("Pilih produk dulu");
            return;
        }
        Dialog<ButtonType> d = new Dialog<>();
        Ui.style(d);
        d.setTitle("Ubah stok");

        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(
                "Tambah stok", "Kurangi stok", "Set jumlah (opname)"));
        type.getSelectionModel().selectFirst();
        TextField qty = Ui.intField("Jumlah", false);
        ComboBox<String> reason = new ComboBox<>(FXCollections.observableArrayList(
                "Restock", "Rusak / kadaluarsa", "Koreksi stok", "Stock opname"));
        reason.setEditable(true);
        reason.getSelectionModel().selectFirst();
        Label error = Ui.label("", "danger-text");

        GridPane g = Ui.form();
        Ui.formRow(g, 0, "Produk", Ui.label(p.getName() + "  (stok " + p.getStock() + ")", "product-name"));
        Ui.formRow(g, 1, "Jenis", type);
        Ui.formRow(g, 2, "Jumlah", qty);
        Ui.formRow(g, 3, "Alasan", reason);
        g.add(error, 1, 4);
        VBox body = new VBox(g);
        body.setPadding(new Insets(8));
        d.getDialogPane().setContent(body);

        ButtonType save = new ButtonType("Simpan", ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);
        d.getDialogPane().lookupButton(save).getStyleClass().add("btn-primary");
        d.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, ev -> {
            try {
                if (qty.getText().isBlank()) throw new IllegalArgumentException("Jumlah wajib diisi");
                int n = Ui.intValue(qty, 0);
                int mode = type.getSelectionModel().getSelectedIndex();
                int delta = mode == 0 ? n : mode == 1 ? -n : n - p.getStock();
                if (delta == 0) throw new IllegalArgumentException("Tidak ada perubahan stok");
                String why = reason.getEditor().getText().isBlank() ? "Penyesuaian" : reason.getEditor().getText().trim();
                store.adjustStock(p, delta, why);
            } catch (IllegalArgumentException | OutOfStockException ex) {
                ev.consume();
                error.setText(ex.getMessage());
            }
        });
        if (d.showAndWait().filter(b -> b == save).isPresent()) onShow();
    }
}
