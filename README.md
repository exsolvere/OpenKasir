# OpenKasir

Aplikasi kasir desktop gratis untuk resto/warung. Java 21 + JavaFX, tanpa database server, tanpa langganan.

## Fitur
- **Kasir**: grid produk, pencarian, kategori, keranjang, diskon (`5000` atau `10%`), pajak & biaya layanan, tahan/lanjutkan pesanan, nomor meja
- **Pembayaran**: tampil total tagihan. Tunai: isi uang diterima, kembalian otomatis (ada tombol Uang Pas dan saran nominal). QRIS / Transfer Bank: penjual konfirmasi sendiri, tekan **Selesai**
- **Struk**: pratinjau, cetak ke printer (58mm/80mm), simpan .txt (otomatis juga tersimpan di `~/.openkasir/receipts`)
- **Produk & Stok**: CRUD produk, lacak stok per produk, peringatan menipis, riwayat pergerakan, stock opname
- **Riwayat & Laporan**: filter tanggal, batalkan transaksi (stok kembali), grafik harian, produk terlaris, per metode bayar, ekspor CSV
- **Pengguna**: Admin dan Kasir (Kasir hanya melihat Kasir + Riwayat)
- **Data**: backup/restore ZIP. Mode terang/gelap

Akun awal: `admin` / `admin` (ganti di Pengaturan, Pengguna, Ganti password).

## Menjalankan
Butuh JDK 21 dan Maven.

    mvn javafx:run

Tanpa Maven (JavaFX SDK sudah diunduh, ganti path-nya):

    javac --module-path /path/javafx-sdk/lib --add-modules javafx.controls -d out $(find src/main/java -name "*.java")
    cp -r src/main/resources/* out/
    java --module-path /path/javafx-sdk/lib --add-modules javafx.controls -cp out id.openkasir.App

Data tersimpan di folder `.openkasir` di home user.

## Struktur OOP
| Konsep | Contoh |
|---|---|
| Abstraction + Polymorphism | `PaymentMethod` -> `CashPayment`, `NonCashPayment` -> `QrisPayment`, `BankTransferPayment` |
| Inheritance | `User` -> `Admin`, `Cashier` (override `canManage()`) |
| Encapsulation | `Product`, `Order`, `Cart` (validasi di setter) |
| Generics & Collections | `Repository<T>`, `FileRepository<T>`, `Map`, `List`, `SortedMap` |
| Exceptions | `OutOfStockException`, `InvalidPaymentException` |
| String | parsing diskon, format struk, `Money` |
| Java IO | `FileRepository`, ekspor CSV, backup ZIP, struk .txt |
| JavaFX GUI | paket `ui` + CSS tema |
| Multithreading | `Persistence` (thread tulis file), cetak, ekspor, backup di background |
