package dao;

import connection.ConnectDB;
import entity.ChiTietSuaChua_DichVu;
import entity.ChiTietSuaChua_PhuTung;
import entity.HinhThucKhuyenMai;
import entity.HinhThucThanhToan;
import entity.HoaDon;
import entity.KhachHang;
import entity.KhuyenMai;
import entity.PhamViKhuyenMai;
import entity.PhieuTiepNhanVaSuaChua;
import entity.PhuTung;
import entity.Thue;
import entity.TrangThaiHoaDon;
import entity.TrangThaiPhieu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Hóa đơn: tra cứu, lập, thanh toán công nợ và hủy. Mọi số tiền được tính lại trong transaction. */
public class HoaDon_Dao {
    private static final String SELECT_HOA_DON =
            "SELECT h.maHD, h.maPhieuTNSC, h.ngayLap, h.tongTienCong, h.tongTienPhuTung, h.tongTienGiam, "
            + "h.tongTienVAT, h.tongThanhToan, h.hinhThucThanhToan, h.trangThaiThanhToan, h.lyDoHuy, "
            + "h.maKM, t.maThue, t.tenLoaiThue, COALESCE(b.thueSuat, t.thueSuat) AS thueSuat, "
            + PhieuTiepNhanVaSuaChua_Dao.COT_XE + " "
            + "FROM HoaDon h "
            + "JOIN PhieuTiepNhanVaSuaChua p ON p.maPhieuTNSC = h.maPhieuTNSC "
            + "JOIN Xe x ON x.bienSo = p.bienSo "
            + "JOIN KhachHang k ON k.maKH = p.maKH "
            + "LEFT JOIN Thue t ON t.maThue = h.maThue "
            + "LEFT JOIN BaoGiaSuaChua b ON b.maPhieuTNSC = p.maPhieuTNSC AND b.trangThai = 'DA_CHOT' ";

    private static final String SINH_MA_HD =
            "SELECT 'HD' + RIGHT('000000' + CAST(COALESCE(MAX(TRY_CONVERT(INT, SUBSTRING(maHD, 3, 18))), 0) + 1 "
            + "AS VARCHAR(18)), 6) FROM HoaDon ";

    private static final String KHUYEN_MAI_HOP_LE =
            "KhuyenMai.trangThai = 1 "
            + "AND CAST(GETDATE() AS DATE) BETWEEN CAST(KhuyenMai.thoiGianBatDau AS DATE) AND CAST(KhuyenMai.thoiGianKetThuc AS DATE) "
            + "AND (KhuyenMai.soLuotToiDa IS NULL OR " + KhuyenMai_Dao.SO_LUOT_DA_DUNG + " < KhuyenMai.soLuotToiDa)";

    private final NhatKy_Dao nhatKyDao = new NhatKy_Dao();

    public List<HoaDon> search(String tuKhoa, TrangThaiHoaDon trangThai, HinhThucThanhToan hinhThuc,
            LocalDate tuNgay, LocalDate denNgay) throws SQLException {
        String key = tuKhoa == null ? "" : tuKhoa.trim();
        String sql = SELECT_HOA_DON
                + "WHERE (? = N'' OR h.maHD LIKE ? OR h.maPhieuTNSC LIKE ? OR k.soDienThoai LIKE ? OR p.bienSo LIKE ?) "
                + "AND (? = N'' OR h.trangThaiThanhToan = ?) "
                + "AND (? = N'' OR h.hinhThucThanhToan = ?) ";
        if (tuNgay != null) {
            sql += "AND h.ngayLap >= ? ";
        }
        if (denNgay != null) {
            sql += "AND h.ngayLap < ? ";
        }
        sql += "ORDER BY h.ngayLap DESC, h.maHD DESC";

        List<HoaDon> ketQua = new ArrayList<>();
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            for (int i = 2; i <= 5; i++) {
                statement.setString(i, "%" + key + "%");
            }
            String chuoiTrangThai = trangThai == null ? "" : trangThai.getText();
            String chuoiHinhThuc = hinhThuc == null ? "" : hinhThuc.getText();
            statement.setString(6, chuoiTrangThai);
            statement.setString(7, chuoiTrangThai);
            statement.setString(8, chuoiHinhThuc);
            statement.setString(9, chuoiHinhThuc);
            int index = 10;
            if (tuNgay != null) {
                statement.setTimestamp(index++, Timestamp.valueOf(tuNgay.atStartOfDay()));
            }
            if (denNgay != null) {
                statement.setTimestamp(index, Timestamp.valueOf(denNgay.plusDays(1).atStartOfDay()));
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ketQua.add(mapHoaDon(rs));
                }
            }
        }
        return ketQua;
    }

    public HoaDon findById(String maHD) throws SQLException {
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(SELECT_HOA_DON + "WHERE h.maHD = ?")) {
            statement.setString(1, maHD);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? mapHoaDon(rs) : null;
            }
        }
    }

    /** Phiếu đủ điều kiện lập hóa đơn, kèm xe và chủ xe. */
    public List<PhieuTiepNhanVaSuaChua> findPhieuChoLap() throws SQLException {
        String sql = "SELECT p.maPhieuTNSC, " + PhieuTiepNhanVaSuaChua_Dao.COT_XE + " FROM PhieuTiepNhanVaSuaChua p "
                + "JOIN Xe x ON x.bienSo = p.bienSo JOIN KhachHang k ON k.maKH = p.maKH "
                + "WHERE p.trangThai = N'Hoàn thành' AND p.chiKiemTra = 0 AND " + BaoGiaSuaChua_Dao.DUOC_THUC_HIEN
                + " AND NOT EXISTS (SELECT 1 FROM HoaDon h "
                + "WHERE h.maPhieuTNSC = p.maPhieuTNSC AND h.trangThaiThanhToan <> N'Đã hủy') "
                + "ORDER BY p.thoiGianTiepNhan DESC";
        List<PhieuTiepNhanVaSuaChua> ketQua = new ArrayList<>();
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(rs.getString("maPhieuTNSC"));
                phieu.setTrangThai(TrangThaiPhieu.HOAN_THANH);
                phieu.setXe(PhieuTiepNhanVaSuaChua_Dao.docXe(rs));
                ketQua.add(phieu);
            }
        }
        return ketQua;
    }

    /** Phiếu kèm xe và chủ xe; null khi không có phiếu. */
    public PhieuTiepNhanVaSuaChua findThongTinPhieu(String maPhieu) throws SQLException {
        String sql = "SELECT p.maPhieuTNSC, p.trangThai, " + BaoGiaSuaChua_Dao.COT_TRANG_THAI + ", " + PhieuTiepNhanVaSuaChua_Dao.COT_XE + " "
                + "FROM PhieuTiepNhanVaSuaChua p JOIN Xe x ON x.bienSo = p.bienSo "
                + "JOIN KhachHang k ON k.maKH = p.maKH WHERE p.maPhieuTNSC = ?";
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(rs.getString("maPhieuTNSC"));
                phieu.setTrangThai(TrangThaiPhieu.fromDb(rs.getString("trangThai")));
                BaoGiaSuaChua_Dao.docTrangThai(rs, phieu);
                phieu.setXe(PhieuTiepNhanVaSuaChua_Dao.docXe(rs));
                return phieu;
            }
        }
    }

    public boolean coHoaDonHieuLuc(String maPhieu) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            return coHoaDonHieuLuc(connection, maPhieu);
        }
    }

    private static boolean coHoaDonHieuLuc(Connection connection, String maPhieu) throws SQLException {
        String sql = "SELECT 1 FROM HoaDon WHERE maPhieuTNSC = ? AND trangThaiThanhToan <> N'Đã hủy'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<ChiTietSuaChua_DichVu> findDichVu(String maPhieu) throws SQLException {
        return new ChiTietSuaChua_DichVu_Dao().findByPhieu(maPhieu);
    }

    public List<ChiTietSuaChua_PhuTung> findPhuTung(String maPhieu) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            return docPhuTung(connection, maPhieu);
        }
    }

    public List<KhuyenMai> findKhuyenMaiHopLe() throws SQLException {
        String sql = "SELECT maKM, tenChuongTrinh, hinhThuc, giaTri, thoiGianBatDau, thoiGianKetThuc, trangThai, phamViApDung "
                + "FROM KhuyenMai WHERE " + KHUYEN_MAI_HOP_LE + " ORDER BY maKM";
        List<KhuyenMai> ketQua = new ArrayList<>();
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                KhuyenMai km = new KhuyenMai(rs.getString("maKM"), rs.getString("tenChuongTrinh"), HinhThucKhuyenMai.fromDb(rs.getString("hinhThuc")),
                        rs.getDouble("giaTri"), rs.getTimestamp("thoiGianBatDau").toLocalDateTime().toLocalDate(),
                        rs.getTimestamp("thoiGianKetThuc").toLocalDateTime().toLocalDate(), rs.getBoolean("trangThai"));
                km.setPhamViApDung(PhamViKhuyenMai.fromDb(rs.getString("phamViApDung")));
                ketQua.add(km);
            }
        }
        return ketQua;
    }

    /** Mã dự kiến để in lên nội dung QR trước khi lưu. */
    public String duDoanMaHD() throws SQLException {
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(SINH_MA_HD);
                ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getString(1);
        }
    }

    /**
     * Lưu hóa đơn đã tính sẵn tiền trong một transaction, không đổi tồn kho vì phụ tùng đã trừ lúc duyệt xuất kho.
     * Từ chối khi dữ liệu phiếu đã đổi so với lúc tính, để không lưu số tiền cũ. Trả về mã hóa đơn.
     */
    public String lapHoaDon(String maPhieu, HoaDon hoaDon, String maNV) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!PhieuTiepNhanVaSuaChua_Dao.khoaDeCapNhat(connection, maPhieu)) {
                    throw new SQLException("Phiếu sửa chữa không tồn tại.");
                }
                kiemTraPhieu(connection, maPhieu);
                entity.BaoGiaSuaChua baoGia = BaoGiaSuaChua_Dao.doc(connection, maPhieu, true);
                if (baoGia == null && hoaDon.getKhuyenMai() != null) {
                    giuLuotKhuyenMai(connection, hoaDon.getKhuyenMai().getMaKM());
                }
                if (baoGia != null && (BaoGiaSuaChua_Dao.conThieuPhuTung(connection, maPhieu)
                        || baoGia.tienCong() != hoaDon.getTongTienCong() || baoGia.tienPhuTung() != hoaDon.getTongTienPhuTung()
                        || baoGia.tienGiam() != hoaDon.getTongTienGiam() || baoGia.tienVAT() != hoaDon.getTongTienVAT()
                        || baoGia.tongTien() != hoaDon.getTongThanhToan()
                        || !baoGia.thue().getMaThue().equals(hoaDon.getThue().getMaThue())
                        || !java.util.Objects.equals(baoGia.maKM(),
                                hoaDon.getKhuyenMai() == null ? null : hoaDon.getKhuyenMai().getMaKM()))) {
                    throw new SQLException("Hóa đơn phải khớp báo giá đã chốt và phụ tùng đã xuất đủ.");
                }
                if (Math.round(docTienCong(connection, maPhieu)) != hoaDon.getTongTienCong()
                        || Math.round(docTienPhuTung(connection, maPhieu)) != hoaDon.getTongTienPhuTung()) {
                    throw new SQLException("Dịch vụ hoặc phụ tùng của phiếu " + maPhieu + " vừa thay đổi. Vui lòng lập lại hóa đơn.");
                }
                String maHD = sinhMaHD(connection);
                themHoaDon(connection, maHD, maPhieu, maNV, hoaDon);
                connection.commit();
                return maHD;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private static void kiemTraPhieu(Connection connection, String maPhieu) throws SQLException {
        String sql = "SELECT p.trangThai, " + BaoGiaSuaChua_Dao.COT_TRANG_THAI
                + " FROM PhieuTiepNhanVaSuaChua p WHERE p.maPhieuTNSC = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Phiếu " + maPhieu + " không tồn tại.");
                }
                if (rs.getBoolean("chiKiemTra") || rs.getBoolean("canBaoGia") && !rs.getBoolean("daChotBaoGia")) {
                    throw new SQLException("Phiếu chỉ kiểm tra miễn phí hoặc chưa chốt báo giá không lập hóa đơn.");
                }
                if (TrangThaiPhieu.fromDb(rs.getString(1)) != TrangThaiPhieu.HOAN_THANH) {
                    throw new SQLException("Phiếu " + maPhieu + " chưa hoàn thành nên chưa lập được hóa đơn.");
                }
            }
        }
        // Phụ tùng chỉ vào hóa đơn sau khi duyệt xuất kho: lập lúc này sẽ tính thiếu tiền phụ tùng.
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM PhieuYeuCauXuatKho WHERE maPhieuTNSC = ? AND trangThai = N'Chờ xuất'")) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    throw new SQLException("Phiếu " + maPhieu + " còn yêu cầu phụ tùng chờ xuất kho. "
                            + "Hãy duyệt hoặc từ chối yêu cầu trước khi lập hóa đơn.");
                }
            }
        }
        if (coHoaDonHieuLuc(connection, maPhieu)) {
            throw new SQLException("Phiếu " + maPhieu + " đã có hóa đơn còn hiệu lực.");
        }
    }

    static void giuLuotKhuyenMai(Connection c, String maKM) throws SQLException {
        if (!BaoGiaSuaChua_Dao.coDong(c, "SELECT 1 FROM KhuyenMai WITH (UPDLOCK, HOLDLOCK) WHERE maKM = ?", maKM)
                || !khuyenMaiConHieuLuc(c, maKM)) {
            throw new SQLException("Khuyến mãi " + maKM + " đã hết hạn, ngừng áp dụng hoặc hết lượt. Hãy lập lại báo giá.");
        }
    }

    private static boolean khuyenMaiConHieuLuc(Connection connection, String maKM) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM KhuyenMai WHERE maKM = ? AND " + KHUYEN_MAI_HOP_LE)) {
            statement.setString(1, maKM);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static List<ChiTietSuaChua_PhuTung> docPhuTung(Connection connection, String maPhieu) throws SQLException {
        String sql = "SELECT t.maSKU, t.tenPhuTung, c.soLuongSuDung, c.giaBanThucTe "
                + "FROM ChiTietSuaChua_PhuTung c JOIN PhuTung t ON t.maSKU = c.maSKU "
                + "WHERE c.maPhieuTNSC = ? ORDER BY c.maSKU";
        List<ChiTietSuaChua_PhuTung> ketQua = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    PhuTung phuTung = new PhuTung(rs.getString("maSKU"));
                    phuTung.setTenPhuTung(rs.getString("tenPhuTung"));
                    ketQua.add(new ChiTietSuaChua_PhuTung(phieu, phuTung, rs.getInt("soLuongSuDung"),
                            rs.getDouble("giaBanThucTe")));
                }
            }
        }
        return ketQua;
    }

    private static double docTienPhuTung(Connection connection, String maPhieu) throws SQLException {
        String sql = "SELECT COALESCE(SUM(soLuongSuDung * giaBanThucTe), 0) FROM ChiTietSuaChua_PhuTung WHERE maPhieuTNSC = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getDouble(1);
            }
        }
    }

    private static double docTienCong(Connection connection, String maPhieu) throws SQLException {
        String sql = "SELECT COALESCE(SUM(tienCongThucTe), 0) FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maPhieu);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getDouble(1);
            }
        }
    }

    private static String sinhMaHD(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SINH_MA_HD);
                ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static void themHoaDon(Connection connection, String maHD, String maPhieu, String maNV, HoaDon hoaDon)
            throws SQLException {
        HinhThucThanhToan hinhThuc = hoaDon.getHinhThucThanhToan();
        // Hóa đơn công nợ chưa thu tiền nên chưa có ngày thanh toán và chưa tính vào doanh thu.
        String sql = "INSERT INTO HoaDon (maHD, maPhieuTNSC, maNV_Lap, maKM, maThue, ngayLap, tongTienCong, tongTienPhuTung, "
                + "tongTienGiam, tongTienVAT, tongThanhToan, hinhThucThanhToan, trangThaiThanhToan, ngayThanhToan) "
                + "VALUES (?, ?, ?, ?, ?, GETDATE(), ?, ?, ?, ?, ?, ?, ?, "
                + (hoaDon.getTrangThaiThanhToan() == TrangThaiHoaDon.CONG_NO ? "NULL" : "GETDATE()") + ")";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maHD);
            statement.setString(2, maPhieu);
            statement.setString(3, maNV);
            if (hoaDon.getKhuyenMai() == null) {
                statement.setNull(4, Types.VARCHAR);
            } else {
                statement.setString(4, hoaDon.getKhuyenMai().getMaKM());
            }
            statement.setString(5, hoaDon.getThue().getMaThue());
            statement.setDouble(6, hoaDon.getTongTienCong());
            statement.setDouble(7, hoaDon.getTongTienPhuTung());
            statement.setDouble(8, hoaDon.getTongTienGiam());
            statement.setDouble(9, hoaDon.getTongTienVAT());
            statement.setDouble(10, hoaDon.getTongThanhToan());
            statement.setString(11, hinhThuc.getText());
            statement.setString(12, hoaDon.getTrangThaiThanhToan().getText());
            statement.executeUpdate();
        }
    }

    /** Ghi nhận đã thu tiền hóa đơn công nợ; chỉ đổi khi hóa đơn vẫn đang là Công nợ. */
    public void thanhToanCongNo(String maHD, HinhThucThanhToan hinhThuc, String tenDangNhap) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try {
                double tong;
                String doc = "SELECT tongThanhToan FROM HoaDon "
                        + "WHERE maHD = ? AND trangThaiThanhToan = N'Công nợ'";
                try (PreparedStatement statement = connection.prepareStatement(doc)) {
                    statement.setString(1, maHD);
                    try (ResultSet rs = statement.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Hóa đơn " + maHD + " không còn ở trạng thái Công nợ.");
                        }
                        tong = rs.getDouble(1);
                    }
                }
                String ghi = "UPDATE HoaDon SET hinhThucThanhToan = ?, trangThaiThanhToan = N'Đã thanh toán', "
                        + "ngayThanhToan = GETDATE() WHERE maHD = ?";
                try (PreparedStatement statement = connection.prepareStatement(ghi)) {
                    statement.setString(1, hinhThuc.getText());
                    statement.setString(2, maHD);
                    statement.executeUpdate();
                }
                nhatKyDao.ghi(connection, tenDangNhap, "Thu tiền công nợ", maHD,
                        TrangThaiHoaDon.CONG_NO.getText(), hinhThuc.getText() + " - " + (long) tong);
                connection.commit();
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Hủy hóa đơn và ghi nhật ký trong một transaction. Phụ tùng vẫn nằm trên phiếu nên không hoàn kho. */
    public void huy(String maHD, String lyDo, String tenDangNhap) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String trangThaiCu;
                String maPhieu;
                String doc = "SELECT trangThaiThanhToan, maPhieuTNSC FROM HoaDon WHERE maHD = ?";
                try (PreparedStatement statement = connection.prepareStatement(doc)) {
                    statement.setString(1, maHD);
                    try (ResultSet rs = statement.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Hóa đơn " + maHD + " không tồn tại.");
                        }
                        trangThaiCu = rs.getString(1);
                        maPhieu = rs.getString(2);
                    }
                }
                String coBanGiao = "SELECT 1 FROM PhieuBanGiao WHERE maPhieuTNSC = ?";
                try (PreparedStatement statement = connection.prepareStatement(coBanGiao)) {
                    statement.setString(1, maPhieu);
                    try (ResultSet rs = statement.executeQuery()) {
                        if (rs.next()) {
                            throw new SQLException("Xe của hóa đơn " + maHD + " đã bàn giao nên không thể hủy.");
                        }
                    }
                }
                String ghi = "UPDATE HoaDon SET trangThaiThanhToan = N'Đã hủy', lyDoHuy = ? "
                        + "WHERE maHD = ? AND trangThaiThanhToan <> N'Đã hủy'";
                try (PreparedStatement statement = connection.prepareStatement(ghi)) {
                    statement.setString(1, lyDo);
                    statement.setString(2, maHD);
                    if (statement.executeUpdate() == 0) {
                        throw new SQLException("Hóa đơn " + maHD + " đã được hủy trước đó.");
                    }
                }
                nhatKyDao.ghi(connection, tenDangNhap, "Hủy hóa đơn", maHD, trangThaiCu,
                        TrangThaiHoaDon.DA_HUY.getText() + " - Lý do: " + lyDo);
                connection.commit();
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private HoaDon mapHoaDon(ResultSet rs) throws SQLException {
        Timestamp ngayLap = rs.getTimestamp("ngayLap");
        PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(rs.getString("maPhieuTNSC"));
        phieu.setXe(PhieuTiepNhanVaSuaChua_Dao.docXe(rs));
        String maKM = rs.getString("maKM");
        String maThue = rs.getString("maThue");
        return new HoaDon(rs.getString("maHD"), phieu,
                ngayLap == null ? null : ngayLap.toLocalDateTime(), rs.getDouble("tongTienCong"),
                rs.getDouble("tongTienPhuTung"), rs.getDouble("tongTienGiam"), rs.getDouble("tongTienVAT"),
                rs.getDouble("tongThanhToan"), HinhThucThanhToan.fromDb(rs.getString("hinhThucThanhToan")),
                TrangThaiHoaDon.fromDb(rs.getString("trangThaiThanhToan")),
                rs.getString("lyDoHuy"),
                maKM == null ? null : new KhuyenMai(maKM),
                maThue == null ? null : new Thue(maThue, rs.getString("tenLoaiThue"), rs.getDouble("thueSuat")));
    }
}
