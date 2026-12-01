package id.openkasir.ui;

import id.openkasir.util.Money;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.ToLongFunction;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.*;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.stage.PopupWindow;
import javafx.stage.Window;
import javafx.scene.image.Image;

/** Kumpulan helper kecil supaya kode layar tetap ringkas. */
public final class Ui {
    private static Stage owner;
    private static final Image APP_ICON = loadIcon();

    private Ui() {}

    public static void setOwner(Stage stage) {
        owner = stage;
        applyIcon(stage);
    }

    public static Stage owner() { return owner; }

    public static void applyIcon(Stage stage) {
        if (stage != null && APP_ICON != null && !stage.getIcons().contains(APP_ICON)) {
            stage.getIcons().add(APP_ICON);
        }
    }

    private static Image loadIcon() {
        try (var is = Ui.class.getResourceAsStream("/images/logo.png")) {
            return is != null ? new Image(is) : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Komponen ----------

    public static Label label(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }

    public static Button button(String text, String style, Runnable action) {
        Button b = new Button(text);
        if (style != null && !style.isEmpty()) b.getStyleClass().addAll(style.split(" "));
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Field nominal dengan pemisah ribuan otomatis (50000 -> 50.000). */
    public static TextField moneyField(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        boolean[] busy = {false};
        f.textProperty().addListener((o, old, now) -> {
            if (busy[0]) return;
            busy[0] = true;
            String digits = now.replaceAll("[^0-9]", "");
            if (digits.length() > 12) digits = digits.substring(0, 12);
            String out = digits.isEmpty() ? "" : Money.num(Long.parseLong(digits));
            f.setText(out);
            f.positionCaret(out.length());
            busy[0] = false;
        });
        return f;
    }

    public static long moneyValue(TextField f) {
        String d = f.getText().replaceAll("[^0-9]", "");
        return d.isEmpty() ? 0 : Long.parseLong(d);
    }

    /** Field bilangan bulat (boleh diawali minus bila allowNegative). */
    public static TextField intField(String prompt, boolean allowNegative) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        String regex = allowNegative ? "-?\\d{0,7}" : "\\d{0,7}";
        f.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches(regex) ? c : null));
        return f;
    }

    public static int intValue(TextField f, int fallback) {
        try {
            return Integer.parseInt(f.getText().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static GridPane form() {
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(12);
        ColumnConstraints a = new ColumnConstraints();
        ColumnConstraints b = new ColumnConstraints();
        b.setHgrow(Priority.ALWAYS);
        b.setMinWidth(260);
        g.getColumnConstraints().addAll(a, b);
        return g;
    }

    public static void formRow(GridPane g, int row, String label, Node field) {
        Label l = label(label, "muted");
        GridPane.setValignment(l, javafx.geometry.VPos.CENTER);
        g.add(l, 0, row);
        g.add(field, 1, row);
        if (field instanceof Region) ((Region) field).setMaxWidth(Double.MAX_VALUE);
    }

    // ---------- Tabel ----------

    public static <T> TableColumn<T, String> textCol(String title, Function<T, String> fn, double width) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(fn.apply(d.getValue())));
        c.setPrefWidth(width);
        return c;
    }

    public static <T> TableColumn<T, Long> numCol(String title, ToLongFunction<T> fn,
                                                  LongFunction<String> fmt, double width) {
        TableColumn<T, Long> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(fn.applyAsLong(d.getValue())));
        c.setCellFactory(col -> new TableCell<T, Long>() {
            @Override
            protected void updateItem(Long item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : fmt.apply(item));
            }
        });
        c.setPrefWidth(width);
        c.getStyleClass().add("num-col");
        return c;
    }

    @SuppressWarnings("deprecation")
    public static <T> void fitColumns(TableView<T> table) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

// ---------- Dialog & notifikasi ----------

    private static Window activeOwner() {
        Window top = null;
        for (Window w : Window.getWindows()) {
            if (!w.isShowing() || w instanceof PopupWindow) continue;
            if (w.isFocused()) return w;
            top = w;
        }
        return top != null ? top : owner;
    }

    public static void style(Dialog<?> d) {
        style(d, activeOwner());
    }

    public static void style(Dialog<?> d, Window customOwner) {
        if (customOwner != null) d.initOwner(customOwner);
        else if (d.getDialogPane().getScene().getWindow() instanceof Stage s) applyIcon(s);
        d.setHeaderText(null);
        d.setGraphic(null);
        Theme.applyTo(d.getDialogPane());
    }

    public static void error(String message) {
        Alert a = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        a.setTitle("Terjadi kesalahan");
        style(a);
        a.showAndWait();
    }

    public static void info(String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        a.setTitle("OpenKasir");
        style(a);
        a.showAndWait();
    }

    public static boolean confirm(String message, String okText) {
        ButtonType ok = new ButtonType(okText, ButtonData.OK_DONE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, message, ok, new ButtonType("Batal", ButtonData.CANCEL_CLOSE));
        a.setTitle("Konfirmasi");
        style(a);
        return a.showAndWait().filter(b -> b == ok).isPresent();
    }

    public static Optional<String> prompt(String title, String message, String initial) {
        TextInputDialog d = new TextInputDialog(initial);
        d.setTitle(title);
        style(d);
        d.setContentText(message);
        return d.showAndWait();
    }

    public static void toast(String message) {
        Window target = activeOwner();
        if (target == null) return;
        Label l = new Label(message);
        StackPane pane = new StackPane(l);
        pane.getStyleClass().addAll("root", "toast");
        pane.getStylesheets().addAll(Theme.sheets());
        Popup popup = new Popup();
        popup.getContent().add(pane);
        popup.setOnShown(e -> {
            popup.setX(target.getX() + (target.getWidth() - popup.getWidth()) / 2);
            popup.setY(target.getY() + target.getHeight() - 110);
        });
        popup.show(target);
        PauseTransition wait = new PauseTransition(Duration.seconds(2.2));
        wait.setOnFinished(e -> popup.hide());
        wait.play();
    }
}