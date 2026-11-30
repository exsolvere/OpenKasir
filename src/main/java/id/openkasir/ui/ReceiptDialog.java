package id.openkasir.ui;

import id.openkasir.model.Order;
import id.openkasir.service.ReceiptService;
import id.openkasir.service.Store;
import id.openkasir.util.Money;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;

/** Pratinjau struk, cetak ke printer, dan simpan sebagai file teks. */
public final class ReceiptDialog {
    private ReceiptDialog() {}

    public static void show(Order order, boolean justPaid) {
        String text = ReceiptService.buildText(order, Store.get().settings());

        Dialog<Void> d = new Dialog<>();
        Ui.style(d);
        d.setTitle(justPaid ? "Pembayaran berhasil" : "Struk " + order.getInvoiceNo());

        VBox body = new VBox(14);
        body.setPadding(new Insets(8));

        if (justPaid) {
            body.getChildren().add(Ui.label("Pembayaran berhasil", "subtitle"));
            if (order.getChange() > 0) {
                body.getChildren().add(Ui.label("Kembalian  " + Money.format(order.getChange()), "change-ok"));
            }
        }

        Label receipt = new Label(text);
        receipt.getStyleClass().add("mono");
        VBox paper = new VBox(receipt);
        paper.getStyleClass().add("receipt-paper");
        ScrollPane scroll = new ScrollPane(paper);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(320);
        scroll.setPrefViewportWidth(420);

        Button print = Ui.button("Cetak", "btn-primary", () -> print(text));
        Button save = Ui.button("Simpan .txt", "", () -> save(order, text));
        body.getChildren().addAll(scroll, new HBox(8, print, save));

        d.getDialogPane().setContent(body);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    private static void print(String text) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            Ui.error("Printer tidak ditemukan. Pasang printer lebih dulu atau gunakan Simpan .txt.");
            return;
        }
        if (!job.showPrintDialog(Ui.owner())) return;
        Text node = new Text(text);
        node.setFont(Font.font("Monospaced", 9));
        Thread t = new Thread(() -> {
            boolean ok = job.printPage(node);
            if (ok) job.endJob();
            Platform.runLater(() -> Ui.toast(ok ? "Struk dikirim ke printer" : "Gagal mencetak struk"));
        }, "openkasir-print");
        t.setDaemon(true);
        t.start();
    }

    private static void save(Order order, String text) {
        FileChooser fc = new FileChooser();
        fc.setInitialFileName(order.getInvoiceNo() + ".txt");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Teks", "*.txt"));
        File file = fc.showSaveDialog(Ui.owner());
        if (file == null) return;
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);
                return null;
            }
        };
        task.setOnSucceeded(e -> Ui.toast("Struk disimpan"));
        task.setOnFailed(e -> Ui.error("Gagal menyimpan: " + task.getException().getMessage()));
        Thread t = new Thread(task, "openkasir-save");
        t.setDaemon(true);
        t.start();
    }
}
