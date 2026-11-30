package id.openkasir.ui;

import id.openkasir.model.Product;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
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
import javafx.stage.FileChooser;

public class ProductsView implements View {
    private final Store store = Store.get();
    private final VBox root = new VBox(14);
    private final ObservableList<Product> items = FXCollections.observableArrayList();
    private final FilteredList<Product> filtered = new FilteredList<>(items, p -> true);
    private final TableView<Product> table = new TableView<>();
    private final TextField search = new TextField();

    public ProductsView() {
        root.setPadding(new Insets(24));

        search.setPromptText("Cari produk atau kategori...");
        search.setPrefWidth(300);
        search.textProperty().addListener((o, a, b) -> {
            String q = b.trim().toLowerCase();
            filtered.setPredicate(p -> q.isEmpty() || p.getName().toLowerCase().contains(q)
                    || p.getCategory().toLowerCase().contains(q));
        });
        HBox head = new HBox(10, Ui.label("Produk", "title"), Ui.grow(), search,
                Ui.button("Tambah produk", "btn-primary", this::add));
        head.setAlignment(Pos.CENTER_LEFT);

        table.getColumns().add(Ui.<Product>textCol("Nama", Product::getName, 240));
        table.getColumns().add(Ui.<Product>textCol("Kategori", Product::getCategory, 140));
        table.getColumns().add(Ui.<Product>numCol("Harga", Product::getPrice, Money::format, 120));
        table.getColumns().add(Ui.<Product>textCol("Stok", p -> p.isTrackStock() ? String.valueOf(p.getStock()) : "Tidak dilacak", 110));
        table.getColumns().add(Ui.<Product>textCol("Status", p ->
                !p.isTrackStock() ? "-" : p.isOutOfStock() ? "Habis" : p.isLowStock() ? "Menipis" : "Aman", 100));
        Ui.fitColumns(table);
        SortedList<Product> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.setPlaceholder(new Label("Belum ada produk"));
        table.setRowFactory(tv -> {
            TableRow<Product> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) edit(row.getItem());
            });
            return row;
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        Button editBtn = Ui.button("Ubah", "", () -> edit(table.getSelectionModel().getSelectedItem()));
        Button delBtn = Ui.button("Hapus", "btn-danger", this::delete);
        root.getChildren().addAll(head, table, new HBox(8, editBtn, delBtn));
    }

    @Override
    public Parent root() { return root; }

    @Override
    public void onShow() { items.setAll(store.products()); }

    private void add() {
        form(null).ifPresent(p -> {
            store.saveProduct(p);
            onShow();
        });
    }

    private void edit(Product p) {
        if (p == null) {
            Ui.toast("Pilih produk dulu");
            return;
        }
        form(p).ifPresent(x -> {
            store.saveProduct(x);
            onShow();
        });
    }

    private void delete() {
        Product p = table.getSelectionModel().getSelectedItem();
        if (p == null) {
            Ui.toast("Pilih produk dulu");
            return;
        }
        if (Ui.confirm("Hapus produk \"" + p.getName() + "\"? Riwayat transaksi tidak ikut terhapus.", "Hapus")) {
            store.deleteProduct(p);
            onShow();
        }
    }

    /** Form tambah / ubah. Mengembalikan produk baru atau produk yang sudah diubah. */
    private Optional<Product> form(Product existing) {
        Dialog<Product> d = new Dialog<>();
        Ui.style(d);
        d.setTitle(existing == null ? "Tambah produk" : "Ubah produk");

        TextField name = new TextField(existing == null ? "" : existing.getName());
        ComboBox<String> category = new ComboBox<>(FXCollections.observableArrayList(store.categories()));
        category.setEditable(true);
        category.setValue(existing == null ? "" : existing.getCategory());
        TextField price = Ui.moneyField("0");
        if (existing != null) price.setText(String.valueOf(existing.getPrice()));
        CheckBox track = new CheckBox("Lacak stok produk ini");
        track.setSelected(existing != null && existing.isTrackStock());
        TextField stock = Ui.intField("0", false);
        stock.setText(existing == null ? "0" : String.valueOf(existing.getStock()));
        TextField minStock = Ui.intField("0", false);
        minStock.setText(existing == null ? "5" : String.valueOf(existing.getMinStock()));
        stock.disableProperty().bind(track.selectedProperty().not());
        minStock.disableProperty().bind(track.selectedProperty().not());

        String[] selectedImg = {existing == null ? "" : existing.getImagePath()};
        Label imgLabel = Ui.label(selectedImg[0].isEmpty() ? "Belum ada foto" : Path.of(selectedImg[0]).getFileName().toString(), "muted-small");
        imgLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(imgLabel, Priority.ALWAYS);
        Button pickImg = Ui.button("Pilih Foto", "", () -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Pilih Foto Produk");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Gambar", "*.png", "*.jpg", "*.jpeg", "*.webp", "*.gif"));
            File f = fc.showOpenDialog(Ui.owner());
            if (f != null) {
                try {
                    String fn = f.getName();
                    String ext = fn.contains(".") ? fn.substring(fn.lastIndexOf('.')) : ".jpg";
                    Path target = store.dataDir().resolve("images").resolve(UUID.randomUUID() + ext);
                    Files.createDirectories(target.getParent());
                    Files.copy(f.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
                    selectedImg[0] = target.toString();
                    imgLabel.setText(fn);
                } catch (IOException ex) {
                    Ui.error("Gagal menyalin foto: " + ex.getMessage());
                }
            }
        });
        Button clearImg = Ui.button("Hapus", "btn-ghost", () -> {
            selectedImg[0] = "";
            imgLabel.setText("Belum ada foto");
        });
        HBox imgRow = new HBox(8, imgLabel, pickImg, clearImg);
        imgRow.setAlignment(Pos.CENTER_LEFT);

        Label error = Ui.label("", "danger-text");

        GridPane g = Ui.form();
        Ui.formRow(g, 0, "Nama", name);
        Ui.formRow(g, 1, "Kategori", category);
        Ui.formRow(g, 2, "Harga (Rp)", price);
        Ui.formRow(g, 3, "Foto", imgRow);
        g.add(track, 1, 4);
        Ui.formRow(g, 5, "Stok saat ini", stock);
        Ui.formRow(g, 6, "Peringatan menipis", minStock);
        g.add(error, 1, 7);
        VBox body = new VBox(g);
        body.setPadding(new Insets(8));
        d.getDialogPane().setContent(body);

        ButtonType save = new ButtonType("Simpan", ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, save);
        d.getDialogPane().lookupButton(save).getStyleClass().add("btn-primary");

        Product[] out = {null};
        d.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, ev -> {
            try {
                boolean tracked = track.isSelected();
                int st = Ui.intValue(stock, 0);
                int min = Ui.intValue(minStock, 0);
                String cat = category.getEditor().getText();
                if (existing == null) {
                    out[0] = new Product(name.getText(), cat, Ui.moneyValue(price), tracked, st, min);
                    out[0].setImagePath(selectedImg[0]);
                } else {
                    existing.setName(name.getText());
                    existing.setCategory(cat);
                    existing.setPrice(Ui.moneyValue(price));
                    existing.setTrackStock(tracked);
                    if (tracked) existing.setStock(st);
                    existing.setMinStock(min);
                    existing.setImagePath(selectedImg[0]);
                    out[0] = existing;
                }
            } catch (IllegalArgumentException ex) {
                ev.consume();
                error.setText(ex.getMessage());
            }
        });
        d.setResultConverter(bt -> bt == save ? out[0] : null);
        return d.showAndWait();
    }
}
