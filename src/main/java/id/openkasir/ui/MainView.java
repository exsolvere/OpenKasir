package id.openkasir.ui;

import id.openkasir.model.User;
import id.openkasir.service.Store;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class MainView implements View {
    private final BorderPane root = new BorderPane();
    private final StackPane content = new StackPane();
    private final ToggleGroup nav = new ToggleGroup();
    private final HBox navBar = new HBox(4);
    private final Button themeBtn = new Button();

    public MainView(Runnable onLogout) {
        Store store = Store.get();
        User user = store.currentUser();

        // Kiri: ikon & nama brand
        StackPane brandIcon = new StackPane(Ui.label("OK", "brand-icon-text"));
        brandIcon.getStyleClass().add("brand-icon");
        VBox brandText = new VBox(0,
                Ui.label("OpenKasir", "brand"),
                Ui.label(store.settings().getStoreName(), "brand-sub"));
        brandText.setAlignment(Pos.CENTER_LEFT);
        HBox brandBox = new HBox(10, brandIcon, brandText);
        brandBox.setAlignment(Pos.CENTER_LEFT);

        // Tengah: menu navigasi horizontal
        navBar.setAlignment(Pos.CENTER);
        addNav("Kasir", new PosView());
        addNav("Riwayat", new HistoryView());
        if (user.canManage()) {
            addNav("Produk", new ProductsView());
            addNav("Stok", new StockView());
            addNav("Laporan", new ReportView());
            addNav("Pengaturan", new SettingsView());
        }

        // Cegah tidak ada menu yang terpilih.
        nav.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null && old != null) old.setSelected(true);
        });

        // Kanan: tema, profil user, keluar
        themeBtn.getStyleClass().add("btn-ghost");
        themeBtn.setOnAction(e -> {
            Theme.toggle();
            updateThemeLabel();
        });
        updateThemeLabel();

        StackPane avatar = new StackPane(Ui.label(initials(user.getDisplayName()), "avatar-text"));
        avatar.getStyleClass().add("avatar-circle");
        VBox userInfo = new VBox(0,
                Ui.label(user.getDisplayName(), "product-name"),
                Ui.label(user.getRoleLabel(), "muted-small"));
        userInfo.setAlignment(Pos.CENTER_LEFT);
        HBox profileBox = new HBox(8, avatar, userInfo);
        profileBox.setAlignment(Pos.CENTER_LEFT);

        Button logout = Ui.button("Keluar", "btn-ghost", onLogout);

        HBox rightBox = new HBox(10, themeBtn, profileBox, logout);
        rightBox.setAlignment(Pos.CENTER_RIGHT);

        HBox topbar = new HBox(16, brandBox, Ui.grow(), navBar, Ui.grow(), rightBox);
        topbar.getStyleClass().add("topbar");
        topbar.setAlignment(Pos.CENTER_LEFT);

        root.setTop(topbar);
        root.setCenter(content);
        ((ToggleButton) nav.getToggles().get(0)).setSelected(true);
    }

    private static String initials(String name) {
        if (name == null || name.isBlank()) return "U";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    private void updateThemeLabel() {
        themeBtn.setText(Theme.isDark() ? "Mode terang" : "Mode gelap");
    }

    private void addNav(String title, View view) {
        ToggleButton b = new ToggleButton(title);
        b.getStyleClass().add("top-nav-btn");
        b.setToggleGroup(nav);
        b.selectedProperty().addListener((o, was, is) -> {
            if (is) {
                content.getChildren().setAll(view.root());
                view.onShow();
            }
        });
        navBar.getChildren().add(b);
    }

    @Override
    public Parent root() { return root; }
}
