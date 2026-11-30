package id.openkasir.ui;

import id.openkasir.model.Cart;
import id.openkasir.model.Order;
import id.openkasir.model.OrderLine;
import id.openkasir.model.Product;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.*;

/** Layar kasir: pilih produk di kiri, keranjang dan pembayaran di kanan. */
public class PosView implements View {
    private final Store store = Store.get();
    private final Cart cart = new Cart();
    private final BorderPane root = new BorderPane();

    private final TextField search = new TextField();
    private final FlowPane chips = new FlowPane(8, 8);
    private final FlowPane grid = new FlowPane(10, 10);
    private String category = null;

    private final VBox cartBox = new VBox();
    private final TextField tableField = new TextField();
    private final Button heldBtn;
    private final Button payBtn;
    private final Label subtotalV = new Label();
    private final Label discountV = new Label();
    private final Label serviceV = new Label();
    private final Label taxV = new Label();
    private final Label totalV = Ui.label("", "total-label");
    private final HBox discountRow, serviceRow, taxRow;

    public PosView() {
        // ----- Kiri: produk -----
        search.setPromptText("Cari produk...");
        search.textProperty().addListener((o, a, b) -> renderProducts());
        grid.setPadding(new Insets(2));
        ScrollPane gridScroll = new ScrollPane(grid);
        gridScroll.setFitToWidth(true);
        VBox.setVgrow(gridScroll, Priority.ALWAYS);
        VBox left = new VBox(12, search, chips, gridScroll);

        // ----- Kanan: keranjang -----
        tableField.setPromptText("Meja / nama");
        tableField.setPrefWidth(130);
        heldBtn = Ui.button("Ditahan (0)", "btn-ghost", this::showHeld);
        HBox head = new HBox(8, Ui.label("Pesanan", "subtitle"), Ui.grow(), tableField);
        head.setAlignment(Pos.CENTER_LEFT);

        ScrollPane cartScroll = new ScrollPane(cartBox);
        cartScroll.setFitToWidth(true);
        VBox.setVgrow(cartScroll, Priority.ALWAYS);

        discountRow = sumRow("Diskon", discountV);
        serviceRow = sumRow("Layanan", serviceV);
        taxRow = sumRow("Pajak", taxV);
        HBox totalRow = new HBox(Ui.label("Total", "subtitle"), Ui.grow(), totalV);
        totalRow.setAlignment(Pos.CENTER_LEFT);
        VBox summary = new VBox(6, sumRow("Subtotal", subtotalV), discountRow, serviceRow, taxRow, totalRow);

        Button discountBtn = Ui.button("Diskon", "", this::askDiscount);
        Button holdBtn = Ui.button("Tahan", "", this::holdOrder);
        Button clearBtn = Ui.button("Kosongkan", "btn-danger", this::clearCart);
        for (Button b : List.of(discountBtn, holdBtn, clearBtn)) {
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
        }
        HBox actions = new HBox(8, discountBtn, holdBtn, clearBtn);

        payBtn = Ui.button("Bayar", "btn-primary btn-big", this::pay);
        payBtn.setMaxWidth(Double.MAX_VALUE);

        VBox right = new VBox(12, head, heldBtn, cartScroll, summary, actions, payBtn);
        right.getStyleClass().add("card");
        right.setPrefWidth(380);
        right.setMinWidth(380);
        right.setMaxWidth(380);

        root.setPadding(new Insets(20));
        root.setCenter(left);
        root.setRight(right);
        BorderPane.setMargin(right, new Insets(0, 0, 0, 16));
    }

    @Override
    public Parent root() { return root; }

    @Override
    public void onShow() {
        rebuildChips();
        renderProducts();
        renderCart();
    }

    // ---------- Produk ----------

    private void rebuildChips() {
        List<String> cats = store.categories();
        if (category != null && !cats.contains(category)) category = null;
        chips.getChildren().clear();
        chips.getChildren().add(chip("Semua", null));
        for (String c : cats) chips.getChildren().add(chip(c, c));
    }

    private Button chip(String text, String value) {
        Button b = new Button(text);
        b.getStyleClass().add("chip");
        boolean active = (value == null && category == null) || (value != null && value.equals(category));
        if (active) b.getStyleClass().add("chip-active");
        b.setOnAction(e -> {
            category = value;
            rebuildChips();
            renderProducts();
        });
        return b;
    }

    private void renderProducts() {
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        grid.getChildren().clear();
        for (Product p : store.products()) {
            if (category != null && !category.equals(p.getCategory())) continue;
            if (!q.isEmpty() && !p.getName().toLowerCase().contains(q)) continue;
            grid.getChildren().add(card(p));
        }
        if (grid.getChildren().isEmpty()) {
            grid.getChildren().add(Ui.label("Produk tidak ditemukan", "muted"));
        }
    }

    private Node card(Product p) {
        Label name = Ui.label(p.getName(), "product-name");
        name.setWrapText(true);
        HBox meta = new HBox(6, Ui.label(Money.format(p.getPrice()), "product-price"), Ui.grow());
        meta.setAlignment(Pos.CENTER_LEFT);
        if (p.isTrackStock()) {
            if (p.isOutOfStock()) meta.getChildren().add(Ui.label("Habis", "badge", "badge-out"));
            else if (p.isLowStock()) meta.getChildren().add(Ui.label("Sisa " + p.getStock(), "badge", "badge-low"));
            else meta.getChildren().add(Ui.label("Stok " + p.getStock(), "muted-small"));
        }
        VBox box = new VBox(10, name, meta);
        box.getStyleClass().add("product-card");
        box.setPrefSize(172, 92);
        box.setMinSize(172, 92);
        if (p.isOutOfStock()) box.getStyleClass().add("disabled-card");
        box.setOnMouseClicked(e -> addToCart(p));
        return box;
    }

    private void addToCart(Product p) {
        if (!p.hasEnough(cart.quantityOf(p) + 1)) {
            Ui.toast("Stok " + p.getName() + " tidak cukup");
            return;
        }
        cart.add(p);
        renderCart();
    }

    // ---------- Keranjang ----------

    private HBox sumRow(String title, Label value) {
        HBox row = new HBox(Ui.label(title, "muted"), Ui.grow(), value);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void toggleRow(HBox row, boolean show) {
        row.setVisible(show);
        row.setManaged(show);
    }

    private void renderCart() {
        cartBox.getChildren().clear();
        if (cart.isEmpty()) {
            Label empty = Ui.label("Belum ada item. Klik produk untuk menambah.", "muted");
            empty.setPadding(new Insets(16, 0, 0, 0));
            cartBox.getChildren().add(empty);
        }
        for (OrderLine line : cart.getLines()) cartBox.getChildren().add(cartRow(line));

        Cart.Totals t = cart.totals(store.settings());
        subtotalV.setText(Money.format(t.subtotal()));
        discountV.setText("-" + Money.format(t.discount()));
        serviceV.setText(Money.format(t.service()));
        taxV.setText(Money.format(t.tax()));
        totalV.setText(Money.format(t.total()));
        toggleRow(discountRow, t.discount() > 0);
        toggleRow(serviceRow, t.service() > 0);
        toggleRow(taxRow, t.tax() > 0);
        payBtn.setText(cart.isEmpty() ? "Bayar" : "Bayar  " + Money.format(t.total()));
        payBtn.setDisable(cart.isEmpty());
        heldBtn.setText("Ditahan (" + store.heldOrders().size() + ")");
    }

    private Node cartRow(OrderLine line) {
        Label name = Ui.label(line.getName(), "product-name");
        name.setWrapText(true);
        VBox info = new VBox(2, name, Ui.label(Money.format(line.getPrice()), "muted-small"));
        HBox.setHgrow(info, Priority.ALWAYS);
        info.setMaxWidth(Double.MAX_VALUE);

        Button minus = Ui.button("-", "btn-qty", () -> { cart.changeQty(line, -1); renderCart(); });
        Button plus = Ui.button("+", "btn-qty", () -> {
            Optional<Product> p = store.findProduct(line.getProductId());
            if (p.isPresent() && !p.get().hasEnough(line.getQty() + 1)) {
                Ui.toast("Stok " + line.getName() + " tidak cukup");
                return;
            }
            cart.changeQty(line, 1);
            renderCart();
        });
        Label qty = Ui.label(String.valueOf(line.getQty()), "product-name");
        qty.setMinWidth(24);
        qty.setAlignment(Pos.CENTER);
        HBox qtyBox = new HBox(6, minus, qty, plus);
        qtyBox.setAlignment(Pos.CENTER);

        Label sub = Ui.label(Money.format(line.getSubtotal()), "product-name");
        sub.setMinWidth(84);
        sub.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(10, info, qtyBox, sub);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("cart-row");
        return row;
    }

    // ---------- Aksi ----------

    private void askDiscount() {
        if (cart.isEmpty()) return;
        Optional<String> in = Ui.prompt("Diskon", "Nominal (5000) atau persen (10%):", cart.getDiscountInput());
        in.ifPresent(text -> {
            try {
                cart.setDiscountInput(text);
                renderCart();
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });
    }

    private void holdOrder() {
        if (cart.isEmpty()) return;
        store.hold(cart, tableField.getText().trim());
        cart.clear();
        tableField.clear();
        renderCart();
        Ui.toast("Pesanan ditahan");
    }

    private void clearCart() {
        if (cart.isEmpty()) return;
        if (Ui.confirm("Kosongkan keranjang?", "Kosongkan")) {
            cart.clear();
            tableField.clear();
            renderCart();
        }
    }

    private void pay() {
        if (cart.isEmpty()) return;
        Optional<Order> result = PaymentDialog.show(cart, tableField.getText().trim());
        if (result.isPresent()) {
            cart.clear();
            tableField.clear();
            renderProducts();
            renderCart();
            ReceiptDialog.show(result.get(), true);
        }
    }

    private void showHeld() {
        List<Order> held = store.heldOrders();
        if (held.isEmpty()) {
            Ui.toast("Tidak ada pesanan yang ditahan");
            return;
        }
        Dialog<ButtonType> d = new Dialog<>();
        Ui.style(d);
        d.setTitle("Pesanan ditahan");
        ListView<Order> list = new ListView<>(FXCollections.observableArrayList(held));
        list.getSelectionModel().selectFirst();
        list.setPrefSize(440, 280);
        DateTimeFormatter hm = DateTimeFormatter.ofPattern("HH:mm");
        list.setCellFactory(v -> new ListCell<Order>() {
            @Override
            protected void updateItem(Order o, boolean empty) {
                super.updateItem(o, empty);
                if (empty || o == null) {
                    setText(null);
                    return;
                }
                String where = o.getTable().isEmpty() ? "Tanpa meja" : "Meja " + o.getTable();
                setText(where + "  ·  " + o.itemCount() + " item  ·  " + Money.format(o.getTotal())
                        + "  ·  " + o.getCreatedAt().format(hm));
            }
        });
        ButtonType resume = new ButtonType("Lanjutkan", ButtonData.OK_DONE);
        ButtonType delete = new ButtonType("Hapus", ButtonData.LEFT);
        d.getDialogPane().getButtonTypes().addAll(delete, ButtonType.CLOSE, resume);
        d.getDialogPane().setContent(list);
        ((Button) d.getDialogPane().lookupButton(resume)).getStyleClass().add("btn-primary");

        d.getDialogPane().lookupButton(delete).addEventFilter(ActionEvent.ACTION, ev -> {
            ev.consume();
            Order sel = list.getSelectionModel().getSelectedItem();
            if (sel != null && Ui.confirm("Hapus pesanan yang ditahan ini?", "Hapus")) {
                store.discardHeld(sel);
                list.getItems().remove(sel);
                renderCart();
                if (list.getItems().isEmpty()) d.close();
            }
        });
        d.getDialogPane().lookupButton(resume).addEventFilter(ActionEvent.ACTION, ev -> {
            Order sel = list.getSelectionModel().getSelectedItem();
            if (sel == null) {
                ev.consume();
                return;
            }
            if (!cart.isEmpty() && !Ui.confirm("Keranjang saat ini akan diganti. Lanjutkan?", "Lanjutkan")) {
                ev.consume();
                return;
            }
            cart.loadFrom(sel);
            tableField.setText(sel.getTable());
            renderCart();
        });
        d.showAndWait();
    }
}
