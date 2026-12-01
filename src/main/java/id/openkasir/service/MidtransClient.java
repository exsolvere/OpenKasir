package id.openkasir.service;

import id.openkasir.exception.GatewayException;
import id.openkasir.util.Json;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Klien Midtrans Core API (QRIS dan Virtual Account) memakai Server Key milik penjual.
 * Server Key hanya dipakai di header Authorization dan tidak pernah masuk ke pesan error.
 */
public final class MidtransClient {
    public static final String SANDBOX = "https://api.sandbox.midtrans.com/v2";
    public static final String PRODUCTION = "https://api.midtrans.com/v2";

    /** Hasil pembuatan tagihan. Untuk QRIS: qrUrl/qrString. Untuk VA: bank/vaNumber. */
    public record Charge(String orderId, boolean qris, String qrUrl, String qrString,
                         String bank, String vaNumber, String expiry) {}

    private final String baseUrl;
    private final String auth;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public MidtransClient(String serverKey, boolean production) {
        this(serverKey, production ? PRODUCTION : SANDBOX);
    }

    /** Base URL kustom, dipakai untuk pengujian dengan server tiruan. */
    public MidtransClient(String serverKey, String baseUrl) {
        this.baseUrl = baseUrl;
        String cleanKey = serverKey == null ? "" : serverKey.trim();
        this.auth = "Basic " + Base64.getEncoder()
                .encodeToString((cleanKey + ":").getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isPaid(String transactionStatus) {
        return "settlement".equals(transactionStatus) || "capture".equals(transactionStatus);
    }

    public static boolean isDead(String transactionStatus) {
        return "expire".equals(transactionStatus) || "cancel".equals(transactionStatus)
                || "deny".equals(transactionStatus) || "failure".equals(transactionStatus);
    }

    public Charge chargeQris(String orderId, long amount) throws GatewayException {
        String body = "{\"payment_type\":\"qris\",\"transaction_details\":{\"order_id\":" + Json.quote(orderId)
                + ",\"gross_amount\":" + positive(amount) + "},\"qris\":{\"acquirer\":\"gopay\"}}";
        Map<String, Object> r = post("/charge", body);
        requireOk(r);
        String url = null;
        for (Object a : Json.list(r.get("actions"))) {
            Map<String, Object> m = Json.obj(a);
            String name = Json.str(m.get("name"));
            if (name != null && name.startsWith("generate-qr-code")) {
                url = Json.str(m.get("url"));
                break;
            }
        }
        String qrString = Json.str(r.get("qr_string"));
        if (url == null && qrString == null) throw new GatewayException("Midtrans tidak mengirim data QR");
        return new Charge(orderId, true, url, qrString, null, null, Json.str(r.get("expiry_time")));
    }

    public Charge chargeVirtualAccount(String orderId, long amount, String bank) throws GatewayException {
        String b = bank.toLowerCase(Locale.ROOT);
        String body = "{\"payment_type\":\"bank_transfer\",\"transaction_details\":{\"order_id\":" + Json.quote(orderId)
                + ",\"gross_amount\":" + positive(amount) + "},\"bank_transfer\":{\"bank\":" + Json.quote(b) + "}}";
        Map<String, Object> r = post("/charge", body);
        requireOk(r);
        String va = null;
        List<Object> vas = Json.list(r.get("va_numbers"));
        if (!vas.isEmpty()) va = Json.str(Json.obj(vas.get(0)).get("va_number"));
        if (va == null) va = Json.str(r.get("permata_va_number"));
        if (va == null) throw new GatewayException("Midtrans tidak mengirim nomor Virtual Account");
        return new Charge(orderId, false, null, null, bank.toUpperCase(Locale.ROOT), va,
                Json.str(r.get("expiry_time")));
    }

    /** Mengembalikan transaction_status: pending, settlement, expire, cancel, dst. */
    public String status(String orderId) throws GatewayException {
        Map<String, Object> r = get("/" + enc(orderId) + "/status");
        String s = Json.str(r.get("transaction_status"));
        if (s == null) throw new GatewayException(message(r));
        return s;
    }

    public void cancel(String orderId) throws GatewayException {
        requireOk(post("/" + enc(orderId) + "/cancel", "{}"));
    }

    /**
     * Mengecek apakah Server Key diterima Midtrans: order palsu yang dicari menghasilkan 404
     * bila key valid, dan 401 bila key salah / tidak cocok dengan mode Sandbox/Production.
     */
    public boolean verifyKey() throws GatewayException {
        Map<String, Object> r = get("/openkasir-ping/status");
        String code = Json.str(r.get("status_code"));
        String http = Json.str(r.get("_http"));
        if ("404".equals(code)) return true;
        if ("401".equals(code) || "401".equals(http)) return false;
        throw new GatewayException(message(r));
    }

    // ---------- Internal ----------

    private static long positive(long amount) {
        if (amount <= 0) throw new IllegalArgumentException("Nominal harus lebih dari 0");
        return amount;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static void requireOk(Map<String, Object> r) throws GatewayException {
        String code = Json.str(r.get("status_code"));
        if (!"200".equals(code) && !"201".equals(code)) throw new GatewayException(message(r));
    }

    private static String message(Map<String, Object> r) {
        for (String key : List.of("validation_messages", "error_messages")) {
            List<Object> list = Json.list(r.get(key));
            if (!list.isEmpty()) return "Midtrans (HTTP " + r.get("_http") + "): " + list.get(0);
        }
        for (String key : List.of("status_message", "message", "error_description", "error")) {
            String m = Json.str(r.get(key));
            if (m != null && !m.isBlank()) return "Midtrans (HTTP " + r.get("_http") + "): " + m;
        }
        return "Midtrans (HTTP " + r.get("_http") + "): " + r;
    }

    private Map<String, Object> get(String path) throws GatewayException {
        return send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET());
    }

    private Map<String, Object> post(String path, String body) throws GatewayException {
        return send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private Map<String, Object> send(HttpRequest.Builder builder) throws GatewayException {
        HttpRequest req = builder.timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .header("Authorization", auth)
                .build();
        try {
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            String text = res.body();
            if (text == null || text.isBlank()) {
                throw new GatewayException("Midtrans tidak memberi respons (HTTP " + res.statusCode() + ")");
            }
            try {
                Map<String, Object> parsed = Json.parseObject(text);
                parsed.put("_http", res.statusCode());
                return parsed;
            } catch (IllegalArgumentException e) {
                throw new GatewayException("Respons Midtrans tidak dapat dibaca (HTTP " + res.statusCode() + ")");
            }
        } catch (IOException e) {
            throw new GatewayException("Tidak bisa terhubung ke Midtrans. Periksa koneksi internet.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayException("Permintaan dibatalkan", e);
        }
    }
}
