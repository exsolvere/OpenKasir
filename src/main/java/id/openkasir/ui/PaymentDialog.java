package id.openkasir.ui;

import id.openkasir.exception.InvalidPaymentException;
import id.openkasir.exception.OutOfStockException;
import id.openkasir.model.Cart;
import id.openkasir.model.Order;
import id.openkasir.payment.*;
import id.openkasir.service.MidtransClient;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Dialog pembayaran. Tunai: input uang diterima + kembalian otomatis. QRIS dan Virtual Account
 * diproses lewat Midtrans memakai Server Key penjual; bila key belum diisi, keduanya nonaktif.
 */
public final class PaymentDialog {
    private static final List<String> BANKS = List.of("BCA", "BNI", "BRI", "CIMB", "Permata");

    private PaymentDialog() {}

    public static Optional<Order> show(Cart cart, String table) {
        Store store = Store.get();
        long total = cart.totals(store.settings()).total();
        MidtransClient client = store.midtrans().orElse(null);
        List<PaymentMethod> methods = List.of(new CashPayment(), new QrisPayment(), new BankTransferPayment());
        PaymentMethod[] selected = {methods.get(0)};
        Order[] result = {null};
        Button[] finishRef = {null};

        Dialog<Order> d = new Dialog<>();
        Ui.style(d);
        d.setTitle("Pembayaran");

        Runnable onPaid = () -> {
            Button b = finishRef[0];
            if (b != null) {
                b.setDisable(false);
                b.fire();
            }
        };
        GatewayPanel qrisPanel = client == null ? null : new GatewayPanel(client, total, true, onPaid);
        GatewayPanel vaPanel = client == null ? null : new GatewayPanel(client, total, false, onPaid);

        VBox totalBox = new VBox(2, Ui.label("Total tagihan", "muted"), Ui.label(Money.format(total), "big-total"));

        // Metode bayar
        ToggleGroup group = new ToggleGroup();
        HBox segment = new HBox(8);
        for (PaymentMethod m : methods) {
            ToggleButton b = new ToggleButton(m.getName());
            b.getStyleClass().add("segment");
            b.setToggleGroup(group);
            b.setUserData(m);
            if (m.usesGateway() && client == null) {
                b.setDisable(true);
                b.setTooltip(new Tooltip("Isi Server Key Midtrans di Pengaturan"));
            }
            segment.getChildren().add(b);
        }
        group.selectToggle(group.getToggles().get(0));
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) old.setSelected(true);
        });
        Label hint = Ui.label("QRIS dan Virtual Account nonaktif. Admin perlu mengisi Server Key Midtrans di Pengaturan.",
                "muted-small");
        hint.setWrapText(true);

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

        VBox center = new VBox(cashBox);
        VBox body = new VBox(18, totalBox, segment);
        if (client == null) body.getChildren().add(hint);
        body.getChildren().add(center);
        body.setPadding(new Insets(8));
        body.setPrefWidth(460);
        d.getDialogPane().setContent(body);

        ButtonType finish = new ButtonType("Selesai", ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, finish);
        Button finishBtn = (Button) d.getDialogPane().lookupButton(finish);
        finishBtn.getStyleClass().add("btn-primary");
        finishRef[0] = finishBtn;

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
                GatewayPanel p = m instanceof QrisPayment ? qrisPanel : vaPanel;
                finishBtn.setDisable(p == null || !p.isPaid());
            }
        };
        tendered.textProperty().addListener((o, a, b) -> update.run());
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) return;
            // Pindah metode: tagihan online yang belum dibayar dibatalkan.
            if (old != null && old.getUserData() instanceof NonCashPayment) {
                GatewayPanel prev = old.getUserData() instanceof QrisPayment ? qrisPanel : vaPanel;
                if (prev != null) prev.cancel();
            }
            selected[0] = (PaymentMethod) now.getUserData();
            if (selected[0].requiresTendered()) {
                center.getChildren().setAll(cashBox);
                tendered.requestFocus();
            } else {
                center.getChildren().setAll((selected[0] instanceof QrisPayment ? qrisPanel : vaPanel).root);
            }
            update.run();
            resizeLater(d.getDialogPane());
        });
        update.run();

        // Checkout dijalankan saat tombol Selesai; bila gagal dialog tetap terbuka.
        finishBtn.addEventFilter(ActionEvent.ACTION, ev -> {
            try {
                String ref = "";
                if (selected[0].usesGateway()) {
                    GatewayPanel p = selected[0] instanceof QrisPayment ? qrisPanel : vaPanel;
                    ref = p == null ? "" : p.ref();
                }
                result[0] = store.checkout(cart, selected[0], Ui.moneyValue(tendered), table, ref);
            } catch (OutOfStockException | InvalidPaymentException ex) {
                ev.consume();
                Ui.error(ex.getMessage());
            }
        });
        d.setResultConverter(bt -> bt == finish ? result[0] : null);
        d.setOnHidden(e -> {
            if (qrisPanel != null) qrisPanel.shutdown();
            if (vaPanel != null) vaPanel.shutdown();
        });
        Platform.runLater(tendered::requestFocus);
        return d.showAndWait();
    }

    // ---------- Panel pembayaran online ----------

    /** Menyesuaikan ukuran jendela dialog setelah isinya berubah. */
    private static void resizeLater(javafx.scene.Node node) {
        Platform.runLater(() -> {
            if (node.getScene() != null && node.getScene().getWindow() != null) {
                node.getScene().getWindow().sizeToScene();
            }
        });
    }

    private interface Call<T> { T run() throws Exception; }

    private static <T> void async(Call<T> call, Consumer<T> ok, Consumer<Exception> fail) {
        Thread t = new Thread(() -> {
            try {
                T r = call.run();
                Platform.runLater(() -> ok.accept(r));
            } catch (Exception e) {
                Platform.runLater(() -> fail.accept(e));
            }
        }, "openkasir-midtrans");
        t.setDaemon(true);
        t.start();
    }

    /** Satu metode online (QRIS atau VA): buat tagihan, tampilkan, pantau status tiap 3 detik. */
    private static final class GatewayPanel {
        final VBox root = new VBox(12);
        private final MidtransClient client;
        private final long total;
        private final boolean qris;
        private final Runnable onPaid;

        private final ComboBox<String> bank = new ComboBox<>(FXCollections.observableArrayList(BANKS));
        private final Button create;
        private final Button cancelBtn = new Button("Batalkan tagihan");
        private final Button checkBtn = new Button("Cek status");
        private final VBox result = new VBox(10);
        private final Label status = new Label();
        private final HBox actions;

        private MidtransClient.Charge charge;
        private boolean paid;
        private ScheduledExecutorService poller;

        GatewayPanel(MidtransClient client, long total, boolean qris, Runnable onPaid) {
            this.client = client;
            this.total = total;
            this.qris = qris;
            this.onPaid = onPaid;

            bank.getSelectionModel().selectFirst();
            create = Ui.button(qris ? "Buat QRIS" : "Buat nomor VA", "btn-primary", this::createCharge);
            cancelBtn.getStyleClass().add("btn-danger");
            cancelBtn.setOnAction(e -> cancel());
            checkBtn.setOnAction(e -> checkNow());
            status.getStyleClass().add("muted");
            status.setWrapText(true);

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            if (!qris) top.getChildren().addAll(Ui.label("Bank", "muted"), bank);
            top.getChildren().add(create);
            actions = new HBox(8, checkBtn, cancelBtn);
            actions.setVisible(false);
            actions.setManaged(false);

            Label intro = Ui.label(qris
                    ? "Pelanggan memindai QR dengan e-wallet atau mobile banking apa pun yang mendukung QRIS."
                    : "Pelanggan membayar ke nomor Virtual Account lewat ATM atau mobile banking.", "muted-small");
            intro.setWrapText(true);
            intro.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            status.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            root.getChildren().addAll(intro, top, result, status, actions);
        }

        boolean isPaid() { return paid; }

        String ref() { return charge == null ? "" : charge.orderId(); }

        private static String newOrderId() {
            return "OK-" + System.currentTimeMillis() + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
        }

        private void createCharge() {
            create.setDisable(true);
            bank.setDisable(true);
            setStatus("Membuat tagihan ke Midtrans...", "muted");
            String id = newOrderId();
            String chosenBank = bank.getValue();
            async(() -> qris ? client.chargeQris(id, total) : client.chargeVirtualAccount(id, total, chosenBank),
                    this::showCharge,
                    e -> {
                        create.setDisable(false);
                        bank.setDisable(false);
                        setStatus(e.getMessage(), "danger-text");
                    });
        }

        private void setStatus(String text, String style) {
            status.setText(text);
            status.getStyleClass().setAll("label", style);
        }

        private void showCharge(MidtransClient.Charge c) {
            charge = c;
            result.getChildren().clear();
            if (qris) {
                if (c.qrUrl() != null) {
                    Image img = new Image(c.qrUrl(), 220, 220, true, true, true);
                    ImageView iv = new ImageView(img);
                    iv.setFitWidth(220);
                    iv.setFitHeight(220);
                    StackPane box = new StackPane(iv);
                    box.setStyle("-fx-background-color: white; -fx-padding: 12; -fx-background-radius: 10;");
                    box.setMaxWidth(244);
                    img.errorProperty().addListener((o, a, err) -> {
                        if (err) setStatus("Gambar QR gagal dimuat. Cek koneksi, lalu batalkan dan buat ulang.", "danger-text");
                    });
                    result.getChildren().add(box);
                } else {
                    result.getChildren().add(Ui.label("QR: " + c.qrString(), "mono"));
                }
            } else {
                TextField va = new TextField(c.vaNumber());
                va.setEditable(false);
                va.setStyle("-fx-font-size: 20px;");
                Button copy = Ui.button("Salin", "", () -> {
                    ClipboardContent cc = new ClipboardContent();
                    cc.putString(c.vaNumber());
                    Clipboard.getSystemClipboard().setContent(cc);
                    Ui.toast("Nomor VA disalin");
                });
                HBox row = new HBox(8, va, copy);
                HBox.setHgrow(va, javafx.scene.layout.Priority.ALWAYS);
                result.getChildren().addAll(Ui.label("Virtual Account " + c.bank(), "muted"), row);
            }
            if (c.expiry() != null) result.getChildren().add(Ui.label("Berlaku sampai " + c.expiry(), "muted-small"));
            actions.setVisible(true);
            actions.setManaged(true);
            create.setDisable(true);
            setStatus("Menunggu pembayaran...", "muted");
            startPolling();
            resizeLater(root);
        }

        private void startPolling() {
            stopPolling();
            String id = charge.orderId();
            poller = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "openkasir-poll");
                t.setDaemon(true);
                return t;
            });
            poller.scheduleWithFixedDelay(() -> {
                try {
                    String s = client.status(id);
                    Platform.runLater(() -> onStatus(id, s));
                } catch (Exception ignored) {
                    // jaringan putus sesaat: coba lagi di siklus berikutnya
                }
            }, 3, 3, TimeUnit.SECONDS);
        }

        private void stopPolling() {
            if (poller != null) {
                poller.shutdownNow();
                poller = null;
            }
        }

        private void onStatus(String id, String s) {
            if (paid || charge == null || !charge.orderId().equals(id)) return;
            if (MidtransClient.isPaid(s)) {
                paid = true;
                stopPolling();
                actions.setVisible(false);
                actions.setManaged(false);
                setStatus("Pembayaran diterima", "accent-text");
                onPaid.run();
            } else if (MidtransClient.isDead(s)) {
                stopPolling();
                reset();
                setStatus("Tagihan sudah kedaluwarsa atau dibatalkan. Buat tagihan baru.", "danger-text");
            } else {
                setStatus("Menunggu pembayaran...", "muted");
            }
        }

        private void checkNow() {
            if (charge == null) return;
            String id = charge.orderId();
            checkBtn.setDisable(true);
            async(() -> client.status(id), s -> {
                checkBtn.setDisable(false);
                onStatus(id, s);
            }, e -> {
                checkBtn.setDisable(false);
                setStatus(e.getMessage(), "danger-text");
            });
        }

        private void reset() {
            charge = null;
            result.getChildren().clear();
            actions.setVisible(false);
            actions.setManaged(false);
            create.setDisable(false);
            bank.setDisable(false);
            resizeLater(root);
        }

        /** Membatalkan tagihan yang belum dibayar (di Midtrans dan di layar). */
        void cancel() {
            if (charge == null || paid) return;
            stopPolling();
            cancelRemote(charge.orderId());
            reset();
            setStatus("", "muted");
        }

        void shutdown() {
            stopPolling();
            if (charge != null && !paid) cancelRemote(charge.orderId());
        }

        private void cancelRemote(String id) {
            Thread t = new Thread(() -> {
                try {
                    client.cancel(id);
                } catch (Exception ignored) {
                    // best effort: tagihan akan kedaluwarsa sendiri
                }
            }, "openkasir-midtrans-cancel");
            t.setDaemon(true);
            t.start();
        }
    }
}
