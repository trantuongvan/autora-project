package entity;

/** Giá trị lưu trong CSDL chính là chuỗi tiếng Việt của từng hằng. */
public enum TrangThaiPhieu {
    CHO_KIEM_TRA("Chờ kiểm tra"),
    CHO_BAO_GIA("Chờ báo giá"),
    CHO_KHACH_XAC_NHAN("Chờ khách xác nhận"),
    CHO_SUA("Chờ sửa"),
    DANG_SUA("Đang sửa"),
    CHO_PHU_TUNG("Chờ phụ tùng"),
    HOAN_THANH("Hoàn thành"),
    DA_HUY("Đã hủy");

    private final String text;

    TrangThaiPhieu(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    /** Đọc nhãn bộ lọc hoặc trạng thái lưu trên phiếu. */
    public static TrangThaiPhieu tuNhan(String nhan) {
        if (nhan == null) {
            return CHO_KIEM_TRA;
        }
        String s = nhan.trim();
        for (TrangThaiPhieu t : values()) {
            if (t.text.equalsIgnoreCase(s)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Trạng thái phiếu không hợp lệ: " + s);
    }

    public static TrangThaiPhieu fromDb(String text) {
        for (TrangThaiPhieu giaTri : values()) {
            if (giaTri.text.equals(text)) {
                return giaTri;
            }
        }
        throw new IllegalArgumentException("TrangThaiPhieu không hợp lệ: " + text);
    }

    @Override
    public String toString() {
        return text;
    }
}
