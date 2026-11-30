package id.openkasir.model;

public class Admin extends User {
    private static final long serialVersionUID = 1L;

    public Admin(String username, String displayName, String rawPassword) {
        super(username, displayName, rawPassword);
    }

    @Override
    public String getRoleLabel() { return "Admin"; }

    @Override
    public boolean canManage() { return true; }
}
