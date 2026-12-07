package dao;

import connection.ConnectDB;
import entity.ChiTietSuaChua_DichVu;
import entity.NhanVien;
import entity.PhieuTiepNhanVaSuaChua;
import entity.TrangThaiPhieu;
import entity.TrangThaiTienDo;
import entity.VaiTro;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * DAO phục vụ màn hình Trang chủ Kỹ thuật viên và Quản lý tiến độ sửa chữa (UC005).
 */
public class TienDoSuaChua_Dao {

    public List<PhieuTiepNhanVaSuaChua> searchPhieuĐượcGiao(String maNVKyThuat, String keyword, String trangThaiFilter) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String tt = trangThaiFilter == null || trangThaiFilter.equals("Tất cả") ? "" : trangThaiFilter.trim();
        String maKTV = maNVKyThuat == null ? "" : maNVKyThuat.trim();

        String sql = "SELECT p.maPhieuTNSC, p.yeuCauBanDau, p.soKm, p.mucNhienLieu, p.trayXuoc, p.taiSanTrenXe, "
                + "       p.thoiGianTiepNhan, p.thoiGianDuKien, tt.trangThai, " + BaoGiaSuaChua_Dao.COT_TRANG_THAI + ", "
                + PhieuTiepNhanVaSuaChua_Dao.COT_XE + ", " + NhanVien_Dao.cotNhanVien("nl", "lap_") + " "
                + "FROM PhieuTiepNhanVaSuaChua p "
                + "JOIN Xe x ON x.bienSo = p.bienSo "
                + "JOIN KhachHang k ON k.maKH = p.maKH "
                + "JOIN NhanVien nl ON nl.maNV = p.maNV_LapPhieu "
                + "CROSS APPLY (VALUES (" + BaoGiaSuaChua_Dao.TRANG_THAI_HIEN_THI + ")) tt(trangThai) "
                + "WHERE p.trangThai <> N'Đã hủy' "
                + "  AND (? = '' OR EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu ct WHERE ct.maPhieuTNSC = p.maPhieuTNSC AND (ct.maNV_KyThuat = ? OR ct.maNV_KyThuat IS NULL))) "
                + "  AND (? = '' OR p.maPhieuTNSC LIKE ? OR p.bienSo LIKE ? OR x.hangXe LIKE ? OR x.dongXe LIKE ? "
                + "       OR EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu ct2 JOIN DichVu dv2 ON dv2.maDichVu = ct2.maDichVu "
                + "                  WHERE ct2.maPhieuTNSC = p.maPhieuTNSC AND dv2.tenDichVu LIKE ?)) "
                + "  AND (? = '' OR tt.trangThai = ? OR (? = N'Chờ sửa' AND tt.trangThai = N'Chờ kiểm tra') "
                + "       OR (? = N'Chưa xong' AND tt.trangThai <> N'Hoàn thành')) "
                + "ORDER BY p.thoiGianTiepNhan DESC, p.maPhieuTNSC DESC";

        List<PhieuTiepNhanVaSuaChua> list = new ArrayList<>();
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maKTV);
            ps.setString(2, maKTV);
            ps.setString(3, k);
            ps.setString(4, "%" + k + "%");
            ps.setString(5, "%" + k + "%");
            ps.setString(6, "%" + k + "%");
            ps.setString(7, "%" + k + "%");
            ps.setString(8, "%" + k + "%");
            ps.setString(9, tt);
            ps.setString(10, tt);
            ps.setString(11, tt);
            ps.setString(12, tt);

            java.util.Map<String, PhieuTiepNhanVaSuaChua> theoMa = new java.util.LinkedHashMap<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PhieuTiepNhanVaSuaChua p = mapPhieu(rs);
                    theoMa.put(p.getMaPhieuTNSC(), p);
                }
            }
            java.util.Map<String, List<ChiTietSuaChua_DichVu>> dichVuTheoPhieu = docDichVuPhieuChuaHuy(c, theoMa);
            for (PhieuTiepNhanVaSuaChua p : theoMa.values()) {
                List<ChiTietSuaChua_DichVu> dvList = dichVuTheoPhieu.getOrDefault(p.getMaPhieuTNSC(), new ArrayList<>());
                p.setDanhSachDichVu(dvList);
                list.add(p);
            }
        }
        return list;
    }

    /** Tối đa số mã phiếu trong một câu IN; SQL Server chỉ nhận 2100 tham số mỗi câu. */
    public static final int SO_MA_MOI_LAN = 1000;

    /** Dịch vụ của đúng các phiếu trong danh sách, chia theo mã phiếu; đọc theo từng nhóm mã để không quét cả lịch sử. */
    private static java.util.Map<String, List<ChiTietSuaChua_DichVu>> docDichVuPhieuChuaHuy(Connection c,
            java.util.Map<String, PhieuTiepNhanVaSuaChua> theoMa) throws SQLException {
        java.util.Map<String, List<ChiTietSuaChua_DichVu>> ketQua = new java.util.HashMap<>();
        List<String> ma = new ArrayList<>(theoMa.keySet());
        for (int tu = 0; tu < ma.size(); tu += SO_MA_MOI_LAN) {
            List<String> nhom = ma.subList(tu, Math.min(tu + SO_MA_MOI_LAN, ma.size()));
            String sql = "SELECT p.maPhieuTNSC AS maPhieuDv, " + ChiTietSuaChua_DichVu_Dao.COT_DICH_VU
                    + ChiTietSuaChua_DichVu_Dao.TU_DICH_VU
                    + "JOIN PhieuTiepNhanVaSuaChua p ON p.maPhieuTNSC = c.maPhieuTNSC "
                    + "WHERE p.maPhieuTNSC IN (" + String.join(", ", java.util.Collections.nCopies(nhom.size(), "?")) + ") "
                    + "ORDER BY c.maPhieuTNSC, c.maDichVu";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < nhom.size(); i++) {
                    ps.setString(i + 1, nhom.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PhieuTiepNhanVaSuaChua phieu = theoMa.get(rs.getString("maPhieuDv"));
                        ketQua.computeIfAbsent(phieu.getMaPhieuTNSC(), k -> new ArrayList<>())
                                .add(ChiTietSuaChua_DichVu_Dao.docDichVu(rs, phieu));
                    }
                }
            }
        }
        return ketQua;
    }

    public List<ChiTietSuaChua_DichVu> findDichVuByPhieu(String maPhieuTNSC, String maNVKyThuat) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            return findDichVuByPhieu(c, new PhieuTiepNhanVaSuaChua(maPhieuTNSC));
        }
    }

    static List<ChiTietSuaChua_DichVu> findDichVuByPhieu(Connection c, PhieuTiepNhanVaSuaChua phieu) throws SQLException {
        String sql = "SELECT " + ChiTietSuaChua_DichVu_Dao.COT_DICH_VU + ChiTietSuaChua_DichVu_Dao.TU_DICH_VU
                + "WHERE c.maPhieuTNSC = ? "
                + "ORDER BY c.maDichVu ASC";
        List<ChiTietSuaChua_DichVu> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, phieu.getMaPhieuTNSC());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(ChiTietSuaChua_DichVu_Dao.docDichVu(rs, phieu));
                }
            }
        }
        return list;
    }

    /**
     * Kiểm tra phiếu sửa chữa đã có Hóa đơn còn hiệu lực hay chưa (trangThaiThanhToan <> N'Đã hủy').
     * Nếu hóa đơn bị hủy ('Đã hủy'), hệ thống cho phép mở khóa để thao tác lại.
     */
    public boolean isPhieuDaThanhToan(String maPhieuTNSC) throws SQLException {
        String sql = "SELECT 1 FROM HoaDon WHERE maPhieuTNSC = ? AND trangThaiThanhToan <> N'Đã hủy'";
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maPhieuTNSC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Ghi tiến độ một hạng mục và trạng thái phiếu đã tính ở tầng nghiệp vụ, trong cùng một transaction.
     * Trả về false khi phiếu đã có hóa đơn hoặc đã hủy (màn hình có thể đang hiện dữ liệu cũ).
     */
    public boolean capNhatTienDoHangMuc(String maPhieuTNSC, String maDichVu, TrangThaiTienDo trangThaiHangMucMoi,
            TrangThaiTienDo trangThaiHangMucCu, BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai, String tenDangNhap) throws SQLException {
        return capNhatTienDoHangMuc(maPhieuTNSC, maDichVu, trangThaiHangMucMoi, trangThaiHangMucCu,
                tinhTrangThai, tenDangNhap, null);
    }

    public boolean capNhatTienDoHangMuc(String maPhieuTNSC, String maDichVu, TrangThaiTienDo trangThaiHangMucMoi,
            TrangThaiTienDo trangThaiHangMucCu, BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai,
            String tenDangNhap, String ketQuaKiemTra) throws SQLException {
        String sqlUpdateDV = "UPDATE d SET trangThaiTienDo = ? FROM ChiTietSuaChua_DichVu d "
                + "JOIN PhieuTiepNhanVaSuaChua p ON p.maPhieuTNSC = d.maPhieuTNSC "
                + "WHERE d.maPhieuTNSC = ? AND d.maDichVu = ? AND " + PhieuTiepNhanVaSuaChua_Dao.NOT_LOCKED
                + " AND ((d.maDichVu = 'DV0000' AND " + BaoGiaSuaChua_Dao.DUOC_SUA_NOI_DUNG + ")"
                + " OR (d.maDichVu <> 'DV0000' AND " + BaoGiaSuaChua_Dao.DUOC_THUC_HIEN + "))"
                + (trangThaiHangMucCu == null ? "" : " AND d.trangThaiTienDo = ?");

        try (Connection c = ConnectDB.getConnection()) {
            boolean oldAuto = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement psDV = c.prepareStatement(sqlUpdateDV)) {

                if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieuTNSC)) {
                    c.rollback();
                    return false;
                }
                if (!entity.DichVu.MA_KIEM_TRA_TONG_QUAT.equalsIgnoreCase(maDichVu)
                        && BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ? "
                                + "AND p.canBaoGia = 1 AND " + BaoGiaSuaChua_Dao.CHUA_CHOT, maPhieuTNSC)) {
                    throw new IllegalArgumentException("Chỉ bắt đầu sửa sau khi khách đã chốt báo giá.");
                }
                if (!entity.DichVu.MA_KIEM_TRA_TONG_QUAT.equalsIgnoreCase(maDichVu)
                        && BaoGiaSuaChua_Dao.conThieuPhuTung(c, maPhieuTNSC)) {
                    throw new IllegalArgumentException("Chỉ cập nhật hạng mục sửa sau khi thủ kho xuất đủ phụ tùng đã chốt.");
                }
                psDV.setString(1, trangThaiHangMucMoi.getText());
                psDV.setString(2, maPhieuTNSC);
                psDV.setString(3, maDichVu);
                if (trangThaiHangMucCu != null) {
                    psDV.setString(4, trangThaiHangMucCu.getText());
                }
                if (psDV.executeUpdate() != 1) {
                    c.rollback();
                    c.setAutoCommit(oldAuto);
                    return false;
                }

                if (ketQuaKiemTra != null && !ketQuaKiemTra.isBlank()
                        && entity.DichVu.MA_KIEM_TRA_TONG_QUAT.equalsIgnoreCase(maDichVu)
                        && trangThaiHangMucMoi == TrangThaiTienDo.HOAN_THANH) {
                    try (PreparedStatement ghiChu = c.prepareStatement(
                            "UPDATE PhieuTiepNhanVaSuaChua SET ghiChuKyThuat = ? WHERE maPhieuTNSC = ?")) {
                        ghiChu.setNString(1, ketQuaKiemTra);
                        ghiChu.setString(2, maPhieuTNSC);
                        ghiChu.executeUpdate();
                    }
                }
                TrangThaiPhieu trangThaiPhieuMoi = luuTrangThaiTheoTienDo(c, maPhieuTNSC, tinhTrangThai);

                new NhatKy_Dao().ghi(c, tenDangNhap, "Cập nhật hạng mục sửa chữa", maPhieuTNSC, null,
                        maDichVu + ": " + trangThaiHangMucMoi + " (phiếu: " + trangThaiPhieuMoi + ")");

                c.commit();
                c.setAutoCommit(oldAuto);
                return true;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                c.setAutoCommit(oldAuto);
                throw ex;
            }
        }
    }

    static TrangThaiPhieu luuTrangThaiTheoTienDo(Connection c, String maPhieu,
            BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai) throws SQLException {
        PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(maPhieu);
        BaoGiaSuaChua_Dao.napTrangThai(c, phieu);
        phieu.setDanhSachDichVu(findDichVuByPhieu(c, phieu));
        TrangThaiPhieu trangThai = tinhTrangThai.apply(phieu, coYeuCauPhuTungCho(c, maPhieu)
                || phieu.isDaChotBaoGia() && BaoGiaSuaChua_Dao.conThieuPhuTung(c, maPhieu));
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE PhieuTiepNhanVaSuaChua SET trangThai = ? WHERE maPhieuTNSC = ?")) {
            ps.setString(1, trangThai.getText());
            ps.setString(2, maPhieu);
            ps.executeUpdate();
        }
        return trangThai;
    }

    private static boolean coYeuCauPhuTungCho(Connection c, String maPhieuTNSC) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM PhieuYeuCauXuatKho WHERE maPhieuTNSC = ? AND trangThai = N'Chờ xuất'")) {
            ps.setString(1, maPhieuTNSC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private PhieuTiepNhanVaSuaChua mapPhieu(ResultSet rs) throws SQLException {
        Timestamp tsTiepNhan = rs.getTimestamp("thoiGianTiepNhan");
        Timestamp tsDuKien = rs.getTimestamp("thoiGianDuKien");

        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua(
                rs.getString("maPhieuTNSC"),
                rs.getString("yeuCauBanDau"),
                rs.getInt("soKm"),
                rs.getDouble("mucNhienLieu"),
                rs.getString("trayXuoc"),
                rs.getString("taiSanTrenXe"),
                tsTiepNhan != null ? tsTiepNhan.toLocalDateTime() : null,
                tsDuKien != null ? tsDuKien.toLocalDateTime() : null,
                TrangThaiPhieu.fromDb(rs.getString("trangThai")),
                PhieuTiepNhanVaSuaChua_Dao.docXe(rs),
                NhanVien_Dao.docNhanVien(rs, "lap_")
        );
        BaoGiaSuaChua_Dao.docTrangThai(rs, p);
        return p;
    }
}
