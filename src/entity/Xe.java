package entity;

import java.util.Objects;

/** POJO hồ sơ xe theo bảng Xe. */
public class Xe {

    private String bienSo;
    private String soVIN;
    private String hangXe;
    private String dongXe;
    private String mauSon;
    private KhachHang khachHang;
    private Integer doiXe;

    public Xe() {
    }

    public Xe(String bienSo) {
        setBienSo(bienSo);
    }

    public Xe(String bienSo, String soVIN, String hangXe, String dongXe, Integer doiXe, KhachHang khachHang) {
        this(bienSo, soVIN, hangXe, dongXe, doiXe, "", khachHang);
    }

    public Xe(String bienSo, String soVIN, String hangXe, String dongXe, Integer doiXe, String mauSon, KhachHang khachHang) {
        setBienSo(bienSo);
        setSoVIN(soVIN);
        setHangXe(hangXe);
        setDongXe(dongXe);
        setDoiXe(doiXe);
        setKhachHang(khachHang);
        setMauSon(mauSon);
    }

    public String getBienSo() {
        return bienSo;
    }

    public void setBienSo(String bienSo) {
        if (bienSo == null || bienSo.trim().isEmpty()) {
            throw new IllegalArgumentException("Biển số không được để trống.");
        }
        this.bienSo = bienSo.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public static boolean bienSoHopLe(String bienSo) {
        return bienSo != null && bienSo.trim().toUpperCase(java.util.Locale.ROOT)
                .matches("^[0-9]{2}[A-Z]{1,2}-(?:[0-9]{3}\\.[0-9]{2}|[0-9]{4,5})$");
    }

    public String getSoVIN() {
        return soVIN;
    }

    public void setSoVIN(String soVIN) {
        this.soVIN = soVIN == null ? "" : soVIN.trim();
    }

    // Quy tắc lưu hồ sơ xe, dùng chung cho Tiếp nhận xe và Hồ sơ xe: bắt buộc biển số, hãng, dòng, chủ xe;
    // VIN, năm, màu có thể để trống nhưng đã nhập thì phải đúng. Mỗi hàm trả về câu lỗi, null là hợp lệ.
    // Không đặt trong setter để xe đã lưu từ trước vẫn đọc được.

    public static String loiHang(String hang) {
        return hang == null || hang.trim().isEmpty() ? "Chưa nhập hãng xe." : null;
    }

    public static String loiDong(String dong) {
        return dong == null || dong.trim().isEmpty() ? "Chưa nhập dòng xe." : null;
    }

    public static String loiVin(String vin) {
        if (vin == null || vin.trim().isEmpty()) {
            return null;
        }
        return chuanVin(vin).matches("^[A-HJ-NPR-Z0-9]{17}$") ? null
                : "VIN phải đủ 17 chữ hoặc số, không có I, O, Q.";
    }

    public static String chuanVin(String vin) {
        return vin == null ? "" : vin.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public static String loiNam(String nam) {
        if (nam == null || nam.trim().isEmpty()) {
            return null;
        }
        try {
            int n = Integer.parseInt(nam.trim());
            return n < 1886 || n > 2100 ? "Năm sản xuất không hợp lệ." : null;
        } catch (NumberFormatException ex) {
            return "Năm phải là số, ví dụ 2021.";
        }
    }

    /** Năm đã qua {@link #loiNam}; trống thì null. */
    public static Integer docNam(String nam) {
        return nam == null || nam.trim().isEmpty() ? null : Integer.valueOf(nam.trim());
    }

    public String getHangXe() {
        return hangXe;
    }

    public void setHangXe(String hangXe) {
        if (hangXe == null || hangXe.trim().isEmpty()) {
            throw new IllegalArgumentException("Hãng xe không được để trống.");
        }
        this.hangXe = hangXe.trim();
    }

    public String getDongXe() {
        return dongXe;
    }

    public void setDongXe(String dongXe) {
        this.dongXe = dongXe == null ? "" : dongXe.trim();
    }

    public Integer getDoiXe() {
        return doiXe;
    }

    public void setDoiXe(Integer doiXe) {
        if (doiXe != null && (doiXe < 1886 || doiXe > 2100)) {
            throw new IllegalArgumentException("Năm sản xuất không hợp lệ.");
        }
        this.doiXe = doiXe;
    }

    public String getMauSon() {
        return mauSon;
    }

    public void setMauSon(String mauSon) {
        this.mauSon = mauSon == null ? "" : mauSon.trim();
    }

    public KhachHang getKhachHang() {
        return khachHang;
    }

    public void setKhachHang(KhachHang khachHang) {
        if (khachHang == null) {
            throw new IllegalArgumentException("Chủ sở hữu không được để trống.");
        }
        this.khachHang = khachHang;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Xe)) {
            return false;
        }
        Xe that = (Xe) obj;
        return Objects.equals(bienSo, that.bienSo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bienSo);
    }

    @Override
    public String toString() {
        return bienSo + " - " + hangXe + " " + dongXe;
    }
}
