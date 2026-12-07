package entity;

import java.time.LocalDateTime;
import java.util.List;

/** Nội dung đã trình khách của một phiên bản báo giá. */
public record BaoGiaSuaChua(int phienBan, TrangThai trangThai, String maNVXacNhan, LocalDateTime ngayXacNhan,
                            String ghiChuXacNhan, Thue thue, String maKM, long tienCong, long tienPhuTung,
                            long tienGiam, long tienVAT, long tongTien, List<Dong> dong) {
    public enum TrangThai {
        CHO_XAC_NHAN("Chờ khách xác nhận"), DA_CHOT("Đã chốt"), HET_HIEU_LUC("Hết hiệu lực"), TU_CHOI("Khách từ chối");

        private final String ten;

        TrangThai(String ten) {
            this.ten = ten;
        }

        @Override
        public String toString() {
            return ten;
        }
    }

    public record Dong(boolean phuTung, String ma, String ten, String maTho, String tenTho, int soLuong, double donGia) {
    }
}
