package id.openkasir.service;

import id.openkasir.exception.InvalidPaymentException;
import id.openkasir.exception.OutOfStockException;
import id.openkasir.model.*;
import id.openkasir.payment.PaymentMethod;
import id.openkasir.repo.FileRepository;
import id.openkasir.repo.Persistence;
import id.openkasir.repo.Repository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Pusat logika bisnis dan akses data. Semua layar UI memakai satu instance Store. */
public final class Store {
    private static Store instance;

    public static synchronized Store get() {
        if (instance == null) instance = new Store();
        return instance;
    }

    private final Path dataDir;
    private final Repository<Product> products;
    private final Repository<User> users;
    private final Repository<Order> orders;
    private final Repository<StockMovement> movements;
    private final Repository<Settings> settingsRepo;
    private final Repository<Category> categoryRepo;
    private final SecretService secrets;
    private final Settings settings;
    private User currentUser;

    private Store() {
        dataDir = Paths.get(System.getProperty("user.home"), ".openkasir");
        try {
            Files.createDirectories(dataDir.resolve("receipts"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        products = new FileRepository<>(dataDir, "products");
        users = new FileRepository<>(dataDir, "users");
        orders = new FileRepository<>(dataDir, "orders");
        movements = new FileRepository<>(dataDir, "movements");
        settingsRepo = new FileRepository<>(dataDir, "settings");
        categoryRepo = new FileRepository<>(dataDir, "categories");
        try {
            secrets = new SecretService(dataDir.resolve("secret.key"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        settings = settingsRepo.findById(Settings.ID).orElseGet(() -> {
            Settings s = new Settings();
            settingsRepo.save(s);
            return s;
        });
        seed();
    }

    private void seed() {
        if (users.findAll().isEmpty()) {
            users.save(new Admin("admin", "Administrator", "admin"));
        }
        if (products.findAll().isEmpty()) {
            products.save(new Product("Nasi Goreng", "Makanan", 20000, true, 50, 10));
            products.save(new Product("Mie Goreng", "Makanan", 18000, true, 40, 10));
            products.save(new Product("Ayam Bakar", "Makanan", 25000, true, 30, 8));
            products.save(new Product("Es Teh", "Minuman", 5000, false, 0, 0));
            products.save(new Product("Kopi Hitam", "Minuman", 8000, false, 0, 0));
            products.save(new Product("Air Mineral", "Minuman", 4000, true, 48, 12));
        }
    }

    // ---------- Pengaturan & sesi ----------

    public Settings settings() { return settings; }

    public void saveSettings() { settingsRepo.save(settings); }

    public Path dataDir() { return dataDir; }

    public Optional<User> login(String username, String password) {
        Optional<User> found = users.findAll().stream()
                .filter(u -> u.getUsername().equalsIgnoreCase(username))
                .filter(u -> u.checkPassword(password))
                .findFirst();
        found.ifPresent(u -> currentUser = u);
        return found;
    }

    public void logout() { currentUser = null; }

    public User currentUser() { return currentUser; }

    private String currentUserName() {
        return currentUser == null ? "-" : currentUser.getDisplayName();
    }

    public boolean usesDefaultAdminPassword() {
        return users.findAll().stream()
                .anyMatch(u -> u.getUsername().equalsIgnoreCase("admin") && u.checkPassword("admin"));
    }

    // ---------- Pengguna ----------

    public List<User> users() {
        return users.findAll().stream()
                .sorted(Comparator.comparing(u -> u.getUsername().toLowerCase()))
                .collect(Collectors.toList());
    }

    public void saveUser(User user) {
        boolean duplicate = users.findAll().stream().anyMatch(
                u -> !u.getId().equals(user.getId()) && u.getUsername().equalsIgnoreCase(user.getUsername()));
        if (duplicate) throw new IllegalArgumentException("Username sudah dipakai");
        users.save(user);
    }

    public void deleteUser(User user) {
        if (currentUser != null && currentUser.getId().equals(user.getId())) {
            throw new IllegalArgumentException("Tidak bisa menghapus akun yang sedang dipakai");
        }
        long admins = users.findAll().stream().filter(User::canManage).count();
        if (user.canManage() && admins <= 1) {
            throw new IllegalArgumentException("Minimal harus ada satu Admin");
        }
        users.delete(user.getId());
    }

    // ---------- Produk & stok ----------

    public List<Product> products() {
        return products.findAll().stream()
                .sorted(Comparator.comparing((Product p) -> p.getCategory().toLowerCase())
                        .thenComparing(p -> p.getName().toLowerCase()))
                .collect(Collectors.toList());
    }

    public Optional<Product> findProduct(String id) { return products.findById(id); }

    /** Semua kategori: yang dibuat manual ditambah yang sudah dipakai produk. */
    public List<String> categories() {
        Map<String, String> byLower = new TreeMap<>();
        for (Category c : categoryRepo.findAll()) byLower.putIfAbsent(c.getName().toLowerCase(), c.getName());
        for (Product p : products.findAll()) byLower.putIfAbsent(p.getCategory().toLowerCase(), p.getCategory());
        return new ArrayList<>(byLower.values());
    }

    public int productCount(String category) {
        return (int) products.findAll().stream().filter(p -> p.getCategory().equalsIgnoreCase(category)).count();
    }

    public void addCategory(String name) {
        Category c = new Category(name);
        if (categories().stream().anyMatch(x -> x.equalsIgnoreCase(c.getName()))) {
            throw new IllegalArgumentException("Kategori \"" + c.getName() + "\" sudah ada");
        }
        categoryRepo.save(c);
    }

    /** Mengganti nama kategori, termasuk pada semua produk yang memakainya. */
    public void renameCategory(String oldName, String newName) {
        Category check = new Category(newName); // validasi nama
        String target = check.getName();
        boolean clash = categories().stream()
                .anyMatch(x -> x.equalsIgnoreCase(target) && !x.equalsIgnoreCase(oldName));
        if (clash) throw new IllegalArgumentException("Kategori \"" + target + "\" sudah ada");
        for (Category c : categoryRepo.findAll()) {
            if (c.getName().equalsIgnoreCase(oldName)) {
                c.setName(target);
                categoryRepo.save(c);
            }
        }
        for (Product p : products.findAll()) {
            if (p.getCategory().equalsIgnoreCase(oldName)) {
                p.setCategory(target);
                products.save(p);
            }
        }
    }

    public void deleteCategory(String name) {
        int used = productCount(name);
        if (used > 0) {
            throw new IllegalArgumentException(used + " produk masih memakai kategori ini. Pindahkan produknya dulu.");
        }
        for (Category c : categoryRepo.findAll()) {
            if (c.getName().equalsIgnoreCase(name)) categoryRepo.delete(c.getId());
        }
    }

    // ---------- Midtrans ----------

    private Optional<String> midtransServerKey() {
        String enc = settings.getMidtransKeyEnc();
        return enc.isEmpty() ? Optional.empty() : secrets.decrypt(enc);
    }

    /** true bila Server Key tersimpan dan bisa didekripsi di komputer ini. */
    public boolean isMidtransConfigured() { return midtransServerKey().isPresent(); }

    public Optional<MidtransClient> midtrans() {
        // Properti openkasir.midtrans.baseurl hanya untuk pengujian dengan server tiruan.
        String override = System.getProperty("openkasir.midtrans.baseurl");
        return midtransServerKey().map(k -> override != null
                ? new MidtransClient(k, override)
                : new MidtransClient(k, settings.isMidtransProduction()));
    }

    private static void validateMidtransKey(String key, boolean production) {
        if (key.contains("Mid-client-")) {
            throw new IllegalArgumentException("Itu Client Key. Yang dipakai adalah Server Key (Mid-server-...)");
        }
        if (!key.contains("Mid-server-")) {
            throw new IllegalArgumentException("Format Server Key tidak dikenali (harus mengandung Mid-server-)");
        }
        boolean sandboxKey = key.startsWith("SB-");
        if (production && sandboxKey) {
            throw new IllegalArgumentException("Key sandbox (SB-...) tidak bisa dipakai di mode Production");
        }
        if (!production && !sandboxKey) {
            throw new IllegalArgumentException("Mode Sandbox butuh key berawalan SB-Mid-server-");
        }
    }

    /** Menyimpan Server Key dalam bentuk terenkripsi (AES-256-GCM). */
    public void saveMidtransKey(String plainKey, boolean production) {
        String key = plainKey == null ? "" : plainKey.trim();
        validateMidtransKey(key, production);
        settings.setMidtransKeyEnc(secrets.encrypt(key));
        settings.setMidtransProduction(production);
        saveSettings();
    }

    public void changeMidtransEnvironment(boolean production) {
        String key = midtransServerKey()
                .orElseThrow(() -> new IllegalArgumentException("Server Key belum diisi"));
        validateMidtransKey(key, production);
        settings.setMidtransProduction(production);
        saveSettings();
    }

    public void clearMidtransKey() {
        settings.setMidtransKeyEnc("");
        saveSettings();
    }

    public void saveProduct(Product p) { products.save(p); }

    public void deleteProduct(Product p) { products.delete(p.getId()); }

    public void adjustStock(Product p, int delta, String reason) throws OutOfStockException {
        p.adjustStock(delta);
        products.save(p);
        movements.save(new StockMovement(p, delta, reason, currentUserName()));
    }

    public List<StockMovement> movements() {
        return movements.findAll().stream()
                .sorted(Comparator.comparing(StockMovement::getTime).reversed())
                .collect(Collectors.toList());
    }

    // ---------- Transaksi ----------

    public Order checkout(Cart cart, PaymentMethod method, long tendered, String table)
            throws OutOfStockException, InvalidPaymentException {
        return checkout(cart, method, tendered, table, "");
    }

    /** gatewayRef = order_id Midtrans yang sudah lunas (wajib untuk QRIS / Virtual Account). */
    public Order checkout(Cart cart, PaymentMethod method, long tendered, String table, String gatewayRef)
            throws OutOfStockException, InvalidPaymentException {
        if (cart.isEmpty()) throw new InvalidPaymentException("Keranjang masih kosong");
        String ref = gatewayRef == null ? "" : gatewayRef.trim();
        if (method.usesGateway()) {
            if (ref.isEmpty()) throw new InvalidPaymentException("Pembayaran online belum dikonfirmasi");
            boolean reused = orders.findAll().stream().anyMatch(o -> ref.equals(o.getGatewayRef()));
            if (reused) throw new InvalidPaymentException("Pembayaran online ini sudah dipakai di transaksi lain");
        }
        Cart.Totals totals = cart.totals(settings);
        long received = method.requiresTendered() ? tendered : totals.total();
        long change = method.computeChange(totals.total(), received);

        // Validasi seluruh stok dulu sebelum ada yang dikurangi.
        for (OrderLine line : cart.getLines()) {
            Product p = products.findById(line.getProductId()).orElse(null);
            if (p != null && !p.hasEnough(line.getQty())) {
                throw new OutOfStockException(p.getName(), p.getStock());
            }
        }

        Order order = new Order(UUID.randomUUID().toString(), Order.Status.PAID);
        order.setInvoiceNo(nextInvoiceNo());
        order.setCashierName(currentUserName());
        order.setTable(table);
        order.setDiscountInput(cart.getDiscountInput());
        for (OrderLine line : cart.getLines()) order.addLine(new OrderLine(line));
        order.applyTotals(totals);
        order.setPaymentMethod(method.getName());
        order.setGatewayRef(ref);
        order.setTendered(received);
        order.setChange(change);

        for (OrderLine line : cart.getLines()) {
            Optional<Product> p = products.findById(line.getProductId());
            if (p.isPresent() && p.get().isTrackStock()) {
                p.get().setStock(p.get().getStock() - line.getQty());
                products.save(p.get());
                movements.save(new StockMovement(p.get(), -line.getQty(),
                        "Penjualan " + order.getInvoiceNo(), currentUserName()));
            }
        }
        orders.save(order);
        if (cart.getHeldOrderId() != null) orders.delete(cart.getHeldOrderId());
        autoSaveReceipt(order);
        return order;
    }

    private String nextInvoiceNo() {
        String prefix = "INV-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        long count = orders.findAll().stream()
                .filter(o -> o.getInvoiceNo().startsWith(prefix)).count();
        return prefix + String.format("%04d", count + 1);
    }

    private void autoSaveReceipt(Order order) {
        String text = ReceiptService.buildText(order, settings);
        Path file = dataDir.resolve("receipts").resolve(order.getInvoiceNo() + ".txt");
        Persistence.submit(() -> {
            try {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.err.println("Gagal menyimpan struk: " + e.getMessage());
            }
        });
    }

    public Order hold(Cart cart, String table) {
        String id = cart.getHeldOrderId() != null ? cart.getHeldOrderId() : UUID.randomUUID().toString();
        Order order = new Order(id, Order.Status.HELD);
        order.setCashierName(currentUserName());
        order.setTable(table);
        order.setDiscountInput(cart.getDiscountInput());
        for (OrderLine line : cart.getLines()) order.addLine(new OrderLine(line));
        order.applyTotals(cart.totals(settings));
        orders.save(order);
        return order;
    }

    public List<Order> heldOrders() {
        return orders.findAll().stream().filter(o -> o.getStatus() == Order.Status.HELD)
                .sorted(Comparator.comparing(Order::getCreatedAt)).collect(Collectors.toList());
    }

    public void discardHeld(Order order) { orders.delete(order.getId()); }

    /** Transaksi (lunas + batal) pada rentang tanggal, terbaru di atas. */
    public List<Order> orders(LocalDate from, LocalDate to, boolean includeVoid) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        return orders.findAll().stream()
                .filter(o -> o.getStatus() == Order.Status.PAID
                        || (includeVoid && o.getStatus() == Order.Status.VOID))
                .filter(o -> !o.getCreatedAt().isBefore(start) && o.getCreatedAt().isBefore(end))
                .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    /** Membatalkan transaksi lunas dan mengembalikan stok. */
    public void voidOrder(Order order) {
        if (order.getStatus() != Order.Status.PAID) {
            throw new IllegalArgumentException("Hanya transaksi lunas yang bisa dibatalkan");
        }
        for (OrderLine line : order.getLines()) {
            products.findById(line.getProductId()).ifPresent(p -> {
                if (p.isTrackStock()) {
                    p.setStock(p.getStock() + line.getQty());
                    products.save(p);
                    movements.save(new StockMovement(p, line.getQty(),
                            "Batal " + order.getInvoiceNo(), currentUserName()));
                }
            });
        }
        order.setStatus(Order.Status.VOID);
        orders.save(order);
    }

    // ---------- Backup ----------

    public void backupTo(Path zip) throws IOException {
        Persistence.flush();
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip));
             Stream<Path> files = Files.list(dataDir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".dat")).collect(Collectors.toList())) {
                out.putNextEntry(new ZipEntry(p.getFileName().toString()));
                Files.copy(p, out);
                out.closeEntry();
            }
        }
    }

    public void restoreFrom(Path zip) throws IOException {
        Persistence.flush();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                String name = entry.getName();
                if (!name.endsWith(".dat") || name.contains("/") || name.contains("\\")) continue;
                Files.copy(in, dataDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
