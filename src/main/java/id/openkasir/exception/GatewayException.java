package id.openkasir.exception;

/** Dilempar ketika komunikasi dengan payment gateway (Midtrans) gagal. */
public class GatewayException extends Exception {
    public GatewayException(String message) {
        super(message);
    }

    public GatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
