package id.openkasir.ui;

import id.openkasir.service.Store;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class LoginView implements View {
    private final StackPane root = new StackPane();

    public LoginView(Runnable onSuccess) {
        Store store = Store.get();

        TextField user = new TextField();
        user.setPromptText("Username");
        PasswordField pass = new PasswordField();
        pass.setPromptText("Password");
        Label error = Ui.label("", "danger-text");

        Runnable attempt = () -> {
            if (store.login(user.getText().trim(), pass.getText()).isPresent()) {
                onSuccess.run();
            } else {
                error.setText("Username atau password salah");
                pass.clear();
                pass.requestFocus();
            }
        };
        Button login = Ui.button("Masuk", "btn-primary btn-big", attempt);
        login.setMaxWidth(Double.MAX_VALUE);
        pass.setOnAction(e -> attempt.run());
        user.setOnAction(e -> pass.requestFocus());

        VBox card = new VBox(14,
                Ui.label("OpenKasir", "brand-big"),
                Ui.label("Aplikasi kasir gratis untuk semua usaha", "muted"),
                new Label(), user, pass, error, login);
        if (store.usesDefaultAdminPassword()) {
            card.getChildren().add(Ui.label("Akun awal: admin / admin. Segera ganti di Pengaturan.", "muted-small"));
        }
        card.getStyleClass().add("card");
        card.setPadding(new Insets(32));
        card.setMaxWidth(380);
        card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane.setAlignment(card, Pos.CENTER);
        root.getChildren().add(card);
        root.setPadding(new Insets(40));
        javafx.application.Platform.runLater(user::requestFocus);
    }


    @Override
    public Parent root() { return root; }
}
