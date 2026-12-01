package id.openkasir.ui;

import id.openkasir.model.Cart;
import id.openkasir.model.Order;
import id.openkasir.model.OrderLine;
import id.openkasir.model.Product;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;

/** Layar kasir: pesanan ditahan & menu di kiri, detail pesanan & pembayaran di kanan. */
public class PosView implements View {
    private static final String[] THUMB_BG = {
        "#EEF4FF", "#ECFDF3", "#FFF4ED", "#F4F3FF", "#FEF3F2", "#FDF2FA", "#F0F9FF", "#FEFBE8"
    };
    private static final String[] THUMB_FG = {
        "#2F6FED", "#067647", "#B54708", "#5925DC", "#D92D20", "#C11574", "#026AA2", "#A15C07"
    };
    private static final DateTimeFormatter CARD_TIME = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm");

    private final Store store = Store.get();
    private final Cart cart = new Cart();
    private final Map<String, Image> imageCache = new HashMap<>();
    private final BorderPane root = new BorderPane();

    private final HBox heldStrip = new HBox(10);
    private final Button heldBtn;

    private final TextField search = new TextField();
    private final FlowPane chips = new FlowPane(8, 8);
    private final FlowPane grid = new FlowPane(12, 12);
    private String category = null;

    private final VBox cartBox = new VBox();
    private final Label itemCountLabel = Ui.label("0 item dipilih", "muted-small");
    private final TextField tableField = new TextField();
    private final TextField discountField = new TextField();
    private final Button applyDiscountBtn;
    private final Button payBtn;
    private final Label subtotalV = new Label();
    private final Label discountV = new Label();
    private final Label serviceV = new Label();
    private final Label taxV = new Label();
    private final Label totalV = Ui.label("", "total-label");
    private final HBox discountRow, serviceRow, taxRow;

    public PosView() {
        // ----- Kiri: pesanan ditahan + daftar menu -----
        heldBtn = Ui.button("Lihat Semua (0)", "btn-primary btn-pill", this::showHeld);
        HBox heldHeader = new HBox(10, Ui.label("Pesanan Ditahan", "section-title"), Ui.grow(), heldBtn);
        heldHeader.setAlignment(Pos.CENTER_LEFT);

        heldStrip.setAlignment(Pos.CENTER_LEFT);
        ScrollPane heldScroll = new ScrollPane(heldStrip);
        heldScroll.setFitToHeight(true);
        heldScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        heldScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        heldScroll.setMinHeight(88);
        heldScroll.setPrefHeight(92);

        search.setPromptText("Cari produk...");
        search.setPrefWidth(240);
        search.textProperty().addListener((o, a, b) -> renderProducts());
        HBox menuHeader = new HBox(10, Ui.label("Daftar Menu", "section-title"), Ui.grow(), search);
        menuHeader.setAlignment(Pos.CENTER_LEFT);

        grid.setPadding(new Insets(2));
        ScrollPane gridScroll = new ScrollPane(grid);
        gridScroll.setFitToWidth(true);
        VBox.setVgrow(gridScroll, Priority.ALWAYS);

        VBox left = new VBox(12, heldHeader, heldScroll, menuHeader, chips, gridScroll);

        // ----- Kanan: detail pesanan & ringkasan pembayaran -----
        Button clearBtn = Ui.button("Kosongkan", "btn-clear-link", this::clearCart);
        HBox head = new HBox(8, Ui.label("Detail Pesanan", "subtitle"), Ui.grow(), clearBtn);
        head.setAlignment(Pos.CENTER_LEFT);

        tableField.setPromptText("Meja / nama");
        tableField.setPrefWidth(145);
        HBox subHead = new HBox(8, itemCountLabel, Ui.grow(), tableField);
        subHead.setAlignment(Pos.CENTER_LEFT);

        ScrollPane cartScroll = new ScrollPane(cartBox);
        cartScroll.setFitToWidth(true);
        VBox.setVgrow(cartScroll, Priority.ALWAYS);

        discountRow = sumRow("Diskon", discountV);
        serviceRow = sumRow("Layanan", serviceV);
        taxRow = sumRow("Pajak", taxV);
        HBox totalRow = new HBox(Ui.label("Total", "subtitle"), Ui.grow(), totalV);
        totalRow.setAlignment(Pos.CENTER_LEFT);

        Separator sep = new Separator();
        VBox summary = new VBox(7,
                Ui.label("Ringkasan Pembayaran", "product-name"),
                sumRow("Subtotal", subtotalV),
                discountRow,
                serviceRow,
                taxRow,
                sep,
                totalRow);
        summary.getStyleClass().add("summary-box");

        discountField.setPromptText("Diskon");
        discountField.setAlignment(Pos.CENTER);
        discountField.setPrefWidth(0);
        discountField.setMaxWidth(Double.MAX_VALUE);
        discountField.setOnAction(e -> applyDiscount());
        HBox.setHgrow(discountField, Priority.ALWAYS);

        applyDiscountBtn = Ui.button("Terapkan", "btn-compact", this::applyDiscount);
        applyDiscountBtn.setPrefWidth(0);
        applyDiscountBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(applyDiscountBtn, Priority.ALWAYS);

        Button holdBtn = Ui.button("Tahan", "btn-compact", this::holdOrder);
        holdBtn.setPrefWidth(0);
        holdBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(holdBtn, Priority.ALWAYS);

        HBox promoRow = new HBox(8, discountField, applyDiscountBtn, holdBtn);
        promoRow.setAlignment(Pos.CENTER_LEFT);

        payBtn = Ui.button("Proses Pembayaran", "btn-primary btn-big", this::pay);
        payBtn.setMaxWidth(Double.MAX_VALUE);

        VBox right = new VBox(12, head, subHead, cartScroll, summary, promoRow, payBtn);
        right.getStyleClass().add("cart-panel");
        right.setPrefWidth(370);
        right.setMinWidth(370);
        right.setMaxWidth(370);

        root.setPadding(new Insets(18, 22, 18, 22));
        root.setCenter(left);
        root.setRight(right);
        BorderPane.setMargin(right, new Insets(0, 0, 0, 18));
    }

    @Override
    public Parent root() { return root; }

    @Override
    public void onShow() {
        rebuildChips();
        renderHeldStrip();
        renderProducts();
        renderCart();
    }

    // ---------- Pesanan Ditahan ----------

    private void renderHeldStrip() {
        heldStrip.getChildren().clear();
        List<Order> held = store.heldOrders();
        heldBtn.setText("Lihat Semua (" + held.size() + ")");
        if (held.isEmpty()) {
            VBox empty = new VBox(2,
                    Ui.label("Belum ada pesanan ditahan", "product-name"),
                    Ui.label("Klik Tahan di keranjang untuk menyimpan sementara", "muted-small"));
            empty.getStyleClass().add("held-card");
            empty.setAlignment(Pos.CENTER_LEFT);
            empty.setMinWidth(280);
            heldStrip.getChildren().add(empty);
            return;
        }
        for (Order o : held) {
            heldStrip.getChildren().add(heldCard(o));
        }
    }

    private Node heldCard(Order o) {
        Label time = Ui.label(o.getCreatedAt().format(CARD_TIME), "muted-small");
        Label status = Ui.label("Ditahan", "badge", "badge-low");
        HBox top = new HBox(8, time, Ui.grow(), status);
        top.setAlignment(Pos.CENTER_LEFT);

        String where = o.getTable().isEmpty() ? "Tanpa meja" : "Meja " + o.getTable();
        Label title = Ui.label(where, "product-name");

        Label meta = Ui.label(o.itemCount() + " item", "muted-small");
        Label total = Ui.label(Money.format(o.getTotal()), "product-price");
        HBox bottom = new HBox(8, meta, Ui.grow(), total);
        bottom.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(5, top, title, bottom);
        card.getStyleClass().add("held-card");
        card.setMinWidth(210);
        card.setPrefWidth(220);
        card.setOnMouseClicked(e -> resumeHeldOrder(o));
        return card;
    }

    private void resumeHeldOrder(Order sel) {
        if (!cart.isEmpty() && !Ui.confirm("Keranjang saat ini akan diganti. Lanjutkan?", "Lanjutkan")) {
            return;
        }
        cart.loadFrom(sel);
        tableField.setText(sel.getTable());
        discountField.setText(cart.getDiscountInput());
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
        int qtyInCart = cart.quantityOf(p);

        Node thumb = productThumb(p.getName(), p.getCategory(), p.getImagePath(), false);

        Label name = Ui.label(p.getName(), "product-name");
        name.setWrapText(true);
        Label cat = Ui.label(p.getCategory(), "muted-small");
        Label price = Ui.label(Money.format(p.getPrice()), "product-price");

        HBox priceRow = new HBox(6, price, Ui.grow());
        priceRow.setAlignment(Pos.CENTER_LEFT);
        if (p.isTrackStock()) {
            if (p.isOutOfStock()) priceRow.getChildren().add(Ui.label("Habis", "badge", "badge-out"));
            else if (p.isLowStock()) priceRow.getChildren().add(Ui.label("Sisa " + p.getStock(), "badge", "badge-low"));
            else priceRow.getChildren().add(Ui.label("Stok " + p.getStock(), "muted-small"));
        }

        VBox info = new VBox(2, name, cat, priceRow);
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox top = new HBox(10, thumb, info);
        top.setAlignment(Pos.CENTER_LEFT);

        Button minus = new Button("-");
        minus.getStyleClass().add("btn-stepper");
        minus.setDisable(qtyInCart == 0);
        minus.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> e.consume());
        minus.setOnAction(e -> decrementFromCard(p));

        Label qtyLbl = Ui.label(String.valueOf(qtyInCart), "product-name");
        qtyLbl.setMaxWidth(Double.MAX_VALUE);
        qtyLbl.setAlignment(Pos.CENTER);
        HBox.setHgrow(qtyLbl, Priority.ALWAYS);

        Button plus = new Button("+");
        plus.getStyleClass().add(qtyInCart > 0 ? "btn-stepper-active" : "btn-stepper");
        plus.setDisable(p.isOutOfStock());
        plus.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> e.consume());
        plus.setOnAction(e -> addToCart(p));

        HBox stepper = new HBox(6, minus, qtyLbl, plus);
        stepper.setAlignment(Pos.CENTER);

        VBox box = new VBox(10, top, stepper);
        box.getStyleClass().add("product-card");
        if (qtyInCart > 0) box.getStyleClass().add("product-card-active");
        if (p.isOutOfStock()) box.getStyleClass().add("disabled-card");
        box.setPrefWidth(256);
        box.setMinWidth(230);
        box.setOnMouseClicked(e -> addToCart(p));
        return box;
    }

    private Node productThumb(String name, String key, String imagePath, boolean small) {
        double size = small ? 42 : 56;
        Image img = loadProductImage(imagePath);
        if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
            ImageView iv = new ImageView(img);
            double minSide = Math.min(img.getWidth(), img.getHeight());
            double x = (img.getWidth() - minSide) / 2.0;
            double y = (img.getHeight() - minSide) / 2.0;
            iv.setViewport(new Rectangle2D(x, y, minSide, minSide));
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            iv.setSmooth(true);
            Rectangle clip = new Rectangle(size, size);
            clip.setArcWidth(14);
            clip.setArcHeight(14);
            iv.setClip(clip);
            StackPane wrap = new StackPane(iv);
            wrap.getStyleClass().add(small ? "cart-thumb" : "product-thumb");
            return wrap;
        }
        int idx = Math.abs((key == null ? "" : key).hashCode()) % THUMB_BG.length;
        String initials = thumbInitials(name);
        Label l = new Label(initials);
        l.setStyle("-fx-font-weight: bold; -fx-font-size: " + (small ? "13px" : "16px")
                + "; -fx-text-fill: " + THUMB_FG[idx] + ";");
        StackPane thumb = new StackPane(l);
        thumb.getStyleClass().add(small ? "cart-thumb" : "product-thumb");
        thumb.setStyle("-fx-background-color: " + THUMB_BG[idx] + ";");
        return thumb;
    }

    private Image loadProductImage(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) return null;
        if (imageCache.containsKey(imagePath)) return imageCache.get(imagePath);
        try {
            String uri = null;
            if (imagePath.startsWith("/")) {
                URL res = PosView.class.getResource(imagePath);
                if (res != null) uri = res.toExternalForm();
            } else {
                Path p = Path.of(imagePath);
                if (Files.exists(p)) uri = p.toUri().toString();
            }
            if (uri != null) {
                Image img = new Image(uri, false);
                if (!img.isError()) {
                    imageCache.put(imagePath, img);
                    return img;
                }
            }
        } catch (Exception ignored) {
        }
        imageCache.put(imagePath, null);
        return null;
    }

    private static String thumbInitials(String name) {
        if (name == null || name.isBlank()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }

    private void addToCart(Product p) {
        if (!p.hasEnough(cart.quantityOf(p) + 1)) {
            Ui.toast("Stok " + p.getName() + " tidak cukup");
            return;
        }
        cart.add(p);
        renderProducts();
        renderCart();
    }

    private void decrementFromCard(Product p) {
        for (OrderLine line : cart.getLines()) {
            if (line.getProductId().equals(p.getId())) {
                cart.changeQty(line, -1);
                renderProducts();
                renderCart();
                return;
            }
        }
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

        int totalItems = cart.getLines().stream().mapToInt(OrderLine::getQty).sum();
        itemCountLabel.setText(totalItems + " item dipilih");

        Cart.Totals t = cart.totals(store.settings());
        subtotalV.setText(Money.format(t.subtotal()));
        discountV.setText("-" + Money.format(t.discount()));
        serviceV.setText(Money.format(t.service()));
        taxV.setText(Money.format(t.tax()));
        totalV.setText(Money.format(t.total()));
        toggleRow(discountRow, t.discount() > 0);
        toggleRow(serviceRow, t.service() > 0);
        toggleRow(taxRow, t.tax() > 0);

        applyDiscountBtn.setText(t.discount() > 0 ? "Terpasang" : "Terapkan");
        payBtn.setText(cart.isEmpty() ? "Proses Pembayaran" : "Proses Pembayaran · " + Money.format(t.total()));
        payBtn.setDisable(cart.isEmpty());
        renderHeldStrip();
    }

    private Node cartRow(OrderLine line) {
        Optional<Product> prod = store.findProduct(line.getProductId());
        String cat = prod.map(Product::getCategory).orElse(line.getName());
        String imgPath = prod.map(Product::getImagePath).orElse("");
        Node thumb = productThumb(line.getName(), cat, imgPath, true);

        Label name = Ui.label(line.getName(), "product-name");
        name.setWrapText(true);
        Label unit = Ui.label(line.getQty() + " item · " + Money.format(line.getPrice()), "muted-small");
        VBox info = new VBox(2, name, unit);
        HBox.setHgrow(info, Priority.ALWAYS);
        info.setMaxWidth(Double.MAX_VALUE);

        Button minus = Ui.button("-", "btn-qty", () -> {
            cart.changeQty(line, -1);
            renderProducts();
            renderCart();
        });
        Button plus = Ui.button("+", "btn-qty", () -> {
            Optional<Product> p = store.findProduct(line.getProductId());
            if (p.isPresent() && !p.get().hasEnough(line.getQty() + 1)) {
                Ui.toast("Stok " + line.getName() + " tidak cukup");
                return;
            }
            cart.changeQty(line, 1);
            renderProducts();
            renderCart();
        });
        HBox qtyBox = new HBox(4, minus, plus);
        qtyBox.setAlignment(Pos.CENTER_RIGHT);

        Label sub = Ui.label(Money.format(line.getSubtotal()), "product-name");
        VBox rightCol = new VBox(4, sub, qtyBox);
        rightCol.setAlignment(Pos.CENTER_RIGHT);
        rightCol.setMinWidth(88);

        HBox row = new HBox(10, thumb, info, rightCol);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("cart-row");
        return row;
    }

    // ---------- Aksi ----------

    private void applyDiscount() {
        if (cart.isEmpty() && !discountField.getText().isBlank()) {
            Ui.toast("Tambahkan item terlebih dahulu");
            return;
        }
        try {
            cart.setDiscountInput(discountField.getText());
            renderCart();
        } catch (IllegalArgumentException ex) {
            Ui.error(ex.getMessage());
        }
    }

    private void holdOrder() {
        if (cart.isEmpty()) return;
        store.hold(cart, tableField.getText().trim());
        cart.clear();
        tableField.clear();
        discountField.clear();
        renderProducts();
        renderCart();
        Ui.toast("Pesanan ditahan");
    }

    private void clearCart() {
        if (cart.isEmpty()) return;
        if (Ui.confirm("Kosongkan keranjang?", "Kosongkan")) {
            cart.clear();
            tableField.clear();
            discountField.clear();
            renderProducts();
            renderCart();
        }
    }

    private void pay() {
        if (cart.isEmpty()) return;
        Optional<Order> result = PaymentDialog.show(cart, tableField.getText().trim());
        if (result.isPresent()) {
            cart.clear();
            tableField.clear();
            discountField.clear();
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
            discountField.setText(cart.getDiscountInput());
            renderProducts();
            renderCart();
        });
        d.showAndWait();
    }
}
