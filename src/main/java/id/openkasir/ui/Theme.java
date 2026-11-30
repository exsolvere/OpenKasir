package id.openkasir.ui;

import id.openkasir.service.Store;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;

/** Mengatur mode terang / gelap lewat pergantian stylesheet. */
public final class Theme {
    private static final List<Scene> SCENES = new ArrayList<>();
    private static boolean dark;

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
