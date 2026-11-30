package id.openkasir.ui;

import javafx.scene.Parent;

/** Satu layar di area konten utama. */
public interface View {
    Parent root();

    /** Dipanggil setiap layar ditampilkan, untuk memuat ulang data. */
    default void onShow() {}
}
