package id.openkasir;

import id.openkasir.repo.Persistence;
import id.openkasir.service.Store;
import id.openkasir.ui.LoginView;
import id.openkasir.ui.MainView;
import id.openkasir.ui.Theme;
import id.openkasir.ui.Ui;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.scene.image.Image;

public class App extends Application {
    private static final double MIN_W = 1100;
    private static final double MIN_H = 680;
    private static final BorderPane SHELL = new BorderPane();

    private static boolean maximized;
    private static double prevX, prevY, prevW = 1280, prevH = 800;

    @Override
    public void start(Stage stage) {
        Font.loadFont(App.class.getResourceAsStream("/fonts/Montserrat-Regular.ttf"), 13);
        Font.loadFont(App.class.getResourceAsStream("/fonts/Montserrat-Bold.ttf"), 13);
        Store store = Store.get();
        Theme.setDark(store.settings().isDarkMode());

        stage.initStyle(StageStyle.UNDECORATED);
        SHELL.getStyleClass().add("window-shell");
        SHELL.setTop(buildTitleBar(stage));
        SHELL.setCenter(new StackPane());

        Scene scene = new Scene(SHELL, 1280, 800);
        Theme.register(scene);
        Ui.setOwner(stage);
        enableResize(stage, scene);

        stage.setTitle("OpenKasir");
        stage.setScene(scene);
        stage.setMinWidth(MIN_W);
        stage.setMinHeight(MIN_H);
        showLogin();
        stage.show();
    }

    private static HBox buildTitleBar(Stage stage) {
        Button minBtn = Ui.button("—", "win-btn", () -> stage.setIconified(true));
        Button maxBtn = Ui.button("□", "win-btn", () -> toggleMaximize(stage));
        Button closeBtn = Ui.button("✕", "win-btn win-close", Platform::exit);

        HBox bar = new HBox(Ui.grow(), minBtn, maxBtn, closeBtn);
        bar.getStyleClass().add("win-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        double[] drag = {0, 0};
        bar.setOnMousePressed(e -> {
            drag[0] = e.getScreenX() - stage.getX();
            drag[1] = e.getScreenY() - stage.getY();
        });
        bar.setOnMouseDragged(e -> {
            if (maximized) return;
            stage.setX(e.getScreenX() - drag[0]);
            stage.setY(e.getScreenY() - drag[1]);
        });
        bar.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) toggleMaximize(stage);
        });
        return bar;
    }

    private static void toggleMaximize(Stage stage) {
        if (maximized) {
            stage.setX(prevX);
            stage.setY(prevY);
            stage.setWidth(prevW);
            stage.setHeight(prevH);
            maximized = false;
        } else {
            prevX = stage.getX();
            prevY = stage.getY();
            prevW = stage.getWidth();
            prevH = stage.getHeight();
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
            maximized = true;
        }
    }

    private static void enableResize(Stage stage, Scene scene) {
        final int margin = 6;
        final double[] start = {0, 0, 0, 0};
        scene.setOnMouseMoved(e -> {
            if (maximized) {
                scene.setCursor(Cursor.DEFAULT);
                return;
            }
            boolean right = e.getSceneX() >= scene.getWidth() - margin;
            boolean bottom = e.getSceneY() >= scene.getHeight() - margin;
            if (right && bottom) scene.setCursor(Cursor.SE_RESIZE);
            else if (right) scene.setCursor(Cursor.E_RESIZE);
            else if (bottom) scene.setCursor(Cursor.S_RESIZE);
            else scene.setCursor(Cursor.DEFAULT);
        });
        scene.setOnMousePressed(e -> {
            start[0] = e.getScreenX();
            start[1] = e.getScreenY();
            start[2] = stage.getWidth();
            start[3] = stage.getHeight();
        });
        scene.setOnMouseDragged(e -> {
            if (maximized) return;
            Cursor c = scene.getCursor();
            if (c == Cursor.E_RESIZE || c == Cursor.SE_RESIZE) {
                stage.setWidth(Math.max(MIN_W, start[2] + (e.getScreenX() - start[0])));
            }
            if (c == Cursor.S_RESIZE || c == Cursor.SE_RESIZE) {
                stage.setHeight(Math.max(MIN_H, start[3] + (e.getScreenY() - start[1])));
            }
        });
    }

    private static void setCenter(Parent view) {
        SHELL.setCenter(view);
    }

    public static void showLogin() {
        Store.get().logout();
        setCenter(new LoginView(App::showMain).root());
    }

    public static void showMain() {
        setCenter(new MainView(App::showLogin).root());
    }

    @Override
    public void stop() {
        Persistence.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
