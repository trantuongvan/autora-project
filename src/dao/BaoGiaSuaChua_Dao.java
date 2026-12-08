package dao;

import connection.ConnectDB;
import entity.BaoGiaSuaChua;
import entity.BaoGiaSuaChua.Dong;
import entity.BaoGiaSuaChua.TrangThai;
import entity.DichVu;
import entity.HoaDon;
import entity.Thue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Lưu nội dung báo giá đã trình khách và các đề xuất vật tư trước khi xuất kho. */
public class BaoGiaSuaChua_Dao {
    static final String DA_CHOT = "EXISTS (SELECT 1 FROM BaoGiaSuaChua b WHERE b.maPhieuTNSC = p.maPhieuTNSC AND b.trangThai = 'DA_CHOT')";
    static final String CHUA_CHOT = "NOT " + DA_CHOT;
    static final String DUOC_THUC_HIEN = "(p.canBaoGia = 0 OR (" + DA_CHOT + " AND p.chiKiemTra = 0))";
    static final String CO_PHU_TUNG_CHUA_XUAT = "EXISTS (SELECT 1 FROM BaoGiaSuaChua b JOIN ChiTietBaoGia d "
            + "ON d.maPhieuTNSC = b.maPhieuTNSC AND d.phienBan = b.phienBan AND d.loai = 'P' "
            + "LEFT JOIN ChiTietSuaChua_PhuTung x ON x.maPhieuTNSC = b.maPhieuTNSC AND x.maSKU = d.maHangMuc "
            + "WHERE b.maPhieuTNSC = p.maPhieuTNSC AND b.trangThai = 'DA_CHOT' AND COALESCE(x.soLuongSuDung, 0) < d.soLuong)";

    /** Trạng thái đọc trên các màn hình, kể cả dữ liệu cũ chưa được đối soát kho. */
    static final String TRANG_THAI_HIEN_THI = "CASE WHEN p.canBaoGia = 1 AND p.chiKiemTra = 0 "
            + "AND p.trangThai <> N'Đã hủy' AND " + CO_PHU_TUNG_CHUA_XUAT
            + " THEN N'Chờ phụ tùng' ELSE p.trangThai END";

    static final String COT_TRANG_THAI = "p.canBaoGia, p.chiKiemTra, CASE WHEN " + DA_CHOT + " THEN 1 ELSE 0 END AS daChotBaoGia";
    static final String DUOC_SUA_NOI_DUNG = "p.chiKiemTra = 0 AND " + CHUA_CHOT;

    static void docTrangThai(ResultSet r, entity.PhieuTiepNhanVaSuaChua p) throws SQLException {
        p.setCanBaoGia(r.getBoolean("canBaoGia"));
        p.setChiKiemTra(r.getBoolean("chiKiemTra"));
        p.setDaChotBaoGia(r.getBoolean("daChotBaoGia"));
    }

    static void napTrangThai(Connection c, entity.PhieuTiepNhanVaSuaChua p) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT p.trangThai, " + COT_TRANG_THAI
                + " FROM PhieuTiepNhanVaSuaChua p WHERE maPhieuTNSC = ?")) {
            s.setString(1, p.getMaPhieuTNSC());
            try (ResultSet r = s.executeQuery()) {
                if (r.next()) {
                    p.setTrangThai(entity.TrangThaiPhieu.fromDb(r.getString("trangThai")));
                    docTrangThai(r, p);
                }
            }
        }
    }

    static boolean conThieuPhuTung(Connection c, String maPhieu) throws SQLException {
        return coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ? AND "
                + CO_PHU_TUNG_CHUA_XUAT, maPhieu);
    }

    public BaoGiaSuaChua timMoiNhat(String maPhieu) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            return doc(c, maPhieu, false);
        }
    }

    public BaoGiaSuaChua timDaChot(String maPhieu) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            return doc(c, maPhieu, true);
        }
    }

    static BaoGiaSuaChua doc(Connection c, String maPhieu, boolean chiDaChot) throws SQLException {
        String sql = "SELECT TOP (1) b.*, t.tenLoaiThue FROM BaoGiaSuaChua b JOIN Thue t ON t.maThue = b.maThue "
                + "WHERE maPhieuTNSC = ? " + (chiDaChot ? "AND trangThai = 'DA_CHOT' " : "") + "ORDER BY phienBan DESC";
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            try (ResultSet r = s.executeQuery()) {
                if (!r.next()) {
                    return null;
                }
                int phienBan = r.getInt("phienBan");
                Timestamp ngay = r.getTimestamp("ngayXacNhan");
                return new BaoGiaSuaChua(phienBan, TrangThai.valueOf(r.getString("trangThai")), r.getString("maNV_XacNhan"),
                        ngay == null ? null : ngay.toLocalDateTime(), r.getString("ghiChuXacNhan"),
                        new Thue(r.getString("maThue"), r.getString("tenLoaiThue"), r.getDouble("thueSuat")),
                        r.getString("maKM"), r.getLong("tienCong"), r.getLong("tienPhuTung"), r.getLong("tienGiam"),
                        r.getLong("tienVAT"), r.getLong("tongTien"), docDong(c, maPhieu, phienBan));
            }
        }
    }

    private static List<Dong> docDong(Connection c, String maPhieu, int phienBan) throws SQLException {
        String sql = "SELECT * FROM ChiTietBaoGia WHERE maPhieuTNSC = ? AND phienBan = ? ORDER BY loai, maHangMuc";
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            s.setInt(2, phienBan);
            try (ResultSet r = s.executeQuery()) {
                List<Dong> ds = new ArrayList<>();
                while (r.next()) {
                    ds.add(new Dong("P".equals(r.getString("loai")), r.getString("maHangMuc"), r.getString("tenHangMuc"),
                            r.getString("maTho"), r.getString("tenTho"), r.getInt("soLuong"), r.getDouble("donGia")));
                }
                return ds;
            }
        }
    }

    public List<Dong> docNhap(String maPhieu) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            return docNhap(c, maPhieu);
        }
    }

    private static List<Dong> docNhap(Connection c, String maPhieu) throws SQLException {
        String sql = "SELECT 'D' AS loai, d.maDichVu AS ma, d.tenDichVu AS ten, ct.maNV_KyThuat AS maTho, n.hoTen AS tenTho, "
                + "1 AS soLuong, ct.tienCongThucTe AS donGia FROM ChiTietSuaChua_DichVu ct "
                + "JOIN DichVu d ON d.maDichVu = ct.maDichVu LEFT JOIN NhanVien n ON n.maNV = ct.maNV_KyThuat "
                + "WHERE ct.maPhieuTNSC = ? UNION ALL "
                + "SELECT 'P', t.maSKU, t.tenPhuTung, NULL, NULL, x.soLuong, t.giaBanLe FROM PhuTungDuKienBaoGia x "
                + "JOIN PhuTung t ON t.maSKU = x.maSKU WHERE x.maPhieuTNSC = ? ORDER BY loai, ma";
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            s.setString(2, maPhieu);
            try (ResultSet r = s.executeQuery()) {
                List<Dong> ds = new ArrayList<>();
                while (r.next()) {
                    ds.add(new Dong("P".equals(r.getString("loai")), r.getString("ma"), r.getString("ten"),
                            r.getString("maTho"), r.getString("tenTho"), r.getInt("soLuong"), r.getDouble("donGia")));
                }
                return ds;
            }
        }
    }

    public void luuPhuTungDuKien(String maPhieu, String maSKU, int soLuong, String maNV, String tenDangNhap)
            throws SQLException {
        luuPhuTungDuKien(maPhieu, maSKU, soLuong, maNV, tenDangNhap, null, null);
    }

    /** Bỏ từ đúng bản đang xem. Phiên bản null là bản nháp chưa trình khách. */
    public void boPhuTungBaoGia(String maPhieu, String maSKU, Integer phienBan, String maNV, String tenDangNhap)
            throws SQLException {
        luuPhuTungDuKien(maPhieu, maSKU, 0, null, tenDangNhap, maNV, phienBan);
    }

    private void luuPhuTungDuKien(String maPhieu, String maSKU, int soLuong, String maNV, String tenDangNhap,
            String nguoiBo, Integer phienBan) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                khoaPhieuBaoGia(c, maPhieu);
                if (nguoiBo != null) {
                    kiemTraNguoiLap(c, nguoiBo);
                    BaoGiaSuaChua ban = doc(c, maPhieu, false);
                    Integer banCho = ban != null && ban.trangThai() == TrangThai.CHO_XAC_NHAN ? ban.phienBan() : null;
                    if (!java.util.Objects.equals(banCho, phienBan)) {
                        throw new IllegalArgumentException("Bản báo giá đã thay đổi. Hãy mở lại báo giá hiện tại.");
                    }
                } else if (!coDong(c, "SELECT 1 FROM TaiKhoan t WHERE t.maNV = ? AND t.trangThai = 1 "
                        + "AND ((t.vaiTro = N'Chủ cửa hàng' AND t.tenDangNhap = ?) "
                        + "OR (t.vaiTro = N'Kỹ thuật viên' AND EXISTS (SELECT 1 FROM PhieuTiepNhanVaSuaChua p "
                        + "JOIN ChiTietSuaChua_DichVu d ON d.maPhieuTNSC = p.maPhieuTNSC "
                        + "WHERE p.maPhieuTNSC = ? AND d.maNV_KyThuat = t.maNV AND "
                        + "((d.maDichVu = 'DV0000' AND d.trangThaiTienDo = N'Đang sửa') "
                        + "OR (p.trangThai = N'Chờ báo giá' AND NOT EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu k "
                        + "WHERE k.maPhieuTNSC = p.maPhieuTNSC AND k.maDichVu = 'DV0000'))))))", maNV, tenDangNhap, maPhieu)) {
                    throw new IllegalArgumentException("Chỉ chủ cửa hàng hoặc KTV được phân công đúng bước mới được đề xuất phụ tùng.");
                }
                if (soLuong < 0) {
                    throw new IllegalArgumentException("Số lượng phải từ 0 trở lên.");
                }
                try (PreparedStatement xoa = c.prepareStatement("DELETE FROM PhuTungDuKienBaoGia WHERE maPhieuTNSC = ? AND maSKU = ?")) {
                    xoa.setString(1, maPhieu);
                    xoa.setString(2, maSKU);
                    if (xoa.executeUpdate() == 0 && nguoiBo != null) {
                        throw new IllegalArgumentException("Phụ tùng này đã được bỏ. Hãy mở lại báo giá hiện tại.");
                    }
                }
                if (soLuong > 0) {
                    try (PreparedStatement them = c.prepareStatement("INSERT INTO PhuTungDuKienBaoGia VALUES (?, ?, ?)")) {
                        them.setString(1, maPhieu);
                        them.setString(2, maSKU);
                        them.setInt(3, soLuong);
                        them.executeUpdate();
                    }
                }
                huyBanCho(c, maPhieu);
                new NhatKy_Dao().ghi(c, tenDangNhap, nguoiBo == null ? "Sửa phụ tùng dự kiến" : "Bỏ phụ tùng khỏi báo giá",
                        maPhieu, null, maSKU + ": " + soLuong);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    public int trinhKhach(String maPhieu, List<Dong> duLieuHienThi, String maNV, String tenDangNhap,
            Function<List<Dong>, HoaDon> tinhTien) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                khoaPhieuBaoGia(c, maPhieu);
                kiemTraNguoiLap(c, maNV);
                if (coDong(c, "SELECT 1 FROM BaoGiaSuaChua WHERE maPhieuTNSC = ? AND trangThai = 'CHO_XAC_NHAN'", maPhieu)) {
                    throw new IllegalArgumentException("Phiếu đã có bản báo giá chờ khách xác nhận. Hãy mở lại báo giá hiện tại.");
                }
                if (coDong(c, "SELECT 1 FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = ? "
                        + "AND maDichVu = 'DV0000' AND trangThaiTienDo <> N'Hoàn thành'", maPhieu)) {
                    throw new IllegalArgumentException("Hãy kết thúc kiểm tra xe trước khi trình báo giá.");
                }
                List<Dong> dong = docNhap(c, maPhieu);
                if (!dong.equals(duLieuHienThi)) {
                    throw new IllegalArgumentException("Nội dung hoặc giá vừa thay đổi. Hãy mở lại báo giá để xem số tiền mới.");
                }
                if (dong.stream().noneMatch(d -> !d.phuTung())
                        || dong.stream().anyMatch(Dong::phuTung) && dong.stream().noneMatch(d -> !d.phuTung()
                                && !DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.ma()))) {
                    throw new IllegalArgumentException("Báo giá cần ít nhất một dịch vụ. Phụ tùng chỉ dùng cho hạng mục sửa.");
                }
                HoaDon tien = tinhTien.apply(dong);
                String maKM = tien.getKhuyenMai() == null ? null : tien.getKhuyenMai().getMaKM();
                int phienBan;
                try (PreparedStatement s = c.prepareStatement("SELECT COALESCE(MAX(phienBan), 0) + 1 FROM BaoGiaSuaChua WHERE maPhieuTNSC = ?")) {
                    s.setString(1, maPhieu);
                    try (ResultSet r = s.executeQuery()) {
                        r.next();
                        phienBan = r.getInt(1);
                    }
                }
                try (PreparedStatement s = c.prepareStatement("INSERT INTO BaoGiaSuaChua "
                        + "(maPhieuTNSC, phienBan, trangThai, maNV_Lap, maThue, thueSuat, maKM, tienCong, tienPhuTung, tienGiam, tienVAT, tongTien) "
                        + "VALUES (?, ?, 'CHO_XAC_NHAN', ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    s.setString(1, maPhieu);
                    s.setInt(2, phienBan);
                    s.setString(3, maNV);
                    s.setString(4, tien.getThue().getMaThue());
                    s.setDouble(5, tien.getThue().getThueSuat());
                    s.setString(6, maKM);
                    s.setDouble(7, tien.getTongTienCong());
                    s.setDouble(8, tien.getTongTienPhuTung());
                    s.setDouble(9, tien.getTongTienGiam());
                    s.setDouble(10, tien.getTongTienVAT());
                    s.setDouble(11, tien.getTongThanhToan());
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("INSERT INTO ChiTietBaoGia VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Dong d : dong) {
                        s.setString(1, maPhieu);
                        s.setInt(2, phienBan);
                        s.setString(3, d.phuTung() ? "P" : "D");
                        s.setString(4, d.ma());
                        s.setNString(5, d.ten());
                        s.setString(6, d.maTho());
                        s.setNString(7, d.tenTho());
                        s.setInt(8, d.soLuong());
                        s.setDouble(9, d.donGia());
                        s.addBatch();
                    }
                    s.executeBatch();
                }
                capNhatTrangThai(c, maPhieu, "Chờ khách xác nhận", false);
                new NhatKy_Dao().ghi(c, tenDangNhap, "Trình báo giá", maPhieu, null, "Bản " + phienBan);
                c.commit();
                return phienBan;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    public void ghiNhanPhanHoi(String maPhieu, int phienBan, boolean dongY, String maNV, String tenDangNhap, String ghiChu)
            throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                khoaPhieuBaoGia(c, maPhieu);
                kiemTraNguoiLap(c, maNV);
                if (ghiChu.length() > 500) {
                    throw new IllegalArgumentException("Ghi chú xác nhận tối đa 500 ký tự.");
                }
                BaoGiaSuaChua ban = doc(c, maPhieu, false);
                if (ban == null || ban.phienBan() != phienBan || ban.trangThai() != TrangThai.CHO_XAC_NHAN) {
                    throw new IllegalArgumentException("Bản báo giá đã thay đổi. Hãy mở lại báo giá hiện tại.");
                }
                boolean coKiemTra = ban.dong().stream().anyMatch(d -> !d.phuTung() && DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.ma()));
                boolean coSua = ban.dong().stream().anyMatch(d -> !d.phuTung() && !DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.ma()));
                if (dongY && coDong(c, "SELECT 1 FROM ChiTietSuaChua_DichVu d WHERE d.maPhieuTNSC = ? AND d.maDichVu <> 'DV0000' "
                        + "AND NOT EXISTS (SELECT 1 FROM TaiKhoan t WHERE t.maNV = d.maNV_KyThuat AND t.trangThai = 1 "
                        + "AND t.vaiTro = N'Kỹ thuật viên')", maPhieu)) {
                    throw new IllegalArgumentException("Hãy phân công KTV đang hoạt động cho từng hạng mục sửa.");
                }
                if (dongY && ban.maKM() != null) {
                    HoaDon_Dao.giuLuotKhuyenMai(c, ban.maKM());
                }
                TrangThai trangThai = dongY ? TrangThai.DA_CHOT : TrangThai.TU_CHOI;
                try (PreparedStatement s = c.prepareStatement("UPDATE BaoGiaSuaChua SET trangThai = ?, maNV_XacNhan = ?, "
                        + "ngayXacNhan = SYSDATETIME(), ghiChuXacNhan = ? WHERE maPhieuTNSC = ? AND phienBan = ?")) {
                    s.setString(1, trangThai.name());
                    s.setString(2, maNV);
                    s.setNString(3, ghiChu);
                    s.setString(4, maPhieu);
                    s.setInt(5, phienBan);
                    s.executeUpdate();
                }
                if (!dongY && coKiemTra) {
                    try (PreparedStatement s = c.prepareStatement("DELETE FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = ? AND maDichVu <> 'DV0000'")) {
                        s.setString(1, maPhieu);
                        s.executeUpdate();
                    }
                }
                boolean chiKiemTra = coKiemTra && (!dongY || !coSua && ban.tongTien() == 0);
                if (dongY && coSua) {
                    PhieuYeuCauXuatKho_Dao.taoTheoBaoGia(c, maPhieu, ban, tenDangNhap);
                }
                String trangThaiPhieu = dongY && coSua
                        ? (conThieuPhuTung(c, maPhieu) ? "Chờ phụ tùng" : "Chờ sửa")
                        : (dongY || chiKiemTra ? "Hoàn thành" : "Đã hủy");
                capNhatTrangThai(c, maPhieu, trangThaiPhieu, chiKiemTra);
                new NhatKy_Dao().ghi(c, tenDangNhap, dongY ? "Khách chốt báo giá" : "Khách từ chối báo giá", maPhieu, null,
                        "Bản " + phienBan + " — " + ghiChu);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    public void moLaiBaoGia(String maPhieu, int phienBan, String tenDangNhap) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                khoaPhieuBaoGia(c, maPhieu);
                BaoGiaSuaChua ban = doc(c, maPhieu, false);
                if (ban == null || ban.phienBan() != phienBan || ban.trangThai() != TrangThai.CHO_XAC_NHAN) {
                    throw new IllegalArgumentException("Phiên bản báo giá đã thay đổi.");
                }
                huyBanCho(c, maPhieu);
                new NhatKy_Dao().ghi(c, tenDangNhap, "Mở lại báo giá", maPhieu, "Bản " + phienBan, null);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    private static void kiemTraNguoiLap(Connection c, String maNV) throws SQLException {
        if (!coDong(c, "SELECT 1 FROM TaiKhoan WHERE maNV = ? AND trangThai = 1 "
                + "AND vaiTro IN (N'Lễ tân', N'Chủ cửa hàng')", maNV)) {
            throw new IllegalArgumentException("Chỉ lễ tân hoặc chủ cửa hàng đang hoạt động được xác nhận báo giá.");
        }
    }

    static void huyBanCho(Connection c, String maPhieu) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("UPDATE BaoGiaSuaChua SET trangThai = 'HET_HIEU_LUC' "
                + "WHERE maPhieuTNSC = ? AND trangThai = 'CHO_XAC_NHAN'")) {
            s.setString(1, maPhieu);
            if (s.executeUpdate() > 0) {
                try (PreparedStatement p = c.prepareStatement("UPDATE PhieuTiepNhanVaSuaChua SET trangThai = N'Chờ báo giá' "
                        + "WHERE maPhieuTNSC = ? AND trangThai = N'Chờ khách xác nhận'")) {
                    p.setString(1, maPhieu);
                    p.executeUpdate();
                }
            }
        }
    }

    private static void capNhatTrangThai(Connection c, String maPhieu, String trangThai, boolean chiKiemTra) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("UPDATE PhieuTiepNhanVaSuaChua SET trangThai = ?, chiKiemTra = ? WHERE maPhieuTNSC = ?")) {
            s.setNString(1, trangThai);
            s.setBoolean(2, chiKiemTra);
            s.setString(3, maPhieu);
            s.executeUpdate();
        }
    }

    private static void khoaPhieuBaoGia(Connection c, String maPhieu) throws SQLException {
        if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieu)
                || !coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ? "
                        + "AND p.canBaoGia = 1 AND p.chiKiemTra = 0 AND " + PhieuTiepNhanVaSuaChua_Dao.NOT_LOCKED
                        + " AND " + CHUA_CHOT, maPhieu)) {
            throw new IllegalArgumentException("Phiếu không còn ở giai đoạn lập hoặc xác nhận báo giá.");
        }
    }

    static boolean coDong(Connection c, String sql, String... thamSo) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(sql)) {
            for (int i = 0; i < thamSo.length; i++) {
                s.setString(i + 1, thamSo[i]);
            }
            try (ResultSet r = s.executeQuery()) {
                return r.next();
            }
        }
    }
}
