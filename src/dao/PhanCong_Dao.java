package dao;

import connection.ConnectDB;
import entity.DichVu;
import entity.NhanVien;
import util.PhanCongTuDong;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Đọc ứng viên và hàng đợi; việc chọn ai do NghiepVuPhieu.chonKyThuatVien quyết định. */
public class PhanCong_Dao {

    /** Người làm được từng dịch vụ, theo mã dịch vụ; chỉ kỹ thuật viên có tài khoản đang hoạt động. */
    public Map<String, List<PhanCongTuDong.UngVien>> docUngVien(List<DichVu> dichVu) throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            return docUngVien(connection, dichVu);
        }
    }

    /** Việc chưa xong của từng kỹ thuật viên, theo mã nhân viên. */
    public Map<String, PhanCongTuDong.HangDoi> docHangDoi() throws SQLException {
        try (Connection connection = ConnectDB.getConnection()) {
            return docHangDoi(connection);
        }
    }

    private Map<String, List<PhanCongTuDong.UngVien>> docUngVien(Connection connection, List<DichVu> dichVu) throws SQLException {
        if (dichVu == null || dichVu.isEmpty()) {
            return new HashMap<>();
        }
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < dichVu.size(); i++) {
            in.append(i == 0 ? "?" : ", ?");
        }
        String sql = "SELECT k.maDichVu, ca.maCa, ca.tenCa, ca.gioBatDau, ca.gioKetThuc, "
                + NhanVien_Dao.cotNhanVien("n", "") + " "
                + "FROM NhanVien_DichVu k JOIN NhanVien n ON n.maNV = k.maNV "
                // Chỉ người đăng nhập được với vai trò kỹ thuật viên mới thấy và làm được việc được giao.
                + "JOIN TaiKhoan t ON t.maNV = n.maNV AND t.trangThai = 1 AND t.vaiTro = N'Kỹ thuật viên' "
                + "LEFT JOIN CaLamViec ca ON ca.maCa = n.maCa "
                + "WHERE k.maDichVu IN (" + in + ") ORDER BY n.maNV";
        Map<String, List<PhanCongTuDong.UngVien>> ketQua = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < dichVu.size(); i++) {
                statement.setString(i + 1, dichVu.get(i).getMaDichVu());
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    NhanVien nhanVien = NhanVien_Dao.docNhanVien(rs, "");
                    nhanVien.setCaLamViec(NhanVien_Dao.docCa(rs));
                    ketQua.computeIfAbsent(rs.getString("maDichVu"), k -> new ArrayList<>())
                            .add(new PhanCongTuDong.UngVien(nhanVien));
                }
            }
        }
        return ketQua;
    }

    /** Số việc chưa xong đang làm của mỗi KTV (bỏ qua phiếu đã xong, đã hủy hoặc đang chờ phụ tùng). */
    private Map<String, PhanCongTuDong.HangDoi> docHangDoi(Connection connection) throws SQLException {
        String sql = "SELECT c.maNV_KyThuat, COUNT(*) AS soViec "
                + "FROM ChiTietSuaChua_DichVu c "
                + "JOIN PhieuTiepNhanVaSuaChua p ON p.maPhieuTNSC = c.maPhieuTNSC "
                + "WHERE c.maNV_KyThuat IS NOT NULL AND c.trangThaiTienDo <> N'Hoàn thành' "
                + "AND p.trangThai NOT IN (N'Hoàn thành', N'Đã hủy', N'Chờ phụ tùng') "
                + "GROUP BY c.maNV_KyThuat";
        Map<String, PhanCongTuDong.HangDoi> ketQua = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                ketQua.put(rs.getString("maNV_KyThuat"), new PhanCongTuDong.HangDoi(rs.getInt("soViec")));
            }
        }
        return ketQua;
    }
}
