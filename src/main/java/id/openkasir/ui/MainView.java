package id.openkasir.ui;

import id.openkasir.model.User;
import id.openkasir.service.Store;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class MainView implements View {
    private final BorderPane root = new BorderPane();
    private final StackPane content = new StackPane();
    private final ToggleGroup nav = new ToggleGroup();
    private final VBox sidebar = new VBox(4);
    private final Button themeBtn = new Button();

    public MainView(Runnable onLogout) {
        User user = Store.get().currentUser();

        sidebar.getStyleClass().add("sidebar");
        sidebar.setPadding(new Insets(20, 14, 16, 14));
        sidebar.setPrefWidth(210);
        sidebar.setMinWidth(210);
        sidebar.getChildren().addAll(Ui.label("OpenKasir", "brand"), spacerBox(14));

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

        themeBtn.getStyleClass().add("btn-ghost");
        themeBtn.setMaxWidth(Double.MAX_VALUE);
        themeBtn.setOnAction(e -> {
            Theme.toggle();
            updateThemeLabel();
        });
        updateThemeLabel();

        Button logout = Ui.button("Keluar", "btn-ghost", onLogout);
        logout.setMaxWidth(Double.MAX_VALUE);

        sidebar.getChildren().addAll(Ui.grow(),
                Ui.label(user.getDisplayName(), "subtitle"),
                Ui.label(user.getRoleLabel(), "muted-small"),
                spacerBox(8), themeBtn, logout);

        root.setLeft(sidebar);
        root.setCenter(content);
        ((ToggleButton) nav.getToggles().get(0)).setSelected(true);
    }

    private static VBox spacerBox(double h) {
        VBox b = new VBox();
        b.setMinHeight(h);
        return b;
    }

    private void updateThemeLabel() {
        themeBtn.setText(Theme.isDark() ? "Mode terang" : "Mode gelap");
    }

    private void addNav(String title, View view) {
        ToggleButton b = new ToggleButton(title);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setToggleGroup(nav);
        b.selectedProperty().addListener((o, was, is) -> {
            if (is) {
                content.getChildren().setAll(view.root());
                view.onShow();
            }
        });
        sidebar.getChildren().add(b);
    }

    @Override
    public Parent root() { return root; }
}
