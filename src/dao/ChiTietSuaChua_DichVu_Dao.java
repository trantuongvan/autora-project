package dao;

import connection.ConnectDB;
import entity.ChiTietSuaChua_DichVu;
import entity.DichVu;
import entity.PhieuTiepNhanVaSuaChua;
import entity.TrangThaiTienDo;
import entity.TrangThaiPhieu;
import java.util.function.BiFunction;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ChiTietSuaChua_DichVu_Dao {
    private static final String NOT_LOCKED =
            "NOT EXISTS (SELECT 1 FROM HoaDon h "
            + "WHERE h.maPhieuTNSC = c.maPhieuTNSC "
            + "AND h.trangThaiThanhToan <> N'Đã hủy') "
            + "AND NOT EXISTS (SELECT 1 FROM PhieuTiepNhanVaSuaChua p "
            + "WHERE p.maPhieuTNSC = c.maPhieuTNSC AND (p.trangThai = N'Đã hủy' OR NOT ("
            + BaoGiaSuaChua_Dao.DUOC_SUA_NOI_DUNG + ")))";

    /** Cột và nguồn để nạp dòng dịch vụ cùng dịch vụ và kỹ thuật viên: bí danh c, d, n. */
    static final String COT_DICH_VU = "c.trangThaiTienDo, c.tienCongThucTe, d.maDichVu, d.tenDichVu, d.tienCong, "
            + NhanVien_Dao.cotNhanVien("n", "kt_") + " ";
    static final String TU_DICH_VU = "FROM ChiTietSuaChua_DichVu c "
            + "JOIN DichVu d ON d.maDichVu = c.maDichVu "
            + "LEFT JOIN NhanVien n ON n.maNV = c.maNV_KyThuat ";

    /** Đọc một dòng theo COT_DICH_VU; kỹ thuật viên là null khi chưa phân công. */
    static ChiTietSuaChua_DichVu docDichVu(ResultSet rs, PhieuTiepNhanVaSuaChua phieu) throws SQLException {
        return new ChiTietSuaChua_DichVu(phieu,
                new DichVu(rs.getString("maDichVu"), rs.getString("tenDichVu"), rs.getDouble("tienCong")),
                NhanVien_Dao.docNhanVien(rs, "kt_"),
                TrangThaiTienDo.fromDb(rs.getString("trangThaiTienDo")),
                rs.getDouble("tienCongThucTe"));
    }

    public List<ChiTietSuaChua_DichVu> findByPhieu(String maPhieu) throws SQLException {
        String sql = "SELECT " + COT_DICH_VU + TU_DICH_VU
                + "WHERE c.maPhieuTNSC = ? ORDER BY c.maDichVu";
        List<ChiTietSuaChua_DichVu> result = new ArrayList<>();

        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(docDichVu(rs, phieu));
                }
            }
        }
        return result;
    }

    public boolean insert(ChiTietSuaChua_DichVu chiTiet,
            BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai) throws SQLException {
        String maPhieu = chiTiet.getPhieu().getMaPhieuTNSC();
        String sql = "INSERT INTO ChiTietSuaChua_DichVu "
                + "(maPhieuTNSC, maDichVu, maNV_KyThuat, trangThaiTienDo, tienCongThucTe) "
                + "SELECT ?, ?, ?, ?, ? "
                + "WHERE NOT EXISTS (SELECT 1 FROM HoaDon h "
                + "WHERE h.maPhieuTNSC = ? "
                + "AND h.trangThaiThanhToan <> N'Đã hủy') "
                + "AND NOT EXISTS (SELECT 1 FROM PhieuTiepNhanVaSuaChua p "
                + "WHERE p.maPhieuTNSC = ? AND (p.trangThai IN (N'Đã hủy', N'Hoàn thành') OR NOT ("
                + BaoGiaSuaChua_Dao.DUOC_SUA_NOI_DUNG + ")))";
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            statement.setString(2, chiTiet.getDichVu().getMaDichVu());
            if (chiTiet.getKyThuatVien() == null) {
                statement.setNull(3, Types.VARCHAR);
            } else {
                statement.setString(3, chiTiet.getKyThuatVien().getMaNV());
            }
            statement.setString(4, chiTiet.getTrangThaiTienDo().getText());
            statement.setDouble(5, chiTiet.getTienCongThucTe());
            statement.setString(6, maPhieu);
            statement.setString(7, maPhieu);
            return ghiVaTinhTrangThai(connection, statement, maPhieu, tinhTrangThai);
        }
    }

    /**
     * Thêm các hạng mục KTV tìm ra khi kiểm tra xe, lùi giờ dự kiến của phiếu nếu {@code duKienMoi} muộn hơn
     * và ghi nhật ký, trong một transaction. False và không lưu gì khi bước kiểm tra đã xong, phiếu đã có
     * hóa đơn, đã hủy hoặc hạng mục đã có.
     */
    public boolean themSauKiemTra(String maPhieu, List<ChiTietSuaChua_DichVu> dong, java.time.LocalDateTime duKienMoi,
            String maKtv, String tenDangNhap) throws SQLException {
        String sql = "INSERT INTO ChiTietSuaChua_DichVu "
                + "(maPhieuTNSC, maDichVu, maNV_KyThuat, trangThaiTienDo, tienCongThucTe) "
                + "SELECT ?, ?, ?, ?, ? "
                + "WHERE EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu c WHERE c.maPhieuTNSC = ? AND c.maDichVu = ? "
                + "AND c.trangThaiTienDo = N'Đang sửa' AND (? = '' OR c.maNV_KyThuat IS NULL OR c.maNV_KyThuat = ?) "
                + "AND " + NOT_LOCKED + ") "
                + "AND NOT EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu c WHERE c.maPhieuTNSC = ? AND c.maDichVu = ?)";
        String sqlDuKien = "UPDATE PhieuTiepNhanVaSuaChua SET thoiGianDuKien = ? "
                + "WHERE maPhieuTNSC = ? AND (thoiGianDuKien IS NULL OR thoiGianDuKien < ?)";
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement them = connection.prepareStatement(sql)) {
                if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(connection, maPhieu)) {
                    connection.rollback();
                    return false;
                }
                StringBuilder ma = new StringBuilder();
                for (ChiTietSuaChua_DichVu d : dong) {
                    String maDichVu = d.getDichVu().getMaDichVu();
                    them.setString(1, maPhieu);
                    them.setString(2, maDichVu);
                    them.setString(3, d.getKyThuatVien() == null ? null : d.getKyThuatVien().getMaNV());
                    them.setString(4, d.getTrangThaiTienDo().getText());
                    them.setDouble(5, d.getTienCongThucTe());
                    them.setString(6, maPhieu);
                    them.setString(7, DichVu.MA_KIEM_TRA_TONG_QUAT);
                    them.setString(8, maKtv);
                    them.setString(9, maKtv);
                    them.setString(10, maPhieu);
                    them.setString(11, maDichVu);
                    if (them.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                    ma.append(ma.length() == 0 ? "" : ", ").append(maDichVu);
                }
                if (duKienMoi != null) {
                    try (PreparedStatement duKien = connection.prepareStatement(sqlDuKien)) {
                        java.sql.Timestamp gio = java.sql.Timestamp.valueOf(duKienMoi);
                        duKien.setTimestamp(1, gio);
                        duKien.setString(2, maPhieu);
                        duKien.setTimestamp(3, gio);
                        duKien.executeUpdate();
                    }
                }
                BaoGiaSuaChua_Dao.huyBanCho(connection, maPhieu);
                new NhatKy_Dao().ghi(connection, tenDangNhap, "Thêm hạng mục sau kiểm tra", maPhieu, null, ma.toString());
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public boolean update(ChiTietSuaChua_DichVu chiTiet) throws SQLException {
        String sql = "UPDATE c SET maNV_KyThuat = ?, tienCongThucTe = ? "
                + "FROM ChiTietSuaChua_DichVu c "
                + "WHERE c.maPhieuTNSC = ? AND c.maDichVu = ? AND " + NOT_LOCKED
                + " AND EXISTS (SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = c.maPhieuTNSC AND p.canBaoGia = 0)";
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            if (chiTiet.getKyThuatVien() == null) {
                statement.setNull(1, Types.VARCHAR);
            } else {
                statement.setString(1, chiTiet.getKyThuatVien().getMaNV());
            }
            statement.setDouble(2, chiTiet.getTienCongThucTe());
            statement.setString(3, chiTiet.getPhieu().getMaPhieuTNSC());
            statement.setString(4, chiTiet.getDichVu().getMaDichVu());
            return statement.executeUpdate() == 1;
        }
    }

    /**
     * Lưu thợ, tiền công từng dòng và KTV phụ trách trong một transaction; tiền công đổi thì ghi nhật ký (NFR-04).
     * Trả về false khi phiếu đã khóa, dòng không còn tồn tại hoặc tài khoản thợ mới chọn không hợp lệ.
     */
    public boolean luuPhanCong(String maPhieu, List<ChiTietSuaChua_DichVu> dong, String maNVPhuTrach,
            String ghiChuKyThuat, String tenDangNhap) throws SQLException {
        String sqlCu = "SELECT tienCongThucTe, maNV_KyThuat, trangThaiTienDo FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = ? AND maDichVu = ?";
        String sql = "UPDATE c SET maNV_KyThuat = moi.maNV, tienCongThucTe = ? FROM ChiTietSuaChua_DichVu c "
                + "CROSS JOIN (VALUES (?)) moi(maNV) "
                + "WHERE c.maPhieuTNSC = ? AND c.maDichVu = ? AND " + NOT_LOCKED
                + " AND (c.maNV_KyThuat = moi.maNV OR " + NhanVien_Dao.KTV_MOI_HOP_LE + ")";
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement doc = connection.prepareStatement(sqlCu);
                    PreparedStatement ghi = connection.prepareStatement(sql)) {
                if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(connection, maPhieu)) {
                    connection.rollback();
                    return false;
                }
                boolean canBaoGia = BaoGiaSuaChua_Dao.coDong(connection,
                        "SELECT 1 FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = ? AND canBaoGia = 1", maPhieu);
                boolean khoaTienCong = canBaoGia || BaoGiaSuaChua_Dao.coDong(connection,
                        "SELECT 1 FROM TaiKhoan WHERE tenDangNhap = ? AND vaiTro = N'Lễ tân'", tenDangNhap);
                NhatKy_Dao nhatKy = new NhatKy_Dao();
                boolean doiNoiDungBaoGia = false;
                for (ChiTietSuaChua_DichVu d : dong) {
                    doc.setString(1, maPhieu);
                    doc.setString(2, d.getDichVu().getMaDichVu());
                    double cu;
                    String maTho = d.getKyThuatVien() == null ? null : d.getKyThuatVien().getMaNV();
                    boolean doiTho;
                    try (ResultSet rs = doc.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return false;
                        }
                        cu = rs.getDouble(1);
                        doiTho = !java.util.Objects.equals(maTho, rs.getString("maNV_KyThuat"));
                        if (doiTho && canBaoGia && DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.getDichVu().getMaDichVu())
                                && !TrangThaiTienDo.CHO_SUA.getText().equals(rs.getString("trangThaiTienDo"))) {
                            throw new IllegalArgumentException("Không đổi người kiểm tra sau khi đã bắt đầu kiểm tra.");
                        }
                    }
                    double tienCong = khoaTienCong ? cu : d.getTienCongThucTe();
                    if (!doiTho && cu == tienCong) {
                        continue;
                    }
                    ghi.setDouble(1, tienCong);
                    ghi.setString(2, maTho);
                    ghi.setString(3, maPhieu);
                    ghi.setString(4, d.getDichVu().getMaDichVu());
                    if (ghi.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                    doiNoiDungBaoGia = true;
                    if (cu != tienCong) {
                        nhatKy.ghi(connection, tenDangNhap, "Sửa tiền công", maPhieu + " / " + d.getDichVu().getMaDichVu(),
                                String.valueOf((long) cu), String.valueOf((long) d.getTienCongThucTe()));
                    }
                }
                if (!new PhieuTiepNhanVaSuaChua_Dao().capNhatPhanCong(connection, maPhieu, maNVPhuTrach, ghiChuKyThuat)) {
                    connection.rollback();
                    return false;
                }
                if (doiNoiDungBaoGia) {
                    BaoGiaSuaChua_Dao.huyBanCho(connection, maPhieu);
                }
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public boolean delete(String maPhieu, String maDichVu,
            BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai) throws SQLException {
        String sql = "DELETE c FROM ChiTietSuaChua_DichVu c "
                + "WHERE c.maPhieuTNSC = ? AND c.maDichVu = ? "
                + "AND c.maDichVu <> ? AND c.trangThaiTienDo <> N'Hoàn thành' AND " + NOT_LOCKED;
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            statement.setString(2, maDichVu);
            statement.setString(3, DichVu.MA_KIEM_TRA_TONG_QUAT);
            return ghiVaTinhTrangThai(connection, statement, maPhieu, tinhTrangThai);
        }
    }
    private boolean ghiVaTinhTrangThai(Connection c, PreparedStatement statement, String maPhieu,
            BiFunction<PhieuTiepNhanVaSuaChua, Boolean, TrangThaiPhieu> tinhTrangThai) throws SQLException {
        c.setAutoCommit(false);
        try {
            if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieu) || statement.executeUpdate() != 1) {
                c.rollback();
                return false;
            }
            BaoGiaSuaChua_Dao.huyBanCho(c, maPhieu);
            TienDoSuaChua_Dao.luuTrangThaiTheoTienDo(c, maPhieu, tinhTrangThai);
            c.commit();
            return true;
        } catch (SQLException | RuntimeException ex) {
            c.rollback();
            throw ex;
        }
    }

}
