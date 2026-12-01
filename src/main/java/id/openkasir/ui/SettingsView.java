package id.openkasir.ui;

import id.openkasir.model.Admin;
import id.openkasir.model.Cashier;
import id.openkasir.model.Settings;
import id.openkasir.model.User;
import id.openkasir.service.MidtransClient;
import id.openkasir.service.Store;
import java.io.File;
import java.util.Optional;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

public class SettingsView implements View {
    private final Store store = Store.get();
    private final ScrollPane scroll = new ScrollPane();
    private final TableView<User> users = new TableView<>();
    private Runnable refreshMidtrans = () -> {};

    public SettingsView() {
        Settings s = store.settings();

        // ----- Toko -----
        TextField name = new TextField(s.getStoreName());
        TextField address = new TextField(s.getAddress());
        TextField phone = new TextField(s.getPhone());
        TextField footer = new TextField(s.getFooter());
        TextField tax = new TextField(trim(s.getTaxPercent()));
        TextField service = new TextField(trim(s.getServicePercent()));
        ComboBox<String> paper = new ComboBox<>(FXCollections.observableArrayList("58 mm (32 karakter)", "80 mm (42 karakter)"));
        paper.getSelectionModel().select(s.getPaperChars() >= 42 ? 1 : 0);

        GridPane g = Ui.form();
        Ui.formRow(g, 0, "Nama toko", name);
        Ui.formRow(g, 1, "Alamat", address);
        Ui.formRow(g, 2, "Telepon", phone);
        Ui.formRow(g, 3, "Pajak (%)", tax);
        Ui.formRow(g, 4, "Biaya layanan (%)", service);
        Ui.formRow(g, 5, "Kertas struk", paper);
        Ui.formRow(g, 6, "Teks bawah struk", footer);
        Button save = Ui.button("Simpan pengaturan", "btn-primary", () -> {
            try {
                s.setStoreName(name.getText());
                s.setAddress(address.getText());
                s.setPhone(phone.getText());
                s.setFooter(footer.getText());
                s.setTaxPercent(percent(tax.getText()));
                s.setServicePercent(percent(service.getText()));
                s.setPaperChars(paper.getSelectionModel().getSelectedIndex() == 1 ? 42 : 32);
                store.saveSettings();
                Ui.toast("Pengaturan disimpan");
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });
        VBox storeCard = card("Toko & struk", g, save);

        // ----- Pembayaran online (Midtrans) -----
        VBox midtransCard = buildMidtransCard();

        // ----- Pengguna -----
        users.getColumns().add(Ui.<User>textCol("Username", User::getUsername, 140));
        users.getColumns().add(Ui.<User>textCol("Nama", User::getDisplayName, 160));
        users.getColumns().add(Ui.<User>textCol("Peran", User::getRoleLabel, 90));
        Ui.fitColumns(users);
        users.setPrefHeight(190);
        HBox userActions = new HBox(8,
                Ui.button("Tambah", "", this::addUser),
                Ui.button("Ganti password", "", this::resetPassword),
                Ui.button("Hapus", "btn-danger", this::deleteUser));
        VBox userCard = card("Pengguna", users, userActions);

        // ----- Data -----
        Label path = Ui.label("Lokasi data: " + store.dataDir(), "muted-small");
        path.setWrapText(true);
        HBox dataActions = new HBox(8, Ui.button("Backup data", "", this::backup),
                Ui.button("Restore data", "btn-danger", this::restore));
        VBox dataCard = card("Data", path, dataActions);

        VBox content = new VBox(16, Ui.label("Pengaturan", "title"), storeCard, midtransCard, userCard, dataCard);
        content.setPadding(new Insets(24));
        content.setMaxWidth(760);
        StackPane holder = new StackPane(content);
        holder.setAlignment(Pos.TOP_LEFT);
        scroll.setContent(holder);
        scroll.setFitToWidth(true);
        refreshUsers();
    }

    @Override
    public Parent root() { return scroll; }

    @Override
    public void onShow() {
        refreshUsers();
        refreshMidtrans.run();
    }

    private VBox buildMidtransCard() {
        Settings s = store.settings();
        PasswordField serverKey = new PasswordField();
        ComboBox<String> env = new ComboBox<>(FXCollections.observableArrayList(
                "Sandbox (uji coba)", "Production (uang asli)"));
        env.getSelectionModel().select(s.isMidtransProduction() ? 1 : 0);
        Label state = new Label();

        Runnable refresh = () -> {
            boolean on = store.isMidtransConfigured();
            serverKey.setPromptText(on ? "Tersimpan terenkripsi. Isi hanya untuk mengganti"
                    : "SB-Mid-server-... atau Mid-server-...");
            state.setText(on
                    ? "Aktif (" + (s.isMidtransProduction() ? "Production" : "Sandbox") + "). QRIS dan Virtual Account tersedia di kasir."
                    : "Belum diisi. QRIS dan Virtual Account nonaktif.");
            state.getStyleClass().setAll("label", on ? "accent-text" : "muted");
        };
        refresh.run();
        refreshMidtrans = refresh;

        Label help = Ui.label("Pakai Server Key milik akun Midtrans kamu (Dashboard > Settings > General Credentials). "
                + "Key disimpan terenkripsi (AES-256) di komputer ini dan tidak ikut backup, "
                + "jadi setelah restore di komputer lain key perlu diisi ulang. "
                + "Beri akses Write ke semua permission.", "muted-small");
        help.setWrapText(true);

        GridPane g = Ui.form();
        Ui.formRow(g, 0, "Server Key", serverKey);
        Ui.formRow(g, 1, "Mode", env);

        Button save = Ui.button("Simpan", "btn-primary", () -> {
            try {
                boolean prod = env.getSelectionModel().getSelectedIndex() == 1;
                String key = serverKey.getText().trim();
                if (!key.isEmpty()) store.saveMidtransKey(key, prod);
                else if (store.isMidtransConfigured()) store.changeMidtransEnvironment(prod);
                else throw new IllegalArgumentException("Isi Server Key dulu");
                serverKey.clear();
                refresh.run();
                Ui.toast("Pengaturan Midtrans disimpan");
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });
        Button test = Ui.button("Tes koneksi", "", () -> {
            java.util.Optional<MidtransClient> c = store.midtrans();
            if (c.isEmpty()) {
                Ui.toast("Simpan Server Key dulu");
                return;
            }
            Task<Boolean> task = new Task<>() {
                @Override
                protected Boolean call() throws Exception {
                    return c.get().verifyKey();
                }
            };
            task.setOnSucceeded(e -> {
                if (task.getValue()) Ui.info("Server Key diterima Midtrans.");
                else Ui.error("Server Key ditolak Midtrans. Cek key dan pilihan mode (Sandbox/Production).");
            });
            task.setOnFailed(e -> Ui.error(task.getException().getMessage()));
            Thread t = new Thread(task, "openkasir-midtrans-test");
            t.setDaemon(true);
            t.start();
        });
        Button remove = Ui.button("Hapus key", "btn-danger", () -> {
            if (!store.isMidtransConfigured() && store.settings().getMidtransKeyEnc().isEmpty()) return;
            if (Ui.confirm("Hapus Server Key? QRIS dan Virtual Account akan nonaktif.", "Hapus")) {
                store.clearMidtransKey();
                refresh.run();
            }
        });
        return card("Pembayaran online (Midtrans)", state, g, help, new HBox(8, save, test, remove));
    }

    private VBox card(String title, javafx.scene.Node... nodes) {
        VBox box = new VBox(14, Ui.label(title, "subtitle"));
        box.getChildren().addAll(nodes);
        box.getStyleClass().add("card");
        return box;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static double percent(String text) {
        try {
            return text.isBlank() ? 0 : Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Persentase harus berupa angka");
        }
    }

    private void refreshUsers() { users.setItems(FXCollections.observableArrayList(store.users())); }

    private void addUser() {
        Dialog<ButtonType> d = new Dialog<>();
        Ui.style(d);
        d.setTitle("Tambah pengguna");
        TextField username = new TextField();
        TextField display = new TextField();
        PasswordField pass = new PasswordField();
        ComboBox<String> role = new ComboBox<>(FXCollections.observableArrayList("Kasir", "Admin"));
        role.getSelectionModel().selectFirst();
        Label error = Ui.label("", "danger-text");
        GridPane g = Ui.form();
        Ui.formRow(g, 0, "Username", username);
        Ui.formRow(g, 1, "Nama tampilan", display);
        Ui.formRow(g, 2, "Password", pass);
        Ui.formRow(g, 3, "Peran", role);
        g.add(error, 1, 4);
        VBox body = new VBox(g);
        body.setPadding(new Insets(8));
        d.getDialogPane().setContent(body);
        ButtonType ok = new ButtonType("Simpan", ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ok);
        d.getDialogPane().lookupButton(ok).getStyleClass().add("btn-primary");
        d.getDialogPane().lookupButton(ok).addEventFilter(ActionEvent.ACTION, ev -> {
            try {
                User u = role.getValue().equals("Admin")
                        ? new Admin(username.getText(), display.getText(), pass.getText())
                        : new Cashier(username.getText(), display.getText(), pass.getText());
                store.saveUser(u);
            } catch (IllegalArgumentException ex) {
                ev.consume();
                error.setText(ex.getMessage());
            }
        });
        if (d.showAndWait().filter(b -> b == ok).isPresent()) refreshUsers();
    }

    private void resetPassword() {
        User u = users.getSelectionModel().getSelectedItem();
        if (u == null) {
            Ui.toast("Pilih pengguna dulu");
            return;
        }
        Optional<String> in = Ui.prompt("Ganti password", "Password baru untuk " + u.getUsername() + ":", "");
        in.ifPresent(p -> {
            try {
                u.setPassword(p);
                store.saveUser(u);
                Ui.toast("Password diperbarui");
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });
    }

    private void deleteUser() {
        User u = users.getSelectionModel().getSelectedItem();
        if (u == null) {
            Ui.toast("Pilih pengguna dulu");
            return;
        }
        if (!Ui.confirm("Hapus pengguna " + u.getUsername() + "?", "Hapus")) return;
        try {
            store.deleteUser(u);
            refreshUsers();
        } catch (IllegalArgumentException ex) {
            Ui.error(ex.getMessage());
        }
    }

    private void backup() {
        FileChooser fc = new FileChooser();
        fc.setInitialFileName("backup-openkasir.zip");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("ZIP", "*.zip"));
        File file = fc.showSaveDialog(Ui.owner());
        if (file == null) return;
        runInBackground(() -> store.backupTo(file.toPath()), () -> Ui.toast("Backup selesai"));
    }

    private void restore() {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("ZIP", "*.zip"));
        File file = fc.showOpenDialog(Ui.owner());
        if (file == null) return;
        if (!Ui.confirm("Data saat ini akan ditimpa dan aplikasi ditutup. Lanjutkan?", "Restore")) return;
        runInBackground(() -> store.restoreFrom(file.toPath()), () -> {
            Ui.info("Restore selesai. Buka kembali OpenKasir.");
            Platform.exit();
        });
    }

    private interface IoAction { void run() throws Exception; }

    private void runInBackground(IoAction action, Runnable onDone) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                action.run();
                return null;
            }
        };
        task.setOnSucceeded(e -> onDone.run());
        task.setOnFailed(e -> Ui.error("Gagal: " + task.getException().getMessage()));
        Thread t = new Thread(task, "openkasir-data");
        t.setDaemon(true);
        t.start();
    }
}
