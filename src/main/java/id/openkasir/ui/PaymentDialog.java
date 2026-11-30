package id.openkasir.ui;

import id.openkasir.exception.InvalidPaymentException;
import id.openkasir.exception.OutOfStockException;
import id.openkasir.model.Cart;
import id.openkasir.model.Order;
import id.openkasir.payment.*;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Dialog pembayaran. Menampilkan total; untuk tunai ada input uang diterima dan kembalian
 * otomatis, untuk QRIS / transfer bank cukup tekan Selesai setelah penjual mengonfirmasi.
 */
public final class PaymentDialog {
    private PaymentDialog() {}

    public static Optional<Order> show(Cart cart, String table) {
        Store store = Store.get();
        long total = cart.totals(store.settings()).total();
        List<PaymentMethod> methods = List.of(new CashPayment(), new QrisPayment(), new BankTransferPayment());
        PaymentMethod[] selected = {methods.get(0)};
        Order[] result = {null};

        Dialog<Order> d = new Dialog<>();
        Ui.style(d);
        d.setTitle("Pembayaran");

        // Total
        VBox totalBox = new VBox(2, Ui.label("Total tagihan", "muted"), Ui.label(Money.format(total), "big-total"));

        // Metode
        ToggleGroup group = new ToggleGroup();
        HBox segment = new HBox(8);
        for (PaymentMethod m : methods) {
            ToggleButton b = new ToggleButton(m.getName());
            b.getStyleClass().add("segment");
            b.setToggleGroup(group);
            b.setUserData(m);
            segment.getChildren().add(b);
        }
        group.selectToggle(group.getToggles().get(0));
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) old.setSelected(true);
        });

        // Tunai
        TextField tendered = Ui.moneyField("Uang diterima");
        tendered.setStyle("-fx-font-size: 20px;");
        FlowPane quick = new FlowPane(8, 8);
        Label changeLabel = Ui.label("", "change-ok");
        VBox cashBox = new VBox(12, Ui.label("Uang diterima", "muted"), tendered, quick, changeLabel);

        quick.getChildren().add(Ui.button("Uang Pas", "chip", () -> tendered.setText(String.valueOf(total))));
        TreeSet<Long> suggestions = new TreeSet<>();
        for (long denom : new long[]{5000, 10000, 20000, 50000, 100000}) {
            long up = ((total + denom - 1) / denom) * denom;
            if (up > total) suggestions.add(up);
        }
        int shown = 0;
        for (long s : suggestions) {
            if (shown++ >= 3) break;
            quick.getChildren().add(Ui.button(Money.format(s), "chip", () -> tendered.setText(String.valueOf(s))));
        }

        // Non-tunai
        Label note = new Label("Terima pembayaran di HP / rekening toko, pastikan nominal "
                + Money.format(total) + " sudah masuk, lalu tekan Selesai.");
        note.setWrapText(true);
        VBox otherBox = new VBox(note);
        otherBox.getStyleClass().add("note-box");

        VBox body = new VBox(18, totalBox, segment, cashBox);
        body.setPadding(new Insets(8));
        body.setPrefWidth(440);
        d.getDialogPane().setContent(body);

        ButtonType finish = new ButtonType("Selesai", ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, finish);
        Button finishBtn = (Button) d.getDialogPane().lookupButton(finish);
        finishBtn.getStyleClass().add("btn-primary");

        Runnable update = () -> {
            PaymentMethod m = selected[0];
            if (m.requiresTendered()) {
                long paid = Ui.moneyValue(tendered);
                if (paid >= total) {
                    changeLabel.getStyleClass().setAll("label", "change-ok");
                    changeLabel.setText("Kembalian  " + Money.format(paid - total));
                } else {
                    changeLabel.getStyleClass().setAll("label", "change-bad");
                    changeLabel.setText(paid == 0 ? "Kembalian  Rp 0" : "Kurang  " + Money.format(total - paid));
                }
                finishBtn.setDisable(paid < total);
            } else {
                finishBtn.setDisable(false);
            }
        };
        tendered.textProperty().addListener((o, a, b) -> update.run());
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) return;
            selected[0] = (PaymentMethod) now.getUserData();
            body.getChildren().set(2, selected[0].requiresTendered() ? cashBox : otherBox);
            update.run();
            if (selected[0].requiresTendered()) tendered.requestFocus();
        });
        update.run();

        // Checkout dijalankan saat tombol Selesai; bila gagal dialog tetap terbuka.
        finishBtn.addEventFilter(ActionEvent.ACTION, ev -> {
            try {
                result[0] = store.checkout(cart, selected[0], Ui.moneyValue(tendered), table);
            } catch (OutOfStockException | InvalidPaymentException ex) {
                ev.consume();
                Ui.error(ex.getMessage());
            }
        });
        d.setResultConverter(bt -> bt == finish ? result[0] : null);
        javafx.application.Platform.runLater(tendered::requestFocus);
        return d.showAndWait();
    }
}
