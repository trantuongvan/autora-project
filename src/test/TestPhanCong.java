package test;

import connection.ConnectDB;
import dao.ChiTietSuaChua_DichVu_Dao;
import dao.DichVu_Dao;
import dao.NhanVien_Dao;
import dao.PhieuTiepNhanVaSuaChua_Dao;
import entity.CaLamViec;
import entity.ChiTietSuaChua_DichVu;
import entity.DichVu;
import entity.KhachHang;
import entity.KyNang;
import entity.MucUuTien;
import entity.NhanVien;
import entity.PhieuTiepNhanVaSuaChua;
import entity.TrangThaiPhieu;
import entity.VaiTro;
import entity.Xe;
import util.PhanCongTuDong;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kiểm thử tự động phân công kỹ thuật viên theo quy tắc:
 * 1. Có kỹ năng làm được dịch vụ.
 * 2. Ưu tiên KTV đang trong ca làm việc.
 * 3. Số lượng công việc chưa xong ít nhất.
 * 4. Hòa số việc thì mã nhân viên (maNV) nhỏ hơn.
 * Giờ dự kiến tính theo thời gian chuẩn của dịch vụ và khung giờ ca làm việc.
 */
public class TestPhanCong {
    private static final LocalTime S8 = LocalTime.of(8, 0);
    private static final LocalTime S13 = LocalTime.of(13, 0);
    private static final LocalTime S17 = LocalTime.of(17, 0);
    /** Một ngày thứ Hai trong quá khứ để phiếu tiếp nhận không bị coi là ở tương lai. */
    private static final LocalDateTime D9 = LocalDateTime.of(2025, 11, 3, 9, 0);
    private static final LocalDateTime D13 = LocalDateTime.of(2025, 11, 3, 13, 0);

    private static int soLoi;
    private static int stt;

    public static void main(String[] args) throws Exception {
        kiemTraCongPhut();
        kiemTraKhongCanCsdl();
        kiemTraKhoaThoHangMuc();
        kiemTraEntity();
        kiemTraDuLieuMau();
        kiemTraChonTheoKyNangVaCa();
        kiemTraHangDoi();
        kiemTraNhieuDichVu();
        kiemTraKhongAiLamDuoc();
        kiemTraHoaNhau();
        kiemTraTaiKhoanKhongLamViec();
        kiemTraTaoTiepNhan();
        kiemTraNhanVienDao();
        System.out.println(soLoi == 0 ? "TAT CA DAT" : "SO LOI: " + soLoi);
        if (soLoi > 0) {
            System.exit(1);
        }
    }

    // ---------- congPhut & dangTrongCa ----------

    private static void gio(String ten, LocalDateTime tu, int phut, LocalTime bd, LocalTime kt, LocalDateTime mong) {
        LocalDateTime thuc = PhanCongTuDong.congPhut(new CaLamViec("CAX", "Ca", bd, kt), tu, phut);
        dung(ten + " (được " + thuc + ")", mong.equals(thuc));
    }

    private static void kiemTraCongPhut() {
        gio("Trong ca", D9, 60, S8, S17, D9.withHour(10));
        gio("Qua giờ tan ca sang ngày sau", D9.withHour(16), 120, S8, S17, D9.plusDays(1).withHour(9));
        gio("Bắt đầu trước giờ vào ca", D9.withHour(6), 30, S8, S17, D9.withHour(8).withMinute(30));
        gio("Bắt đầu sau giờ tan ca", D9.withHour(18), 30, S8, S17, D9.plusDays(1).withHour(8).withMinute(30));
        gio("Bắt đầu đúng giờ tan ca", D9.withHour(17), 30, S8, S17, D9.plusDays(1).withHour(8).withMinute(30));
        gio("Kéo dài nhiều ngày", D9, 1200, S8, S17, D9.plusDays(2).withHour(11));
        gio("Xong đúng giờ tan ca", D9.withHour(15), 120, S8, S17, D9.withHour(17));
        gio("Ca chiều, bắt đầu giữa trưa", D9.withHour(12), 30, S13, S17, D9.withHour(13).withMinute(30));
        gio("Không có việc thì giữ nguyên giờ", D9.withHour(6), 0, S8, S17, D9.withHour(6));
        gio("Giữ giây lẻ", D9.withSecond(30), 60, S8, S17, D9.withHour(10).withSecond(30));
        dung("Chưa gán ca thì cộng thẳng phút", D9.plusMinutes(30).equals(PhanCongTuDong.congPhut(null, D9, 30)));
        CaLamViec ca = new CaLamViec("CAX", "Ca", S8, S17);
        dung("Trong ca tính cả giờ vào, không tính giờ tan",
                PhanCongTuDong.dangTrongCa(ca, S8) && !PhanCongTuDong.dangTrongCa(ca, S17));
        dung("Chưa gán ca không được coi là đang trong ca", !PhanCongTuDong.dangTrongCa(null, S8));
    }

    /** Quyết định chọn ai không cần CSDL: kỹ năng -> đang trong ca -> ít việc nhất -> mã NV nhỏ hơn. */
    private static void kiemTraKhongCanCsdl() {
        CaLamViec caSang = new CaLamViec("CA01", "Ca sáng", S8, LocalTime.of(12, 0));
        CaLamViec caChieu = new CaLamViec("CA02", "Ca chiều", S13, S17);

        NhanVien trongCaBan = new NhanVien("NV9002");
        trongCaBan.setHoTen("KTV Trong Ca");
        trongCaBan.setCaLamViec(caSang);

        NhanVien ngoaiCaRanh = new NhanVien("NV9001");
        ngoaiCaRanh.setHoTen("KTV Ngoài Ca");
        ngoaiCaRanh.setCaLamViec(caChieu);

        DichVu dv1 = new DichVu("DVP1");
        dv1.setThoiGianChuan(60);
        DichVu dv2 = new DichVu("DVP2");
        dv2.setThoiGianChuan(30);

        Map<String, List<PhanCongTuDong.UngVien>> ungVien = new HashMap<>();
        ungVien.put("DVP1", Arrays.asList(new PhanCongTuDong.UngVien(ngoaiCaRanh), new PhanCongTuDong.UngVien(trongCaBan)));
        Map<String, PhanCongTuDong.HangDoi> hangDoi = new HashMap<>();
        hangDoi.put("NV9002", new PhanCongTuDong.HangDoi(2));
        hangDoi.put("NV9001", new PhanCongTuDong.HangDoi(0));

        PhanCongTuDong.KetQua kq = new PhanCongTuDong(ungVien, hangDoi).chon(D9, Arrays.asList(dv1));
        dung("Người trong ca thắng người ngoài ca dù nhiều việc hơn",
                kq.getPhanCong().get(dv1) == trongCaBan && kq.getPhuTrach() == trongCaBan);
        dung("Dự kiến tính theo thời gian chuẩn dịch vụ trong ca", D9.withHour(10).equals(kq.getDuKien()));
        dung("Có người trong ca thì không ghi chú ngoài ca", kq.getGhiChu().isEmpty());

        // Cùng trong ca -> ít việc hơn thắng
        NhanVien trongCaItViec = new NhanVien("NV9003");
        trongCaItViec.setCaLamViec(caSang);
        ungVien.put("DVP1", Arrays.asList(new PhanCongTuDong.UngVien(trongCaBan), new PhanCongTuDong.UngVien(trongCaItViec)));
        hangDoi.put("NV9002", new PhanCongTuDong.HangDoi(2));
        hangDoi.put("NV9003", new PhanCongTuDong.HangDoi(1));
        kq = new PhanCongTuDong(ungVien, hangDoi).chon(D9, Arrays.asList(dv1));
        dung("Cùng trong ca thì ít việc hơn thắng", kq.getPhanCong().get(dv1) == trongCaItViec);

        // Hòa số việc -> mã NV nhỏ hơn thắng
        hangDoi.put("NV9003", new PhanCongTuDong.HangDoi(2));
        kq = new PhanCongTuDong(ungVien, hangDoi).chon(D9, Arrays.asList(dv1));
        dung("Cùng trong ca và hòa số việc thì mã NV nhỏ hơn thắng", kq.getPhanCong().get(dv1) == trongCaBan);

        // 1 KTV làm 2 việc cộng nối tiếp theo ca; 2 KTV làm song song lấy mốc muộn nhất
        ungVien.put("DVP1", Arrays.asList(new PhanCongTuDong.UngVien(trongCaBan)));
        ungVien.put("DVP2", Arrays.asList(new PhanCongTuDong.UngVien(trongCaBan)));
        kq = new PhanCongTuDong(ungVien, new HashMap<>()).chon(D9, Arrays.asList(dv1, dv2));
        dung("Một KTV làm nhiều dịch vụ cộng nối tiếp", D9.plusMinutes(90).equals(kq.getDuKien()));

        ungVien.put("DVP2", Arrays.asList(new PhanCongTuDong.UngVien(ngoaiCaRanh)));
        kq = new PhanCongTuDong(ungVien, new HashMap<>()).chon(D9, Arrays.asList(dv1, dv2));
        dung("Nhiều KTV làm song song lấy mốc xong muộn nhất", D13.plusMinutes(30).equals(kq.getDuKien()));

        // Không ai làm được
        dung("Không ai làm được thì để trống", new PhanCongTuDong(new HashMap<>(), new HashMap<>())
                .chon(D9, Arrays.asList(dv1)).getPhanCong().get(dv1) == null);
    }

    private static void kiemTraEntity() {
        CaLamViec ca = new CaLamViec("CAX", "Ca sáng", S8, LocalTime.of(12, 0));
        dung("CaLamViec hiển thị trong combo", "Ca sáng (08:00 - 12:00)".equals(ca.toString()));
        loi("Ca giờ bắt đầu bằng giờ kết thúc", () -> new CaLamViec("CAX", "A", S8, S8));
        loi("Ca bắt đầu sau kết thúc", () -> new CaLamViec("CAX", "A", S17, S8));

        NhanVien nv = new NhanVien("NV0005");
        DichVu dv = new DichVu("DV0001");
        dv.setThoiGianChuan(120);
        KyNang kn = new KyNang(nv, dv);
        dung("KyNang hợp lệ", kn.getNhanVien() == nv && kn.getDichVu() == dv);
        loi("KyNang thiếu nhân viên", () -> new KyNang(null, dv));
        loi("KyNang thiếu dịch vụ", () -> new KyNang(nv, null));
        loi("DichVu thời gian chuẩn 0", () -> dv.setThoiGianChuan(0));
        dung("DichVu mặc định 60 phút", new DichVu("DVX").getThoiGianChuan() == 60);
        dung("NhanVien mới chưa có ca, kỹ năng rỗng", nv.getCaLamViec() == null && nv.getDanhSachKyNang().isEmpty());
    }

    private static void kiemTraDuLieuMau() throws Exception {
        List<DichVu> ds = new DichVu_Dao().findAll();
        dung("DichVu_Dao nạp thời gian chuẩn", ds.size() == 7 && ds.get(0).getThoiGianChuan() == 30
                && ds.get(1).getThoiGianChuan() == 120 && ds.get(2).getThoiGianChuan() == 45);
        NhanVien nv6 = new NhanVien_Dao().findById("NV0006");
        dung("NV0006 làm ca chiều", nv6.getCaLamViec() != null && "CA02".equals(nv6.getCaLamViec().getMaCa()));
        dung("NV0005 làm ca hành chính", "CA03".equals(new NhanVien_Dao().findById("NV0005").getCaLamViec().getMaCa()));
        dung("Đọc nhân viên không nạp kỹ năng", nv6.getDanhSachKyNang().isEmpty());
        dung("NV0006 có 5 kỹ năng (gồm kiểm tra tổng quát)", new NhanVien_Dao().findKyNang("NV0006").size() == 5);
        dung("NV0005 có 5 kỹ năng (gồm kiểm tra tổng quát)", new NhanVien_Dao().findKyNang("NV0005").size() == 5);
    }

    // ---------- chọn kỹ thuật viên ----------

    private static PhanCongTuDong.KetQua chon(LocalDateTime gio, String... maDichVu) throws SQLException {
        List<DichVu> ds = new ArrayList<>();
        DichVu_Dao dvDao = new DichVu_Dao();
        for (String ma : maDichVu) {
            DichVu dv = dvDao.findById(ma);
            ds.add(dv != null ? dv : new DichVu(ma));
        }
        return controller.NghiepVuPhieu.chonKyThuatVien(gio, ds);
    }

    private static String tho(PhanCongTuDong.KetQua kq, String maDichVu) {
        for (Map.Entry<DichVu, NhanVien> entry : kq.getPhanCong().entrySet()) {
            if (entry.getKey().getMaDichVu().equals(maDichVu)) {
                return entry.getValue() == null ? null : entry.getValue().getMaNV();
            }
        }
        return null;
    }

    private static String phuTrach(PhanCongTuDong.KetQua kq) {
        return kq.getPhuTrach() == null ? null : kq.getPhuTrach().getMaNV();
    }

    private static void kiemTraChonTheoKyNangVaCa() throws Exception {
        dung("Chỉ người có kỹ năng: DV0002 là NV0005", "NV0005".equals(tho(chon(D9, "DV0002"), "DV0002")));
        dung("Chỉ người có kỹ năng: DV0003 là NV0006", "NV0006".equals(tho(chon(D9, "DV0003"), "DV0003")));
        dung("Chỉ người có kỹ năng: DV0004 là NV0005", "NV0005".equals(tho(chon(D9, "DV0004"), "DV0004")));
        dung("Chỉ người có kỹ năng: DV0006 là NV0006", "NV0006".equals(tho(chon(D9, "DV0006"), "DV0006")));

        // 09:00: NV0005 (CA03 08-17, 1 việc) trong ca thắng NV0006 (CA02 13-17, 0 việc) ngoài ca.
        PhanCongTuDong.KetQua kq = chon(D9, "DV0001");
        dung("09:00 người trong ca thắng người ngoài ca: NV0005", "NV0005".equals(tho(kq, "DV0001")));
        dung("09:00 dự kiến theo giờ chuẩn 120 phút trong ca (11:00)", D9.withHour(11).equals(kq.getDuKien()));
        dung("Trong ca thì không có ghi chú ngoài ca", kq.getGhiChu().isEmpty());

        // 09:00 DV0003 chỉ có NV0006 (ca chiều 13:00): vẫn giao nhưng có ghi chú ngoài ca, dự kiến 14:30.
        kq = chon(D9, "DV0003");
        dung("09:00 DV0003 ngoài ca vẫn giao NV0006 kèm ghi chú",
                "NV0006".equals(tho(kq, "DV0003")) && kq.getGhiChu().size() == 1 && D13.plusMinutes(90).equals(kq.getDuKien()));

        // 13:00 cả hai đều trong ca: NV0006 (0 việc) thắng NV0005 (1 việc), dự kiến 15:00.
        kq = chon(D13, "DV0001");
        dung("13:00 cùng trong ca thì ít việc hơn thắng: NV0006", "NV0006".equals(tho(kq, "DV0001")));
        dung("13:00 dự kiến 15:00 không ghi chú", D13.withHour(15).equals(kq.getDuKien()) && kq.getGhiChu().isEmpty());
    }

    private static void kiemTraHangDoi() throws Exception {
        xoaDuLieuThu();
        // Việc đã xong, phiếu đã hủy, phiếu hoàn thành hoặc phiếu chờ phụ tùng không tính vào tải hiện tại.
        taoPhieu("Chờ kiểm tra", "DV0001", "NV0006", "Hoàn thành");
        taoPhieu("Đã hủy", "DV0002", "NV0006", "Chờ sửa");
        taoPhieu("Hoàn thành", "DV0005", "NV0006", "Đang sửa");
        taoPhieu("Chờ phụ tùng", "DV0003", "NV0006", "Đang sửa");

        // Lúc 13:00, NV0006 vẫn 0 việc -> thắng NV0005 (1 việc trên PTNSC00002).
        PhanCongTuDong.KetQua kq = chon(D13, "DV0001");
        dung("Việc xong, phiếu hủy, hoàn thành, chờ phụ tùng không tính", "NV0006".equals(tho(kq, "DV0001")));

        // Khi giao thêm 1 việc đang sửa cho NV0006 -> cả hai đều có 1 việc -> hòa -> mã NV nhỏ hơn (NV0005) thắng.
        taoPhieu("Đang sửa", "DV0001", "NV0006", "Đang sửa");
        kq = chon(D13, "DV0001");
        dung("Hòa số việc thì mã NV nhỏ hơn thắng (NV0005)", "NV0005".equals(tho(kq, "DV0001")));

        xoaDuLieuThu();
    }

    private static void kiemTraNhieuDichVu() throws Exception {
        xoaDuLieuThu();
        // 13:00: NV0005 có 1 việc, NV0006 có 0 việc.
        // DV0001 -> NV0006 (tăng lên 1 việc); DV0005 -> hòa 1 việc -> NV0005.
        // Hai KTV làm song song từ 13:00, mỗi dịch vụ chuẩn 120 phút -> dự kiến 15:00; hòa việc/giờ -> NV0005 phụ trách.
        PhanCongTuDong.KetQua kq = chon(D13, "DV0001", "DV0005");
        dung("Việc trong cùng phiếu chia đều: DV0001 -> NV0006", "NV0006".equals(tho(kq, "DV0001")));
        dung("Việc trong cùng phiếu chia đều: DV0005 -> NV0005", "NV0005".equals(tho(kq, "DV0005")));
        dung("Bằng số việc và giờ xong thì mã NV nhỏ hơn phụ trách", "NV0005".equals(phuTrach(kq)));
        dung("Hai KTV song song nên dự kiến xong lúc 15:00", D13.withHour(15).equals(kq.getDuKien()));

        // 09:00: DV0002 (45p, NV0005) + DV0004 (60p, NV0005) + DV0003 (90p, NV0006 ca chiều 13:00 -> 14:30)
        kq = chon(D9, "DV0002", "DV0004", "DV0003");
        dung("Phụ trách là người nhận nhiều việc nhất trên phiếu (NV0005)",
                "NV0005".equals(phuTrach(kq)) && "NV0006".equals(tho(kq, "DV0003")));
        dung("Dự kiến lấy mốc xong muộn nhất (NV0006 ca chiều 14:30)", D13.plusMinutes(90).equals(kq.getDuKien()));
        dung("Danh sách giữ đủ từng dịch vụ", kq.getPhanCong().size() == 3);
    }

    private static void kiemTraKhongAiLamDuoc() throws Exception {
        xoaDuLieuThu();
        thucThi("INSERT INTO DichVu (maDichVu, tenDichVu, tienCong, thoiGianChuan) VALUES ('DVT01', N'Dịch vụ thử', 0, 30)");
        PhanCongTuDong.KetQua kq = chon(D9, "DVT01");
        dung("Không ai làm được: null kèm ghi chú", kq.getPhanCong().containsKey(new DichVu("DVT01"))
                && tho(kq, "DVT01") == null && kq.getGhiChu().size() == 1);
        dung("Không giao được gì thì không có phụ trách và dự kiến", kq.getPhuTrach() == null && kq.getDuKien() == null);

        kq = chon(D9, "DVT01", "DV0002");
        dung("Dịch vụ còn lại vẫn được giao", "NV0005".equals(tho(kq, "DV0002")) && "NV0005".equals(phuTrach(kq))
                && D9.plusMinutes(45).equals(kq.getDuKien()));
        thucThi("DELETE FROM DichVu WHERE maDichVu = 'DVT01'");
    }

    private static void kiemTraTaiKhoanKhongLamViec() throws Exception {
        xoaDuLieuThu();
        try {
            thucThi("UPDATE TaiKhoan SET trangThai = 0 WHERE maNV = 'NV0006'");
            dung("Tài khoản bị khóa không được giao việc", tho(chon(D13, "DV0003"), "DV0003") == null);
            dung("Tài khoản bị khóa không nhận DV0001", "NV0005".equals(tho(chon(D13, "DV0001"), "DV0001")));
            dung("Danh sách chọn thợ không có tài khoản bị khóa", !coTrongDanhSachTho("NV0006") && coTrongDanhSachTho("NV0005"));
            dung("Không lưu được thợ bị khóa trên dòng dịch vụ", !luuThoChoPhieuMau("NV0006", null));
            dung("Không lưu được KTV phụ trách bị khóa", !luuThoChoPhieuMau("NV0005", "NV0006"));
            dung("Lưu bị chặn thì dòng dịch vụ giữ thợ cũ",
                    dem("SELECT COUNT(*) FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = 'PTNSC00002' AND maNV_KyThuat = 'NV0005'") == 1);
            thucThi("UPDATE TaiKhoan SET trangThai = 1, vaiTro = N'Thủ kho' WHERE maNV = 'NV0006'");
            dung("Danh sách chọn thợ không có người đã đổi sang vai trò khác", !coTrongDanhSachTho("NV0006"));
            dung("Không lưu được người không còn là kỹ thuật viên", !luuThoChoPhieuMau("NV0006", null));
            dung("Tài khoản không còn là kỹ thuật viên không được giao việc", tho(chon(D13, "DV0003"), "DV0003") == null);
        } finally {
            thucThi("UPDATE TaiKhoan SET trangThai = 1, vaiTro = N'Kỹ thuật viên' WHERE maNV = 'NV0006'");
        }
        dung("Mở lại tài khoản thì được giao lại", "NV0006".equals(tho(chon(D13, "DV0003"), "DV0003")));
        dung("Mở lại tài khoản thì lại có trong danh sách chọn thợ", coTrongDanhSachTho("NV0006"));
        kiemTraGiuThoCuKhiLuuGhiChu();
    }

    private static void kiemTraGiuThoCuKhiLuuGhiChu() throws Exception {
        String ma = "PTNSC00002";
        PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
        PhieuTiepNhanVaSuaChua cu = dao.findById(ma);
        dao.capNhatPhanCong(ma, "NV0005", cu.getGhiChuKyThuat());
        thucThi("UPDATE TaiKhoan SET trangThai = 0 WHERE maNV = 'NV0005'");
        // Lễ tân chỉ mở được ô thợ của hạng mục chưa bắt đầu.
        ChiTietSuaChua_DichVu dong0 = new ChiTietSuaChua_DichVu_Dao().findByPhieu(ma).get(0);
        String tienDoCu = dong0.getTrangThaiTienDo().getText();
        String dieuKien = " WHERE maPhieuTNSC = '" + ma + "' AND maDichVu = '" + dong0.getDichVu().getMaDichVu() + "'";
        thucThi("UPDATE ChiTietSuaChua_DichVu SET trangThaiTienDo = N'Chờ sửa'" + dieuKien);
        util.PhienDangNhap.batDau(new util.PhienDangNhap("NV0003", "NV0003", "Lễ tân", VaiTro.LE_TAN));
        try {
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                gui.ChiTietPhieuSuaChua view = (gui.ChiTietPhieuSuaChua) gui.ChiTietPhieuSuaChua.createPanel(ma, null);
                dung("Thợ cũ còn hiển thị khi tài khoản bị khóa",
                        new NhanVien("NV0005").equals(view.getCboKtvPhuTrach().getSelectedItem()));
                view.getTblChiTiet().editCellAt(0, gui.ChiTietPhieuSuaChua.COT_THO);
                view.getTblChiTiet().getCellEditor().stopCellEditing();
                view.getTxtGhiChuKyThuat().setText("Giữ phân công cũ");
                view.getBtnLuuPhanCong().doClick();
            });
            PhieuTiepNhanVaSuaChua moi = dao.findById(ma);
            dung("Lưu ghi chú giữ cả thợ phụ trách và thợ trên dòng",
                    "Giữ phân công cũ".equals(moi.getGhiChuKyThuat())
                    && new NhanVien("NV0005").equals(moi.getNhanVienPhuTrach())
                    && new NhanVien("NV0005").equals(new ChiTietSuaChua_DichVu_Dao().findByPhieu(ma).get(0).getKyThuatVien()));
        } finally {
            util.PhienDangNhap.ketThuc();
            thucThi("UPDATE TaiKhoan SET trangThai = 1 WHERE maNV = 'NV0005'");
            thucThi("UPDATE ChiTietSuaChua_DichVu SET trangThaiTienDo = N'" + tienDoCu + "'" + dieuKien);
            dao.capNhatPhanCong(ma, cu.getNhanVienPhuTrach() == null ? null : cu.getNhanVienPhuTrach().getMaNV(),
                    cu.getGhiChuKyThuat());
        }
    }

    private static boolean coTrongDanhSachTho(String maNV) throws SQLException {
        for (NhanVien nv : new NhanVien_Dao().findDangHoatDong(VaiTro.KY_THUAT_VIEN)) {
            if (maNV.equals(nv.getMaNV())) {
                return true;
            }
        }
        return false;
    }

    /** Lưu phân công phiếu mẫu PTNSC00002 (một dòng DV0004) với thợ và KTV phụ trách cho trước. */
    private static boolean luuThoChoPhieuMau(String maTho, String maPhuTrach) throws SQLException {
        ChiTietSuaChua_DichVu_Dao dao = new ChiTietSuaChua_DichVu_Dao();
        List<ChiTietSuaChua_DichVu> dong = dao.findByPhieu("PTNSC00002");
        dong.get(0).setKyThuatVien(new NhanVien(maTho));
        return dao.luuPhanCong("PTNSC00002", dong, maPhuTrach, "", "NV0001");
    }

    private static void kiemTraHoaNhau() throws Exception {
        xoaDuLieuThu();
        thucThi("UPDATE ChiTietSuaChua_DichVu SET trangThaiTienDo = N'Hoàn thành' WHERE maPhieuTNSC = 'PTNSC00002'");
        try {
            // 13:00 cả hai trong ca và đều 0 việc -> mã nhỏ hơn (NV0005) thắng.
            PhanCongTuDong.KetQua kq = chon(D13, "DV0001");
            dung("Hòa số việc trong ca thì mã nhỏ nhất thắng (NV0005)", "NV0005".equals(tho(kq, "DV0001")));
        } finally {
            thucThi("UPDATE ChiTietSuaChua_DichVu SET trangThaiTienDo = N'Đang sửa' WHERE maPhieuTNSC = 'PTNSC00002'");
        }
    }

    // ---------- taoTiepNhan ----------

    private static void xoaTiepNhanThu() {
        try {
            thucThi("SET QUOTED_IDENTIFIER ON; "
                    + "DELETE FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC IN (SELECT maPhieuTNSC FROM PhieuTiepNhanVaSuaChua WHERE bienSo LIKE '59A-901%'); "
                    + "DELETE FROM PhieuTiepNhanVaSuaChua WHERE bienSo LIKE '59A-901%'; "
                    + "DELETE FROM Xe WHERE bienSo LIKE '59A-901%'; "
                    + "DELETE FROM KhachHang WHERE soDienThoai LIKE '091100010%';");
        } catch (Exception ignored) {
        }
    }

    private static void kiemTraTaoTiepNhan() throws Exception {
        xoaTiepNhanThu();
        try {
            PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
            ChiTietSuaChua_DichVu_Dao chiTiet = new ChiTietSuaChua_DichVu_Dao();
            DichVu dv1 = new DichVu_Dao().findById("DV0001");
            DichVu dv5 = new DichVu_Dao().findById("DV0005");
            List<DichVu> dv = Arrays.asList(dv1, dv5);

            PhieuTiepNhanVaSuaChua p = phieuMau("59A-901.01", D13);
            PhanCongTuDong.KetQua kq = controller.NghiepVuPhieu.tiepNhan(khachMau("0911000101"), xeMau("59A-901.01"), p, dv);
            PhieuTiepNhanVaSuaChua luu = dao.findById(p.getMaPhieuTNSC());
            dung("taoTiepNhan lưu người phụ trách", luu.getNhanVienPhuTrach() != null
                    && "NV0005".equals(luu.getNhanVienPhuTrach().getMaNV()));
            dung("taoTiepNhan lưu giờ dự kiến tự tính (15:00)", D13.withHour(15).equals(luu.getThoiGianDuKien()));
            dung("taoTiepNhan trả kết quả cho giao diện", kq.getPhanCong().size() == 2 && "NV0005".equals(phuTrach(kq)));
            dung("taoTiepNhan lưu thợ từng dòng", thoCuaDong(chiTiet, p, "DV0001").equals("NV0006")
                    && thoCuaDong(chiTiet, p, "DV0005").equals("NV0005"));

            // Ngày do lễ tân tự chọn thì giữ nguyên.
            LocalDateTime tayChon = D13.plusDays(5).withHour(10);
            PhieuTiepNhanVaSuaChua p2 = phieuMau("59A-901.02", D13);
            p2.setThoiGianDuKien(tayChon);
            controller.NghiepVuPhieu.tiepNhan(khachMau("0911000102"), xeMau("59A-901.02"), p2, dv);
            PhieuTiepNhanVaSuaChua luu2 = dao.findById(p2.getMaPhieuTNSC());
            dung("Ngày tự chọn được giữ", tayChon.equals(luu2.getThoiGianDuKien()));
            dung("Ngày tự chọn vẫn có người phụ trách và thợ", luu2.getNhanVienPhuTrach() != null
                    && !thoCuaDong(chiTiet, p2, "DV0001").isEmpty());

            // Dịch vụ không tồn tại làm hỏng bước ghi dòng: toàn bộ kể cả phân công phải hoàn tác.
            int phieuTruoc = dem("SELECT COUNT(*) FROM PhieuTiepNhanVaSuaChua");
            int dongTruoc = dem("SELECT COUNT(*) FROM ChiTietSuaChua_DichVu");
            PhieuTiepNhanVaSuaChua p3 = phieuMau("59A-901.03", D13);
            boolean baoLoi = false;
            try {
                controller.NghiepVuPhieu.tiepNhan(khachMau("0911000103"), xeMau("59A-901.03"), p3,
                        Arrays.asList(dichVu("DV0001", 250000), dichVu("KHONGCO", 1)));
            } catch (SQLException ex) {
                baoLoi = true;
            }
            dung("Lỗi giữa chừng vẫn báo lỗi", baoLoi);
            dung("Lỗi giữa chừng hoàn tác phiếu, dòng, khách, xe", dem("SELECT COUNT(*) FROM PhieuTiepNhanVaSuaChua") == phieuTruoc
                    && dem("SELECT COUNT(*) FROM ChiTietSuaChua_DichVu") == dongTruoc
                    && dao.findKhachTheoSdt("0911000103") == null && dao.findXeDayDu("59A-901.03") == null);
            dung("Lỗi giữa chừng không làm đổi ngày dự kiến của phiếu truyền vào", p3.getThoiGianDuKien() == null
                    && p3.getNhanVienPhuTrach() == null);
        } finally {
            xoaTiepNhanThu();
        }
    }

    private static String thoCuaDong(ChiTietSuaChua_DichVu_Dao dao, PhieuTiepNhanVaSuaChua p, String maDichVu) throws SQLException {
        for (ChiTietSuaChua_DichVu d : dao.findByPhieu(p.getMaPhieuTNSC())) {
            if (d.getDichVu().getMaDichVu().equals(maDichVu)) {
                return d.getKyThuatVien() == null ? "" : d.getKyThuatVien().getMaNV();
            }
        }
        return "";
    }

    // ---------- NhanVien_Dao: ca và kỹ năng ----------

    private static void kiemTraNhanVienDao() throws Exception {
        dung("Bảng NhanVien_DichVu không còn cột thoiGianPhut",
                dem("SELECT CASE WHEN COL_LENGTH('NhanVien_DichVu', 'thoiGianPhut') IS NULL THEN 1 ELSE 0 END") == 1);

        NhanVien_Dao dao = new NhanVien_Dao();
        dung("Có 3 ca mẫu", dao.findAllCa().size() == 3);
        CaLamViec sang = ca(dao, "CA01");
        CaLamViec chieu = ca(dao, "CA02");

        String ma = dao.nextId();
        NhanVien nv = new NhanVien(ma, "Kỹ thuật viên thử", "0987000001", "Quận 1", VaiTro.KY_THUAT_VIEN);
        nv.setCaLamViec(sang);
        nv.setDanhSachKyNang(Arrays.asList(new KyNang(nv, new DichVu("DV0001")), new KyNang(nv, new DichVu("DV0002"))));
        dung("Thêm nhân viên kèm ca và kỹ năng", dao.insert(nv, "NV0001"));
        NhanVien doc = dao.findById(ma);
        dung("Đọc lại ca làm việc", doc.getCaLamViec() != null && "CA01".equals(doc.getCaLamViec().getMaCa())
                && "Ca sáng (08:00 - 12:00)".equals(doc.getCaLamViec().toString()));
        List<KyNang> kn = dao.findKyNang(ma);
        dung("Đọc lại kỹ năng", kn.size() == 2);

        nv.setCaLamViec(chieu);
        nv.setDanhSachKyNang(Arrays.asList(new KyNang(nv, new DichVu("DV0003"))));
        dung("Sửa nhân viên thay kỹ năng", dao.update(nv, "NV0001"));
        kn = dao.findKyNang(ma);
        dung("Kỹ năng cũ bị thay hoàn toàn", kn.size() == 1 && "DV0003".equals(kn.get(0).getDichVu().getMaDichVu())
                && "CA02".equals(dao.findById(ma).getCaLamViec().getMaCa()));

        nv.setCaLamViec(null);
        nv.setDanhSachKyNang(new ArrayList<>());
        dung("Bỏ ca và xóa hết kỹ năng", dao.update(nv, "NV0001") && dao.findKyNang(ma).isEmpty()
                && dao.findById(ma).getCaLamViec() == null);

        nv.setCaLamViec(sang);
        nv.setDanhSachKyNang(Arrays.asList(new KyNang(nv, new DichVu("DV0006"))));
        dao.update(nv, "NV0001");
        // Chưa có tài khoản thì không đăng nhập được nên chưa được giao việc.
        dung("KTV mới chưa có tài khoản không được giao", "NV0006".equals(tho(chon(D9, "DV0006"), "DV0006")));
        new dao.TaiKhoan_Dao().insert(new entity.TaiKhoan(ma, VaiTro.KY_THUAT_VIEN, true, nv), "123456", "NV0001");
        // Lúc 09:00, KTV mới trong ca sáng thắng NV0006 (ca chiều 13:00) dù cùng 0 việc.
        dung("KTV mới trong ca thắng KTV ngoài ca", ma.equals(tho(chon(D9, "DV0006"), "DV0006")));
        dung("Trước khi xóa có dòng kỹ năng", dem("SELECT COUNT(*) FROM NhanVien_DichVu WHERE maNV = '" + ma + "'") == 1);
        dung("Xóa nhân viên", dao.delete(ma, "NV0001"));
        dung("Xóa nhân viên xóa luôn dòng kỹ năng", dem("SELECT COUNT(*) FROM NhanVien_DichVu WHERE maNV = '" + ma + "'") == 0);
    }

    private static CaLamViec ca(NhanVien_Dao dao, String ma) throws SQLException {
        for (CaLamViec c : dao.findAllCa()) {
            if (c.getMaCa().equals(ma)) {
                return c;
            }
        }
        throw new IllegalStateException("Thiếu ca " + ma);
    }

    // ---------- tiện ích ----------

    private static DichVu dichVu(String ma, double tienCong) {
        DichVu dv = new DichVu(ma);
        dv.setTienCong(tienCong);
        return dv;
    }

    /** Phiếu thử có mã PCT..., một dòng dịch vụ đã giao thợ; xóa bằng xoaDuLieuThu. */
    private static void taoPhieu(String trangThaiPhieu, String maDichVu, String maNV, String trangThaiTienDo) throws SQLException {
        String ma = "PCT" + (++stt);
        thucThi("INSERT INTO PhieuTiepNhanVaSuaChua (maPhieuTNSC, bienSo, maKH, maNV_LapPhieu, trangThai) "
                + "VALUES ('" + ma + "', '51H-123.45', 'KH0001', 'NV0002', N'" + trangThaiPhieu + "')");
        thucThi("INSERT INTO ChiTietSuaChua_DichVu (maPhieuTNSC, maDichVu, maNV_KyThuat, trangThaiTienDo) "
                + "VALUES ('" + ma + "', '" + maDichVu + "', '" + maNV + "', N'" + trangThaiTienDo + "')");
    }

    private static void xoaDuLieuThu() throws SQLException {
        thucThi("DELETE FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC LIKE 'PCT%'");
    }

    private static KhachHang khachMau(String sdt) {
        KhachHang kh = new KhachHang();
        kh.setHoTen("Nguyễn Văn Thử");
        kh.setSoDienThoai(sdt);
        kh.setDiaChi("Quận 1");
        kh.setEmail("thu@example.com");
        return kh;
    }

    private static Xe xeMau(String bienSo) {
        Xe xe = new Xe();
        xe.setBienSo(bienSo);
        xe.setSoVIN("VIN" + bienSo);
        xe.setHangXe("Toyota");
        xe.setDongXe("Vios");
        xe.setDoiXe(2021);
        xe.setMauSon("Bạc");
        xe.setKhachHang(new KhachHang("MOI"));
        return xe;
    }

    private static PhieuTiepNhanVaSuaChua phieuMau(String bienSo, LocalDateTime tiepNhan) {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setXe(new Xe(bienSo));
        p.setNhanVienLap(new NhanVien("NV0003"));
        p.setYeuCauBanDau("Kiểm tra");
        p.setSoKm(100);
        p.setMucNhienLieu(50);
        p.setThoiGianTiepNhan(tiepNhan);
        p.setTrangThai(TrangThaiPhieu.CHO_KIEM_TRA);
        p.setUuTien(MucUuTien.THUONG);
        p.setDanhGiaNoiThat("Ghế sạch");
        return p;
    }

    private static int dem(String sql) throws SQLException {
        try (Connection c = ConnectDB.getConnection(); PreparedStatement s = c.prepareStatement(sql);
                ResultSet rs = s.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void thucThi(String sql) throws SQLException {
        try (Connection c = ConnectDB.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.executeUpdate();
        }
    }

    private interface ThaoTac {
        void chay() throws Exception;
    }

    private static void loi(String ten, ThaoTac t) {
        try {
            t.chay();
            dung(ten + " - phải báo lỗi", false);
        } catch (IllegalArgumentException ex) {
            // Đúng kỳ vọng.
        } catch (Exception ex) {
            dung(ten + " - sai loại lỗi " + ex, false);
        }
    }

    private static void kiemTraKhoaThoHangMuc() {
        ChiTietSuaChua_DichVu ct = new ChiTietSuaChua_DichVu();
        ct.setTrangThaiTienDo(entity.TrangThaiTienDo.CHO_SUA);
        dung("Lễ tân đổi được thợ của hạng mục chờ sửa", controller.NghiepVuPhieu.duocDoiThoHangMuc(ct, VaiTro.LE_TAN));
        ct.setTrangThaiTienDo(entity.TrangThaiTienDo.DANG_SUA);
        dung("Lễ tân không đổi được thợ của hạng mục đang sửa", !controller.NghiepVuPhieu.duocDoiThoHangMuc(ct, VaiTro.LE_TAN));
        dung("Chủ cửa hàng đổi được thợ của hạng mục đang sửa", controller.NghiepVuPhieu.duocDoiThoHangMuc(ct, VaiTro.CHU_CUA_HANG));
        ct.setTrangThaiTienDo(entity.TrangThaiTienDo.HOAN_THANH);
        dung("Lễ tân không đổi được thợ của hạng mục đã xong", !controller.NghiepVuPhieu.duocDoiThoHangMuc(ct, VaiTro.LE_TAN));
        dung("Chủ cửa hàng đổi được thợ của hạng mục đã xong", controller.NghiepVuPhieu.duocDoiThoHangMuc(ct, VaiTro.CHU_CUA_HANG));
    }

    private static void dung(String ten, boolean ketQua) {
        if (!ketQua) {
            soLoi++;
            System.out.println("LOI: " + ten);
        }
    }
}
