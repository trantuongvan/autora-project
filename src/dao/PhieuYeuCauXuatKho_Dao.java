package dao;

import connection.ConnectDB;
import entity.BaoGiaSuaChua;
import entity.DichVu;
import entity.ChiTietYeuCauXuatKho;
import entity.TrangThaiPhieu;
import entity.NhanVien;
import entity.PhieuTiepNhanVaSuaChua;
import entity.PhieuYeuCauXuatKho;
import entity.PhuTung;
import entity.TrangThaiYeuCauXuat;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class PhieuYeuCauXuatKho_Dao {
    private static final String THIEU_YEU_CAU_BAO_GIA = "p.canBaoGia = 1 AND p.chiKiemTra = 0 AND "
            + PhieuTiepNhanVaSuaChua_Dao.NOT_LOCKED + " AND " + BaoGiaSuaChua_Dao.CO_PHU_TUNG_CHUA_XUAT
            + " AND EXISTS (SELECT 1 FROM BaoGiaSuaChua b JOIN ChiTietBaoGia d "
            + "ON d.maPhieuTNSC = b.maPhieuTNSC AND d.phienBan = b.phienBan "
            + "WHERE b.maPhieuTNSC = p.maPhieuTNSC AND b.trangThai = 'DA_CHOT' "
            + "AND d.loai = 'D' AND d.maHangMuc <> 'DV0000' AND d.maTho IS NOT NULL)"
            + " AND NOT EXISTS (SELECT 1 FROM PhieuYeuCauXuatKho y WHERE y.maPhieuTNSC = p.maPhieuTNSC)";
    private static final String TOM_TAT_PHU_TUNG =
            "COALESCE(STUFF((SELECT N', ' + p.tenPhuTung + N' x' + CONVERT(NVARCHAR(12), ct.soLuong) "
            + "FROM ChiTietYeuCauXuatKho ct JOIN PhuTung p ON p.maSKU = ct.maSKU "
            + "WHERE ct.maPhieuYC = y.maPhieuYC ORDER BY ct.maSKU FOR XML PATH(''), TYPE)"
            + ".value('.', 'NVARCHAR(MAX)'), 1, 2, ''), N'---')";

    /** Ghi trạng thái do tầng nghiệp vụ chọn khi yêu cầu cuối cùng của phiếu đã được xử lý. */
    private void capNhatSauXuatKho(Connection c, String maPhieu, Function<PhieuTiepNhanVaSuaChua, TrangThaiPhieu> trangThaiSauKiemTra)
            throws SQLException {
        PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(maPhieu);
        BaoGiaSuaChua_Dao.napTrangThai(c, phieu);
        phieu.setDanhSachDichVu(TienDoSuaChua_Dao.findDichVuByPhieu(c, phieu));
        String ghi = "UPDATE p SET trangThai = ? FROM PhieuTiepNhanVaSuaChua p "
                + "WHERE p.maPhieuTNSC = ? AND p.trangThai = N'Chờ phụ tùng' "
                + "AND NOT EXISTS (SELECT 1 FROM PhieuYeuCauXuatKho y "
                + "WHERE y.maPhieuTNSC = p.maPhieuTNSC AND y.trangThai = N'Chờ xuất')";
        try (PreparedStatement ps = c.prepareStatement(ghi)) {
            boolean conThieu = phieu.isDaChotBaoGia() && BaoGiaSuaChua_Dao.conThieuPhuTung(c, maPhieu);
            ps.setString(1, conThieu ? TrangThaiPhieu.CHO_PHU_TUNG.getText() : trangThaiSauKiemTra.apply(phieu).getText());
            ps.setString(2, maPhieu);
            ps.executeUpdate();
        }
    }

    public String nextId() throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            return nextId(c, false);
        }
    }

    private static String nextId(Connection c, boolean khoa) throws SQLException {
        String sql = "SELECT COALESCE(MAX(TRY_CONVERT(INT, SUBSTRING(maPhieuYC, 4, 20))), 0) + 1 FROM PhieuYeuCauXuatKho"
                + (khoa ? " WITH (UPDLOCK, HOLDLOCK)" : "");
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return String.format(java.util.Locale.ROOT, "PYC%05d", r.getInt(1));
        }
    }

    public int countByTrangThai(TrangThaiYeuCauXuat trangThai) throws SQLException {
        String sql = "SELECT COUNT(*) FROM PhieuYeuCauXuatKho WHERE trangThai = ?";
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, trangThai.getText());
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    public int countDaXuatHomNay() throws SQLException {
        String sql = "SELECT COUNT(*) FROM PhieuYeuCauXuatKho WHERE trangThai = N'Đã xuất' "
                + "AND CAST(ngayXuat AS DATE) = CAST(GETDATE() AS DATE)";
        try (Connection c = ConnectDB.getConnection();
             Statement s = c.createStatement();
             ResultSet r = s.executeQuery(sql)) {
            return r.next() ? r.getInt(1) : 0;
        }
    }

    public List<PhieuYeuCauXuatKho> searchYeuCauThongMinh(String keyword, TrangThaiYeuCauXuat trangThai) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String tt = trangThai == null ? "" : trangThai.getText();

        String sql = "SELECT yc.maPhieuYC, yc.ngayYeuCau, yc.ngayXuat, yc.trangThai, yc.maPhieuTNSC, "
                + "yc.maNV_KyThuat, yc.maNV_ThuKho, yc.phienBanBaoGia, yc.lyDoTuChoi, nv.hoTen AS tenKTV "
                + "FROM PhieuYeuCauXuatKho yc "
                + "LEFT JOIN NhanVien nv ON nv.maNV = yc.maNV_KyThuat "
                + "WHERE (? = '' OR yc.maPhieuYC LIKE ? OR yc.maPhieuTNSC LIKE ? OR nv.hoTen LIKE ? "
                + "       OR EXISTS (SELECT 1 FROM ChiTietYeuCauXuatKho ct JOIN PhuTung pt ON pt.maSKU = ct.maSKU "
                + "                  WHERE ct.maPhieuYC = yc.maPhieuYC AND (ct.maSKU LIKE ? OR pt.tenPhuTung LIKE ?))) "
                + "AND (? = '' OR yc.trangThai = ?) "
                + "ORDER BY CASE WHEN yc.trangThai = N'Chờ xuất' THEN 0 ELSE 1 END, yc.ngayYeuCau DESC, yc.maPhieuYC DESC";

        List<PhieuYeuCauXuatKho> list = new ArrayList<>();
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, k);
            ps.setString(2, "%" + k + "%");
            ps.setString(3, "%" + k + "%");
            ps.setString(4, "%" + k + "%");
            ps.setString(5, "%" + k + "%");
            ps.setString(6, "%" + k + "%");
            ps.setString(7, tt);
            ps.setString(8, tt);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp tsYC = rs.getTimestamp("ngayYeuCau");
                    Timestamp tsXuat = rs.getTimestamp("ngayXuat");
                    PhieuYeuCauXuatKho yc = new PhieuYeuCauXuatKho(
                            rs.getString("maPhieuYC"),
                            tsYC.toLocalDateTime(),
                            tsXuat != null ? tsXuat.toLocalDateTime() : null,
                            TrangThaiYeuCauXuat.fromDb(rs.getString("trangThai")),
                            new PhieuTiepNhanVaSuaChua(rs.getString("maPhieuTNSC")),
                            new NhanVien(rs.getString("maNV_KyThuat")),
                            rs.getString("maNV_ThuKho") == null ? null : new NhanVien(rs.getString("maNV_ThuKho"))
                    );
                    yc.setPhienBanBaoGia((Integer) rs.getObject("phienBanBaoGia"));
                    yc.setLyDoTuChoi(rs.getString("lyDoTuChoi"));
                    String tenKTV = rs.getString("tenKTV");
                    if (tenKTV != null && !tenKTV.trim().isEmpty()) {
                        yc.getKyThuatVien().setHoTen(tenKTV);
                    }
                    list.add(yc);
                }
            }
        }
        return list;
    }

    /** Đối soát phiếu đã chốt hoặc gửi lại sau khi kho từ chối, chỉ lấy lượng còn thiếu. */
    public String doiSoatBaoGia(String maPhieu, String tenDangNhap) throws SQLException {
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                if (!BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM TaiKhoan WHERE tenDangNhap = ? AND trangThai = 1 "
                        + "AND vaiTro IN (N'Thủ kho', N'Chủ cửa hàng')", tenDangNhap)) {
                    throw new IllegalArgumentException("Chỉ thủ kho hoặc chủ cửa hàng được gửi lại yêu cầu tự tạo.");
                }
                kiemTraPhieuDuocXuat(c, maPhieu);
                String maYC = guiThieuTheoBaoGia(c, maPhieu, tenDangNhap);
                c.commit();
                return maYC;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    /**
     * Phục hồi báo giá cũ đã chốt còn thiếu vật tư và chưa từng có yêu cầu.
     * Phiếu kho đã từ chối vẫn phải được thủ kho gửi lại bằng thao tác riêng.
     */
    public int khoiPhucYeuCauChuaTao(String maPhieuCanKiemTra) throws SQLException {
        String sql = "SELECT p.maPhieuTNSC FROM PhieuTiepNhanVaSuaChua p WHERE " + THIEU_YEU_CAU_BAO_GIA
                + (maPhieuCanKiemTra == null ? "" : " AND p.maPhieuTNSC = ?");
        List<String> danhSach = new ArrayList<>();
        try (Connection c = ConnectDB.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            if (maPhieuCanKiemTra != null) {
                s.setString(1, maPhieuCanKiemTra);
            }
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    danhSach.add(r.getString(1));
                }
            }
        }
        int daTao = 0;
        for (String maPhieu : danhSach) {
            try (Connection c = ConnectDB.getConnection()) {
                c.setAutoCommit(false);
                try {
                    if (PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieu)
                            && BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p "
                                    + "WHERE p.maPhieuTNSC = ? AND " + THIEU_YEU_CAU_BAO_GIA, maPhieu)
                            && guiThieuTheoBaoGia(c, maPhieu, "HE_THONG") != null) {
                        daTao++;
                    }
                    c.commit();
                } catch (SQLException | RuntimeException ex) {
                    c.rollback();
                    throw ex;
                }
            }
        }
        return daTao;
    }

    private static String guiThieuTheoBaoGia(Connection c, String maPhieu, String tenDangNhap) throws SQLException {
        BaoGiaSuaChua ban = BaoGiaSuaChua_Dao.doc(c, maPhieu, true);
        String maYC = ban == null ? null : taoTheoBaoGia(c, maPhieu, ban, tenDangNhap);
        if (maYC != null) {
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE PhieuTiepNhanVaSuaChua SET trangThai = N'Chờ phụ tùng' WHERE maPhieuTNSC = ?")) {
                s.setString(1, maPhieu);
                s.executeUpdate();
            }
        }
        return maYC;
    }

    /** Gọi bên trong transaction đang khóa phiếu và đã ghi xác nhận báo giá. */
    static String taoTheoBaoGia(Connection c, String maPhieu, BaoGiaSuaChua ban, String tenDangNhap) throws SQLException {
        if (ban.dong().stream().noneMatch(BaoGiaSuaChua.Dong::phuTung)
                || BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuYeuCauXuatKho WHERE maPhieuTNSC = ? "
                        + "AND phienBanBaoGia IS NOT NULL AND trangThai = N'Chờ xuất'", maPhieu)) {
            return null;
        }
        Map<String, Integer> conLai = docSoLuongConBaoGia(c, maPhieu);
        if (conLai.values().stream().noneMatch(sl -> sl > 0)) {
            return null;
        }
        String maKtv = ban.dong().stream().filter(d -> !d.phuTung() && !DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.ma()))
                .map(BaoGiaSuaChua.Dong::maTho).filter(java.util.Objects::nonNull).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Báo giá chưa có KTV phụ trách hạng mục sửa."));
        String maYC = nextId(c, true);
        try (PreparedStatement s = c.prepareStatement("INSERT INTO PhieuYeuCauXuatKho "
                + "(maPhieuYC, ngayYeuCau, trangThai, maPhieuTNSC, maNV_KyThuat, phienBanBaoGia) "
                + "VALUES (?, GETDATE(), N'Chờ xuất', ?, ?, ?)")) {
            s.setString(1, maYC);
            s.setString(2, maPhieu);
            s.setString(3, maKtv);
            s.setInt(4, ban.phienBan());
            s.executeUpdate();
        }
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO ChiTietYeuCauXuatKho (maPhieuYC, maSKU, soLuong) VALUES (?, ?, ?)")) {
            for (Map.Entry<String, Integer> dong : conLai.entrySet()) {
                if (dong.getValue() > 0) {
                    s.setString(1, maYC);
                    s.setString(2, dong.getKey());
                    s.setInt(3, dong.getValue());
                    s.addBatch();
                }
            }
            s.executeBatch();
        }
        new NhatKy_Dao().ghi(c, tenDangNhap, "Tạo yêu cầu xuất từ báo giá", maYC, null,
                maPhieu + " — Bản " + ban.phienBan());
        return maYC;
    }

    public String getThongTinXe(String maPhieuTNSC) throws SQLException {
        String sql = "SELECT x.hangXe, x.dongXe, x.doiXe, x.bienSo "
                + "FROM PhieuTiepNhanVaSuaChua p JOIN Xe x ON x.bienSo = p.bienSo "
                + "WHERE p.maPhieuTNSC = ?";
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maPhieuTNSC);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String h = rs.getString("hangXe");
                    String d = rs.getString("dongXe");
                    int doi = rs.getInt("doiXe");
                    String bs = rs.getString("bienSo");
                    return h + " " + d + " • " + doi + " • " + bs;
                }
            }
        }
        return "---";
    }

    public String getTomTatPhuTungYeuCau(String maPhieuYC) throws SQLException {
        String sql = "SELECT " + TOM_TAT_PHU_TUNG + " FROM PhieuYeuCauXuatKho y WHERE y.maPhieuYC = ?";
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maPhieuYC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "---";
            }
        }
    }

    public record TomTatYeuCau(String ma, TrangThaiYeuCauXuat trangThai, String phuTung, String lyDoTuChoi) {}

    public List<TomTatYeuCau> tomTatTheoPhieuSuaChua(String maPhieu) throws SQLException {
        String sql = "SELECT y.maPhieuYC, y.trangThai, y.lyDoTuChoi, " + TOM_TAT_PHU_TUNG + " AS phuTung "
                + "FROM PhieuYeuCauXuatKho y WHERE y.maPhieuTNSC = ? "
                + "ORDER BY y.ngayYeuCau DESC, y.maPhieuYC DESC";
        List<TomTatYeuCau> ketQua = new ArrayList<>();
        try (Connection c = ConnectDB.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    ketQua.add(new TomTatYeuCau(r.getString("maPhieuYC"), TrangThaiYeuCauXuat.fromDb(r.getString("trangThai")),
                            r.getString("phuTung"), r.getString("lyDoTuChoi")));
                }
            }
        }
        return ketQua;
    }

    public List<ChiTietYeuCauXuatKho> getChiTietByMaPhieuYC(String maPhieuYC) throws SQLException {
        String sql = "SELECT ct.maPhieuYC, ct.maSKU, ct.soLuong, pt.tenPhuTung, pt.hangSanXuat, pt.viTriLuuKho, pt.soLuongTon, pt.nguongCanhBao, pt.giaBanLe "
                + "FROM ChiTietYeuCauXuatKho ct "
                + "JOIN PhuTung pt ON pt.maSKU = ct.maSKU "
                + "WHERE ct.maPhieuYC = ? ORDER BY ct.maSKU ASC";
        List<ChiTietYeuCauXuatKho> list = new ArrayList<>();
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maPhieuYC);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PhuTung pt = new PhuTung(rs.getString("maSKU"));
                    pt.setTenPhuTung(rs.getString("tenPhuTung"));
                    pt.setHangSanXuat(rs.getString("hangSanXuat"));
                    pt.setViTriLuuKho(rs.getString("viTriLuuKho"));
                    pt.setSoLuongTon(rs.getInt("soLuongTon"));
                    pt.setNguongCanhBao(rs.getInt("nguongCanhBao"));
                    pt.setGiaBanLe(rs.getDouble("giaBanLe"));
                    list.add(new ChiTietYeuCauXuatKho(new PhieuYeuCauXuatKho(rs.getString("maPhieuYC")), pt,
                            rs.getInt("soLuong")));
                }
            }
        }
        return list;
    }

    /**
     * Kiểm tra phiếu sửa chữa đã có Hóa đơn còn hiệu lực hay chưa (loại trừ trạng thái 'Đã hủy').
     */
    public boolean coYeuCauXuatKho(String maPhieuTNSC) throws SQLException {
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM PhieuYeuCauXuatKho WHERE maPhieuTNSC = ?")) {
            ps.setString(1, maPhieuTNSC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean kiemTraTonTaiHoaDonHopLe(String maPhieuTNSC) throws SQLException {
        String sql = "SELECT 1 FROM HoaDon WHERE maPhieuTNSC = ? AND trangThaiThanhToan <> N'Đã hủy'";
        try (Connection c = ConnectDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, maPhieuTNSC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean insertWithDetails(PhieuYeuCauXuatKho phieu, List<ChiTietYeuCauXuatKho> chiTietList,
            String tenDangNhap) throws SQLException {
        String sqlPhieu = "INSERT INTO PhieuYeuCauXuatKho(maPhieuYC, ngayYeuCau, ngayXuat, trangThai, maPhieuTNSC, maNV_KyThuat, maNV_ThuKho) "
                + "VALUES(?, ?, ?, ?, ?, ?, ?)";
        String sqlChiTiet = "INSERT INTO ChiTietYeuCauXuatKho(maPhieuYC, maSKU, soLuong) VALUES(?, ?, ?)";
        String sqlUpdatePTNSC = "UPDATE PhieuTiepNhanVaSuaChua SET trangThai = N'Chờ phụ tùng' "
                + "WHERE maPhieuTNSC = ? AND trangThai NOT IN (N'Hoàn thành', N'Đã hủy')";

        try (Connection c = ConnectDB.getConnection()) {
            boolean oldAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement psPhieu = c.prepareStatement(sqlPhieu);
                 PreparedStatement psCT = c.prepareStatement(sqlChiTiet);
                 PreparedStatement psUpdate = c.prepareStatement(sqlUpdatePTNSC)) {

                String maPhieu = phieu.getPhieu().getMaPhieuTNSC();
                kiemTraPhieuDuocXuat(c, maPhieu);
                if (BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = ? AND canBaoGia = 1", maPhieu)) {
                    throw new SQLException("Yêu cầu vật tư của phiếu này được tạo tự động từ báo giá đã chốt.");
                }
                psPhieu.setString(1, phieu.getMaPhieuYC());
                psPhieu.setTimestamp(2, Timestamp.valueOf(phieu.getNgayYeuCau()));
                if (phieu.getNgayXuat() != null) {
                    psPhieu.setTimestamp(3, Timestamp.valueOf(phieu.getNgayXuat()));
                } else {
                    psPhieu.setNull(3, Types.TIMESTAMP);
                }
                psPhieu.setString(4, phieu.getTrangThai().getText());
                psPhieu.setString(5, phieu.getPhieu().getMaPhieuTNSC());
                psPhieu.setString(6, phieu.getKyThuatVien().getMaNV());
                if (phieu.getThuKho() != null) {
                    psPhieu.setString(7, phieu.getThuKho().getMaNV());
                } else {
                    psPhieu.setNull(7, Types.VARCHAR);
                }
                psPhieu.executeUpdate();

                for (ChiTietYeuCauXuatKho ct : chiTietList) {
                    psCT.setString(1, phieu.getMaPhieuYC());
                    psCT.setString(2, ct.getPhuTung().getMaSKU());
                    psCT.setInt(3, ct.getSoLuong());
                    psCT.addBatch();
                }
                psCT.executeBatch();

                psUpdate.setString(1, phieu.getPhieu().getMaPhieuTNSC());
                if (psUpdate.executeUpdate() != 1) {
                    throw new SQLException("Phiếu sửa chữa " + phieu.getPhieu().getMaPhieuTNSC()
                            + " đã hoàn thành hoặc đã hủy nên không thể yêu cầu phụ tùng.");
                }

                new NhatKy_Dao().ghi(c, tenDangNhap, "Lập phiếu yêu cầu xuất kho", phieu.getMaPhieuYC(), null,
                        "Phiếu sửa chữa " + phieu.getPhieu().getMaPhieuTNSC());

                c.commit();
                c.setAutoCommit(oldAutoCommit);
                return true;
            } catch (SQLException ex) {
                c.rollback();
                c.setAutoCommit(oldAutoCommit);
                throw ex;
            }
        }
    }

    public boolean duyetXuatKho(String maPhieuYC, String maPhieuTNSC, String maNVThuKho,
            List<ChiTietYeuCauXuatKho> chiTietList, String tenDangNhap, Function<PhieuTiepNhanVaSuaChua, TrangThaiPhieu> trangThaiSauKiemTra) throws SQLException {
        // Xuất thêm cùng mã cho phiếu: cộng số lượng, giữ giá của lần xuất đầu để hóa đơn không đổi giá phần đã xuất.
        String sqlUpsertCTPT = "IF EXISTS (SELECT 1 FROM ChiTietSuaChua_PhuTung WHERE maPhieuTNSC = ? AND maSKU = ?) "
                + "UPDATE ChiTietSuaChua_PhuTung SET soLuongSuDung = soLuongSuDung + ? WHERE maPhieuTNSC = ? AND maSKU = ? "
                + "ELSE INSERT INTO ChiTietSuaChua_PhuTung(maPhieuTNSC, maSKU, soLuongSuDung, giaBanThucTe) "
                + "VALUES (?, ?, ?, ?)";
        String sqlUpdateYC = "UPDATE PhieuYeuCauXuatKho SET trangThai = N'Đã xuất', ngayXuat = GETDATE(), maNV_ThuKho = ? "
                + "WHERE maPhieuYC = ? AND maPhieuTNSC = ? AND trangThai = N'Chờ xuất'";

        try (Connection c = ConnectDB.getConnection()) {
            boolean oldAuto = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement psCTPT = c.prepareStatement(sqlUpsertCTPT);
                 PreparedStatement psYC = c.prepareStatement(sqlUpdateYC)) {
                kiemTraPhieuDuocXuat(c, maPhieuTNSC);
                if (chiTietList.isEmpty()) {
                    throw new SQLException("Yêu cầu xuất kho không có phụ tùng.");
                }
                java.util.Map<String, Double> giaChot = kiemTraChiTietDuyet(c, maPhieuTNSC, maPhieuYC, chiTietList);

                // Đổi trạng thái trước: yêu cầu đã xử lý dừng ở đây, không trừ kho lần nữa.
                psYC.setString(1, maNVThuKho);
                psYC.setString(2, maPhieuYC);
                psYC.setString(3, maPhieuTNSC);
                if (psYC.executeUpdate() != 1) {
                    throw new SQLException("Yêu cầu " + maPhieuYC + " không còn chờ xuất. Bấm Tải dữ liệu để xem lại.");
                }

                for (ChiTietYeuCauXuatKho ct : chiTietList) {
                    PhuTung_Dao.xuatTon(c, ct.getPhuTung().getMaSKU(), ct.getSoLuong());

                    psCTPT.setString(1, maPhieuTNSC);
                    psCTPT.setString(2, ct.getPhuTung().getMaSKU());
                    psCTPT.setInt(3, ct.getSoLuong());
                    psCTPT.setString(4, maPhieuTNSC);
                    psCTPT.setString(5, ct.getPhuTung().getMaSKU());
                    psCTPT.setString(6, maPhieuTNSC);
                    psCTPT.setString(7, ct.getPhuTung().getMaSKU());
                    psCTPT.setInt(8, ct.getSoLuong());
                    psCTPT.setDouble(9, giaChot.getOrDefault(ct.getPhuTung().getMaSKU(), ct.getPhuTung().getGiaBanLe()));
                    psCTPT.executeUpdate();
                }

                capNhatSauXuatKho(c, maPhieuTNSC, trangThaiSauKiemTra);

                new NhatKy_Dao().ghi(c, tenDangNhap, "Duyệt xuất kho phụ tùng", maPhieuYC, null,
                        "Phiếu sửa chữa " + maPhieuTNSC);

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

    private static void kiemTraPhieuDuocXuat(Connection c, String maPhieu) throws SQLException {
        if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieu)
                || !BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ? AND "
                        + PhieuTiepNhanVaSuaChua_Dao.NOT_LOCKED, maPhieu)) {
            throw new SQLException("Phiếu đã hủy hoặc đã có hóa đơn, không thể yêu cầu phụ tùng.");
        }
        if (!BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ? AND "
                + BaoGiaSuaChua_Dao.DUOC_THUC_HIEN, maPhieu)) {
            throw new SQLException("Chỉ được yêu cầu hoặc xuất phụ tùng khi khách đã chốt.");
        }
    }

    private static Map<String, Integer> docSoLuongConBaoGia(Connection c, String maPhieu) throws SQLException {
        String sql = "SELECT d.maHangMuc, d.soLuong - COALESCE(t.soLuongSuDung, 0) "
                + "- COALESCE((SELECT SUM(CAST(x.soLuong AS BIGINT)) FROM ChiTietYeuCauXuatKho x "
                + "JOIN PhieuYeuCauXuatKho y ON y.maPhieuYC = x.maPhieuYC WHERE y.maPhieuTNSC = b.maPhieuTNSC "
                + "AND y.trangThai = N'Chờ xuất' AND x.maSKU = d.maHangMuc), 0) "
                + "FROM BaoGiaSuaChua b JOIN ChiTietBaoGia d ON d.maPhieuTNSC = b.maPhieuTNSC AND d.phienBan = b.phienBan "
                + "LEFT JOIN ChiTietSuaChua_PhuTung t ON t.maPhieuTNSC = b.maPhieuTNSC AND t.maSKU = d.maHangMuc "
                + "WHERE b.maPhieuTNSC = ? AND b.trangThai = 'DA_CHOT' AND d.loai = 'P'";
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            try (ResultSet r = s.executeQuery()) {
                java.util.Map<String, Integer> ketQua = new java.util.HashMap<>();
                while (r.next()) {
                    ketQua.put(r.getString(1), (int) Math.max(0, r.getLong(2)));
                }
                return ketQua;
            }
        }
    }

    private static java.util.Map<String, Double> kiemTraChiTietDuyet(Connection c, String maPhieu, String maYC,
            List<ChiTietYeuCauXuatKho> chiTiet) throws SQLException {
        java.util.Map<String, Double> gia = new java.util.HashMap<>();
        if (!BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = ? AND canBaoGia = 1", maPhieu)) {
            return gia;
        }
        String sql = "SELECT x.maSKU, x.soLuong, d.donGia FROM ChiTietYeuCauXuatKho x "
                + "JOIN BaoGiaSuaChua b ON b.maPhieuTNSC = ? AND b.trangThai = 'DA_CHOT' "
                + "JOIN ChiTietBaoGia d ON d.maPhieuTNSC = b.maPhieuTNSC AND d.phienBan = b.phienBan AND d.loai = 'P' "
                + "AND d.maHangMuc = x.maSKU LEFT JOIN ChiTietSuaChua_PhuTung t "
                + "ON t.maPhieuTNSC = b.maPhieuTNSC AND t.maSKU = x.maSKU "
                + "WHERE x.maPhieuYC = ? AND x.soLuong <= d.soLuong - COALESCE(t.soLuongSuDung, 0)";
        java.util.Map<String, Integer> soLuong = new java.util.HashMap<>();
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, maPhieu);
            s.setString(2, maYC);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    soLuong.put(r.getString(1), r.getInt(2));
                    gia.put(r.getString(1), r.getDouble(3));
                }
            }
        }
        for (ChiTietYeuCauXuatKho x : chiTiet) {
            if (!java.util.Objects.equals(soLuong.remove(x.getPhuTung().getMaSKU()), x.getSoLuong())) {
                throw new SQLException("Số lượng xuất phải đúng với yêu cầu đã gửi theo báo giá.");
            }
        }
        if (!soLuong.isEmpty()) {
            throw new SQLException("Yêu cầu xuất kho đã thay đổi.");
        }
        return gia;
    }

    /** Trả về false khi yêu cầu không còn chờ xuất. */
    public boolean tuChoiYeuCau(String maPhieuYC, String maNVThuKho, String tenDangNhap,
            String lyDo, Function<PhieuTiepNhanVaSuaChua, TrangThaiPhieu> trangThaiSauKiemTra) throws SQLException {
        String sql = "UPDATE PhieuYeuCauXuatKho SET trangThai = N'Từ chối', maNV_ThuKho = ?, lyDoTuChoi = ? "
                + "WHERE maPhieuYC = ? AND trangThai = N'Chờ xuất'";
        try (Connection c = ConnectDB.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql);
                 PreparedStatement doc = c.prepareStatement("SELECT maPhieuTNSC FROM PhieuYeuCauXuatKho WHERE maPhieuYC = ?")) {
                doc.setString(1, maPhieuYC);
                String maPhieu;
                try (ResultSet rs = doc.executeQuery()) {
                    if (!rs.next()) {
                        c.rollback();
                        return false;
                    }
                    maPhieu = rs.getString(1);
                }
                PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(c, maPhieu);
                ps.setString(1, maNVThuKho);
                ps.setNString(2, lyDo);
                ps.setString(3, maPhieuYC);
                if (ps.executeUpdate() != 1) {
                    c.rollback();
                    return false;
                }
                capNhatSauXuatKho(c, maPhieu, trangThaiSauKiemTra);
                new NhatKy_Dao().ghi(c, tenDangNhap, "Từ chối yêu cầu xuất kho", maPhieuYC, null, lyDo);
                c.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }
}
