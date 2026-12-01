package id.openkasir;

import id.openkasir.repo.Persistence;
import id.openkasir.service.Store;
import id.openkasir.ui.LoginView;
import id.openkasir.ui.MainView;
import id.openkasir.ui.Theme;
import id.openkasir.ui.Ui;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class App extends Application {
    private static Scene scene;

    @Override
    public void start(Stage stage) {
        Font.loadFont(App.class.getResourceAsStream("/fonts/Montserrat-Regular.ttf"), 13);
        Font.loadFont(App.class.getResourceAsStream("/fonts/Montserrat-Bold.ttf"), 13);
        Store store = Store.get();
        Theme.setDark(store.settings().isDarkMode());
        scene = new Scene(new StackPane(), 1280, 800);
        Theme.register(scene);
        Ui.setOwner(stage);

        stage.setTitle("OpenKasir");
        stage.setScene(scene);
        stage.setMinWidth(1100);
        stage.setMinHeight(680);
        showLogin();
        stage.show();
    }

    public static void showLogin() {
        Store.get().logout();
        scene.setRoot(new LoginView(App::showMain).root());
    }

    public static void showMain() {
        scene.setRoot(new MainView(App::showLogin).root());
    }

    @Override
    public void stop() {
        Persistence.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
