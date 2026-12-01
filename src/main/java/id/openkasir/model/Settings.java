package id.openkasir.model;

import java.io.Serializable;

public class Settings implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;
    public static final String ID = "settings";

    private String storeName = "Warung Saya";
    private String address = "";
    private String phone = "";
    private String footer = "Terima kasih atas kunjungan Anda";
    private double taxPercent = 0;
    private double servicePercent = 0;
    private int paperChars = 32;
    private boolean darkMode = false;
    private String midtransKeyEnc = "";
    private boolean midtransProduction = false;

    @Override
    public String getId() { return ID; }

    public String getStoreName() { return storeName; }
    public void setStoreName(String v) { storeName = (v == null || v.isBlank()) ? "OpenKasir" : v.trim(); }
    public String getAddress() { return address; }
    public void setAddress(String v) { address = v == null ? "" : v.trim(); }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v == null ? "" : v.trim(); }
    public String getFooter() { return footer; }
    public void setFooter(String v) { footer = v == null ? "" : v.trim(); }
    public double getTaxPercent() { return taxPercent; }
    public void setTaxPercent(double v) { taxPercent = checkPercent(v); }
    public double getServicePercent() { return servicePercent; }
    public void setServicePercent(double v) { servicePercent = checkPercent(v); }
    public int getPaperChars() { return paperChars; }
    public void setPaperChars(int v) { paperChars = v; }
    public boolean isDarkMode() { return darkMode; }
    public void setDarkMode(boolean v) { darkMode = v; }

    /** Server Key Midtrans dalam bentuk terenkripsi (lihat SecretService). */
    public String getMidtransKeyEnc() { return midtransKeyEnc == null ? "" : midtransKeyEnc; }
    public void setMidtransKeyEnc(String v) { midtransKeyEnc = v == null ? "" : v; }
    public boolean isMidtransProduction() { return midtransProduction; }
    public void setMidtransProduction(boolean v) { midtransProduction = v; }

    private static double checkPercent(double v) {
        if (v < 0 || v > 100) throw new IllegalArgumentException("Persentase harus antara 0 dan 100");
        return v;
    }
}
