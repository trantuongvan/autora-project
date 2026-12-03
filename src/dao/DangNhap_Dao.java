package dao;

import connection.ConnectDB;
import util.PhienDangNhap;
import entity.VaiTro;
import util.MatKhauUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DangNhap_Dao {

    /** Chuẩn hóa mã nhân viên gõ tay (ví dụ nv1, NV001 -> NV0001). */
    public static String chuanHoaMaNV(String dauVao) {
        if (dauVao == null) {
            return "";
        }
        String s = dauVao.trim();
        if (s.matches("^(?i)NV\\d{1,4}$")) {
            return String.format("NV%04d", Integer.parseInt(s.substring(2)));
        }
        return s;
    }

    /**
     * Trả về phiên khi đúng mã nhân viên, mật khẩu và tài khoản đang hoạt động; ngược lại trả về null.
     */
    public PhienDangNhap xacThuc(String maNV, String matKhau) throws SQLException {
        if (maNV == null || matKhau == null) {
            return null;
        }
        String maChuan = chuanHoaMaNV(maNV);
        if (maChuan.isEmpty()) {
            return null;
        }
        String sql = "SELECT t.tenDangNhap, t.maNV, n.hoTen, t.vaiTro, t.matKhau "
                + "FROM TaiKhoan t JOIN NhanVien n ON n.maNV = t.maNV "
                + "WHERE t.maNV = ? AND t.trangThai = 1";
        try (Connection connection = ConnectDB.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, maChuan);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next() || !MatKhauUtil.kiemTra(matKhau, rs.getString("matKhau"))) {
                    return null;
                }
                return new PhienDangNhap(
                        rs.getString("tenDangNhap"),
                        rs.getString("maNV"),
                        rs.getString("hoTen"),
                        VaiTro.fromDb(rs.getString("vaiTro")));
            }
        }
    }

    /** Trả về false khi không có tài khoản của nhân viên này. Controller phải xác thực chủ cửa hàng trước khi gọi. */
    public boolean datLaiMatKhau(String maNV, String matKhauMoi, String nguoiXacNhan) throws SQLException {
        String maChuan = chuanHoaMaNV(maNV);
        if (maChuan.isEmpty()) {
            return false;
        }
        String sql = "UPDATE TaiKhoan SET matKhau = ? WHERE maNV = ?";
        try (Connection connection = ConnectDB.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, MatKhauUtil.bam(matKhauMoi));
                statement.setString(2, maChuan);
                if (statement.executeUpdate() != 1) {
                    connection.rollback();
                    return false;
                }
                // Không ghi giá trị mật khẩu vào nhật ký.
                new NhatKy_Dao().ghi(connection, nguoiXacNhan, "Đặt lại mật khẩu", maChuan, null, null);
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Mở rồi đóng một kết nối; ném SQLException khi CSDL không sẵn sàng. */
    public void kiemTraKetNoi() throws SQLException {
        try (Connection ketNoi = ConnectDB.getConnection()) {
            ketNoi.isValid(2);
        }
    }
}
