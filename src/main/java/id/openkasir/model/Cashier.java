package id.openkasir.model;

public class Cashier extends User {
    private static final long serialVersionUID = 1L;

    public Cashier(String username, String displayName, String rawPassword) {
        super(username, displayName, rawPassword);
    }

    @Override
    public String getRoleLabel() { return "Kasir"; }

    @Override
    public boolean canManage() { return false; }
}
