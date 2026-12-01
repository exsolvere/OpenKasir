package id.openkasir.ui;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import id.openkasir.service.Store;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.text.Font;

/** Mengatur mode terang / gelap lewat pergantian stylesheet. */
public final class Theme {
    private static final List<Scene> SCENES = new ArrayList<>();
    private static boolean dark;
    static {
    for (String f : new String[]{"Montserrat-Regular.ttf", "Montserrat-Bold.ttf"}) {
        try (InputStream in = Theme.class.getResourceAsStream("/fonts/" + f)) {
            if (in != null) Font.loadFont(in, 13);
        } catch (IOException ignored) { }
    }
}

    private Theme() {}

    private static String res(String name) {
        return Theme.class.getResource("/css/" + name).toExternalForm();
    }

    public static List<String> sheets() {
        return List.of(res("app.css"), res(dark ? "dark.css" : "light.css"));
    }

    public static void register(Scene scene) {
        SCENES.add(scene);
        scene.getStylesheets().setAll(sheets());
    }

    public static void applyTo(DialogPane pane) {
        pane.getStylesheets().setAll(sheets());
    }

    public static boolean isDark() { return dark; }

    public static void setDark(boolean value) {
        dark = value;
        for (Scene s : SCENES) s.getStylesheets().setAll(sheets());
    }

    /** Ganti mode dan simpan pilihannya. */
    public static void toggle() {
        setDark(!dark);
        Store store = Store.get();
        store.settings().setDarkMode(dark);
        store.saveSettings();
    }
}
