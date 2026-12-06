package test;

import controller.NghiepVuKho;

import connection.ConnectDB;
import dao.ChiTietSuaChua_DichVu_Dao;
import dao.DangNhap_Dao;
import dao.HoaDon_Dao;
import dao.KhachHang_Dao;
import dao.NhanVien_Dao;
import dao.PhieuBanGiao_Dao;
import dao.PhieuNhapKho_Dao;
import dao.PhieuTiepNhanVaSuaChua_Dao;
import dao.PhieuYeuCauXuatKho_Dao;
import dao.PhuTung_Dao;
import dao.TienDoSuaChua_Dao;
import dao.TrangChuQuanLy_Dao;
import dao.Xe_Dao;
import entity.ChiTietNhapKho;
import entity.ChiTietSuaChua_DichVu;
import entity.ChiTietYeuCauXuatKho;
import entity.DichVu;
import entity.HinhThucThanhToan;
import entity.HoaDon;
import entity.KhachHang;
import entity.MucUuTien;
import entity.NhaCungCap;
import entity.NhanVien;
import entity.PhieuNhapKho;
import entity.PhieuTiepNhanVaSuaChua;
import entity.PhieuYeuCauXuatKho;
import entity.PhuTung;
import entity.TrangThaiHoaDon;
import entity.TrangThaiPhieu;
import entity.TrangThaiTienDo;
import entity.TrangThaiYeuCauXuat;
import entity.Xe;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Chạy trên CSDL mẫu mới tạo: duyệt và từ chối xuất kho, nhật ký, hóa đơn còn phụ tùng chờ, khóa tiến độ, xóa nhân viên. */
public class TestKho {
    private static final String NGUOI = "kiem.tra";
    private static final PhieuYeuCauXuatKho_Dao yc = new PhieuYeuCauXuatKho_Dao();
    private static final TienDoSuaChua_Dao tienDo = new TienDoSuaChua_Dao();
    private static final PhieuTiepNhanVaSuaChua_Dao phieuDao = new PhieuTiepNhanVaSuaChua_Dao();
    private static final HoaDon_Dao hoaDon = new HoaDon_Dao();
    private static int soLoi;
    private static int stt;

    public static void main(String[] args) throws Exception {
        kiemTraThongKeKtvTheoKy();
        kiemTraThongKeDoanhThu();
        kiemTraThongKeTuTinh();
        kiemTraDanhMuc();
        kiemTraSaoLuu();
        kiemTraDuyetMotLan();
        kiemTraTuChoi();
        kiemTraNhatKy();
        kiemTraHoaDonConPhuTungCho();
        kiemTraKhoaTienDo();
        kiemTraDemHomNay();
        kiemTraXoaNhanVien();
        kiemTraCauHinh();
        kiemTraBanGiao();
        kiemTraThemDichVuPhieuXong();
        kiemTraSuaPhuTung();
        kiemTraDinhDangSKU();
        kiemTraYeuCauPhieuDaKhoa();
        kiemTraThuCongNo();
        kiemTraDoiChuXe();
        kiemTraDoiTon();
        kiemTraDieuKienBanGiao();
        kiemTraGiaNhapVuotGiaBan();
        kiemTraTienDoNhieuPhieu();
        System.out.println(soLoi == 0 ? "TAT CA DAT" : "SO LOI: " + soLoi);
        if (soLoi > 0) {
            System.exit(1);
        }
    }

    private static PhieuNhapKho phieuNhap(String ma, double gia) {
        return new PhieuNhapKho(ma, LocalDateTime.now(), gia, new NhaCungCap("NCC0001"), new NhanVien("NV0004"));
    }

    private static void kiemTraGiaNhapVuotGiaBan() throws Exception {
        PhuTung_Dao dao = new PhuTung_Dao();
        PhieuNhapKho_Dao nhapKho = new PhieuNhapKho_Dao();
        String sku = "SKU_SPK01";
        PhuTung goc = dao.findById(sku);
        int tonGoc = ton(sku);

        PhieuNhapKho cao = phieuNhap("PNG0001", goc.getGiaBanLe() + 1000);
        try {
            nhapKho.insertWithDetails(cao, Arrays.asList(new ChiTietNhapKho(cao, new PhuTung(sku), 1, goc.getGiaBanLe() + 1000)));
            kiem("Nhập kho giá vượt giá bán phải bị từ chối", false);
        } catch (SQLException ex) {
            kiem("Lý do từ chối nói về giá bán lẻ: " + ex.getMessage(), ex.getMessage().contains("giá bán lẻ"));
        }
        kiem("Bị từ chối thì tồn giữ nguyên", ton(sku) == tonGoc);
        kiem("Bị từ chối thì giá nhập giữ nguyên", dao.findById(sku).getGiaNhap() == goc.getGiaNhap());
        kiem("Bị từ chối thì không có phiếu nhập", so("SELECT COUNT(*) FROM PhieuNhapKho WHERE maPhieuNhap = 'PNG0001'") == 0);

        PhieuNhapKho bangGia = phieuNhap("PNG0002", goc.getGiaBanLe());
        nhapKho.insertWithDetails(bangGia, Arrays.asList(new ChiTietNhapKho(bangGia, new PhuTung(sku), 1, goc.getGiaBanLe())));
        kiem("Giá nhập bằng giá bán vẫn nhập được", ton(sku) == tonGoc + 1);

        // Dữ liệu đã lỡ lưu trước khi có quy tắc này.
        thucThi("UPDATE PhuTung SET giaNhap = giaBanLe + 1000, soLuongTon = 1 WHERE maSKU = '" + sku + "'");
        kiem("Giá cũ vượt giá bán: vẫn đọc được một phụ tùng", dao.findById(sku).getGiaNhap() == goc.getGiaBanLe() + 1000);
        kiem("Giá cũ vượt giá bán: danh sách vẫn đọc được", dao.findAll().contains(dao.findById(sku)));
        kiem("Giá cũ vượt giá bán: cảnh báo tồn vẫn đọc được", dao.findDuoiNguongCanhBao("").contains(dao.findById(sku)));
        String p = taoPhieu("Đang sửa");
        String m = taoYeuCau(p, sku, 1);
        NghiepVuKho.duyetXuatKho(m, p, "NV0004", dong(m, sku, 1), NGUOI);
        kiem("Giá cũ vượt giá bán: vẫn duyệt xuất được", ton(sku) == 0);
        PhuTung sua = dao.findById(sku);
        sua.setGiaBanLe(sua.getGiaNhap() + 5000);
        kiem("Tăng giá bán để sửa dữ liệu", dao.update(sua, NGUOI));
        PhieuNhapKho sauSua = phieuNhap("PNG0003", sua.getGiaNhap());
        nhapKho.insertWithDetails(sauSua, Arrays.asList(new ChiTietNhapKho(sauSua, new PhuTung(sku), 1, sua.getGiaNhap())));
        kiem("Sửa xong thì nhập kho lại được", ton(sku) == 1);
        try {
            new PhuTung(sku, "A", "", "", 2000, 1000, 1, 1);
            kiem("Tạo phụ tùng giá bán thấp hơn giá nhập phải bị từ chối", false);
        } catch (IllegalArgumentException ex) {
            kiem("Tạo phụ tùng vẫn kiểm tra giá bán", true);
        }
        thucThi("UPDATE PhuTung SET giaNhap = " + goc.getGiaNhap() + ", giaBanLe = " + goc.getGiaBanLe()
                + ", soLuongTon = " + tonGoc + " WHERE maSKU = '" + sku + "'");
    }

    private static PhieuTiepNhanVaSuaChua phieuBanGiao(int tong, int xong, TrangThaiHoaDon hoaDon, boolean duocGhiNo) {
        KhachHang khach = new KhachHang();
        khach.setDuocGhiNo(duocGhiNo);
        Xe xe = new Xe();
        xe.setKhachHang(khach);
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setXe(xe);
        p.setTongSoHangMuc(tong);
        p.setSoHangMucHoanThanh(xong);
        if (hoaDon != null) {
            p.setHoaDon(new HoaDon(hoaDon, 0));
        }
        return p;
    }

    private static void kiemTraDieuKienBanGiao() {
        kiem("Xong hết và đã trả thì được bàn giao", controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.DA_THANH_TOAN, false)));
        kiem("Khách được nợ thì được bàn giao", controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.CONG_NO, true)));
        kiem("Khách không được nợ thì không bàn giao", !controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.CONG_NO, false)));
        kiem("Chưa có hóa đơn thì không bàn giao", !controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(2, 2, null, true)));
        kiem("Còn hạng mục thì không bàn giao", !controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(3, 2, TrangThaiHoaDon.DA_THANH_TOAN, true)));
        kiem("Không có hạng mục thì không bàn giao", !controller.NghiepVuPhieu.duDieuKienBanGiao(phieuBanGiao(0, 0, TrangThaiHoaDon.DA_THANH_TOAN, true)));
        kiem("Tiến độ làm tròn xuống", controller.NghiepVuPhieu.phanTramHoanTat(phieuBanGiao(3, 2, null, true)) == 66);
        kiem("Nhãn công nợ hợp lệ", "Công nợ hợp lệ".equals(controller.NghiepVuPhieu.nhanHoaDonBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.CONG_NO, true))));
        kiem("Nhãn công nợ không hợp lệ", "Công nợ".equals(controller.NghiepVuPhieu.nhanHoaDonBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.CONG_NO, false))));
        kiem("Nhãn chưa có hóa đơn", "Chưa lập hóa đơn".equals(controller.NghiepVuPhieu.nhanHoaDonBanGiao(phieuBanGiao(2, 2, null, true))));
        kiem("Lý do còn hạng mục", controller.NghiepVuPhieu.lyDoChuaDuDieuKienBanGiao(phieuBanGiao(4, 3, null, true)).startsWith("Còn 25%"));
        kiem("Lý do chưa có hạng mục xong", controller.NghiepVuPhieu.lyDoChuaDuDieuKienBanGiao(phieuBanGiao(4, 0, null, true)).startsWith("Chưa có hạng mục"));
        kiem("Lý do chưa có hóa đơn", controller.NghiepVuPhieu.lyDoChuaDuDieuKienBanGiao(phieuBanGiao(2, 2, null, true)).startsWith("Phiếu chưa có"));
        kiem("Lý do không được nợ", controller.NghiepVuPhieu.lyDoChuaDuDieuKienBanGiao(phieuBanGiao(2, 2, TrangThaiHoaDon.CONG_NO, false)).startsWith("Khách hàng không"));
    }

    private static void kiemTraDoiTon() {
        String sku = "SKU_FLT01";
        PhuTung pt = new PhuTung(sku);
        pt.setSoLuongTon(2);
        pt.setGiaBanLe(9000);
        kiem("Đủ tồn", controller.NghiepVuKho.duTon(pt, 2) && !controller.NghiepVuKho.duTon(pt, 3));
        kiem("Giá nhập không vượt giá bán", controller.NghiepVuKho.giaNhapHopLe(pt, 9000) && !controller.NghiepVuKho.giaNhapHopLe(pt, 9001));
    }

    private static void kiemTraDuyetMotLan() throws Exception {
        String p = taoPhieu("Đang sửa");
        String m = taoYeuCau(p, "SKU_FLT02", 2);
        int ton = ton("SKU_FLT02");
        kiem("Duyệt lần đầu", NghiepVuKho.duyetXuatKho(m, p, "NV0004", dong(m, "SKU_FLT02", 2), NGUOI));
        kiem("Duyệt lần đầu trừ kho", ton("SKU_FLT02") == ton - 2);
        kiem("Duyệt xong phiếu về Đang sửa", "Đang sửa".equals(trangThaiPhieu(p)));
        boolean biChan = false;
        try {
            NghiepVuKho.duyetXuatKho(m, p, "NV0001", dong(m, "SKU_FLT02", 2), NGUOI);
        } catch (SQLException ex) {
            biChan = ex.getMessage().contains("không còn chờ xuất");
        }
        kiem("Duyệt lần hai bị chặn", biChan);
        kiem("Duyệt lần hai không trừ thêm kho", ton("SKU_FLT02") == ton - 2);
        kiem("Duyệt lần hai không tính thêm tiền", 2 == so("SELECT soLuongSuDung FROM ChiTietSuaChua_PhuTung WHERE maPhieuTNSC='" + p + "'"));
        kiem("Duyệt lần hai giữ thủ kho đầu", "NV0004".equals(q("SELECT maNV_ThuKho FROM PhieuYeuCauXuatKho WHERE maPhieuYC='" + m + "'")));
        kiem("Không từ chối yêu cầu đã xuất", !NghiepVuKho.tuChoiYeuCau(m, "NV0004", NGUOI));
        kiem("Yêu cầu đã xuất giữ nguyên", "Đã xuất".equals(trangThaiYeuCau(m)));
    }

    private static void kiemTraTuChoi() throws Exception {
        String p = taoPhieu("Đang sửa");
        String a = taoYeuCau(p, "SKU_FLT01", 1);
        String b = taoYeuCau(p, "SKU_FLT02", 1);
        kiem("Còn yêu cầu chờ thì không hủy được phiếu", !phieuDao.huy(p, NGUOI));
        int ton = ton("SKU_FLT01");
        kiem("Từ chối yêu cầu thứ nhất", NghiepVuKho.tuChoiYeuCau(a, "NV0004", NGUOI));
        kiem("Từ chối không đổi tồn", ton("SKU_FLT01") == ton);
        kiem("Còn yêu cầu khác thì vẫn Chờ phụ tùng", "Chờ phụ tùng".equals(trangThaiPhieu(p)));
        kiem("Từ chối hết thì về Đang sửa", NghiepVuKho.tuChoiYeuCau(b, "NV0004", NGUOI) && "Đang sửa".equals(trangThaiPhieu(p)));
        kiem("Không từ chối hai lần", !NghiepVuKho.tuChoiYeuCau(b, "NV0004", NGUOI));
        kiem("Phiếu chỉ có yêu cầu bị từ chối thì hủy được", phieuDao.huy(p, NGUOI));

        String c = taoPhieu("Đang sửa");
        String d = taoYeuCau(c, "SKU_FLT01", 1);
        String e = taoYeuCau(c, "SKU_FLT02", 1);
        NghiepVuKho.duyetXuatKho(d, c, "NV0004", dong(d, "SKU_FLT01", 1), NGUOI);
        kiem("Duyệt một yêu cầu, còn yêu cầu khác thì vẫn Chờ phụ tùng", "Chờ phụ tùng".equals(trangThaiPhieu(c)));
        NghiepVuKho.tuChoiYeuCau(e, "NV0004", NGUOI);
        kiem("Phiếu đã xuất phụ tùng thì không hủy được", !phieuDao.huy(c, NGUOI));
    }

    private static void kiemTraNhatKy() throws Exception {
        String ai = "nk.kho";
        String p = taoPhieu("Đang sửa");
        String m = yc.nextId();
        yc.insertWithDetails(yeuCau(m, p), dong(m, "SKU_FLT01", 1), ai);
        kiem("Ghi nhật ký lập yêu cầu", coNhatKy(ai, "Lập phiếu yêu cầu xuất kho", m));
        NghiepVuKho.duyetXuatKho(m, p, "NV0004", dong(m, "SKU_FLT01", 1), ai);
        kiem("Ghi nhật ký duyệt", coNhatKy(ai, "Duyệt xuất kho phụ tùng", m));
        String n = yc.nextId();
        yc.insertWithDetails(yeuCau(n, p), dong(n, "SKU_FLT01", 1), ai);
        NghiepVuKho.tuChoiYeuCau(n, "NV0004", ai);
        kiem("Ghi nhật ký từ chối", coNhatKy(ai, "Từ chối yêu cầu xuất kho", n));
        int truoc = demNhatKy(ai);
        kiem("Từ chối bị chặn không ghi nhật ký", !NghiepVuKho.tuChoiYeuCau(n, "NV0004", ai) && demNhatKy(ai) == truoc);
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0001", TrangThaiTienDo.DANG_SUA, ai);
        kiem("Ghi nhật ký hạng mục", coNhatKy(ai, "Cập nhật hạng mục sửa chữa", p));
        kiem("Đổi trạng thái phiếu", controller.NghiepVuPhieu.doiTrangThai(p, TrangThaiPhieu.DANG_SUA, TrangThaiPhieu.CHO_PHU_TUNG, ai));
        kiem("Ghi nhật ký trạng thái phiếu", coNhatKy(ai, "Cập nhật trạng thái phiếu", p));
    }

    private static void kiemTraHoaDonConPhuTungCho() throws Exception {
        String p = taoPhieu("Đang sửa");
        String m = taoYeuCau(p, "SKU_OIL01", 1);
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        kiem("Xong hạng mục cuối thì phiếu Hoàn thành", "Hoàn thành".equals(trangThaiPhieu(p)));
        boolean biChan = false;
        try {
            lap(p);
        } catch (SQLException ex) {
            biChan = ex.getMessage().contains("chờ xuất kho");
        }
        kiem("Không lập hóa đơn khi còn phụ tùng chờ", biChan);
        kiem("Từ chối lập không tạo hóa đơn", 0 == so("SELECT COUNT(*) FROM HoaDon WHERE maPhieuTNSC='" + p + "'"));
        NghiepVuKho.duyetXuatKho(m, p, "NV0004", dong(m, "SKU_OIL01", 1), NGUOI);
        String ma = lap(p);
        kiem("Duyệt xong thì hóa đơn tính đủ phụ tùng", 650000 == so("SELECT CAST(tongTienPhuTung AS INT) FROM HoaDon WHERE maHD='" + ma + "'"));

        String r = taoPhieu("Đang sửa");
        String t = taoYeuCau(r, "SKU_OIL01", 1);
        controller.NghiepVuPhieu.capNhatHangMuc(r, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        NghiepVuKho.tuChoiYeuCau(t, "NV0004", NGUOI);
        kiem("Từ chối khi phiếu đã xong thì giữ Hoàn thành", "Hoàn thành".equals(trangThaiPhieu(r)));
        kiem("Từ chối xong thì lập được hóa đơn", lap(r) != null);
    }

    private static void kiemTraKhoaTienDo() throws Exception {
        kiem("Nhãn Chờ sửa là Chờ kiểm tra", TrangThaiPhieu.tuNhan("Chờ sửa") == TrangThaiPhieu.CHO_KIEM_TRA);

        String p = taoPhieu("Đang sửa");
        thucThi("INSERT INTO ChiTietSuaChua_DichVu (maPhieuTNSC, maDichVu, tienCongThucTe, trangThaiTienDo) VALUES ('" + p + "', 'DV0002', 1000, N'Chờ sửa')");
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        kiem("Đổi một hạng mục không đụng hạng mục khác", "Chờ sửa".equals(trangThaiHangMuc(p, "DV0002")));
        kiem("Còn hạng mục chưa xong thì phiếu chưa xong", "Đang sửa".equals(trangThaiPhieu(p)));
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0002", TrangThaiTienDo.HOAN_THANH, NGUOI);
        lap(p);
        kiem("Phiếu có hóa đơn không đổi được hạng mục", !controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0002", TrangThaiTienDo.DANG_SUA, NGUOI));
        kiem("Phiếu có hóa đơn giữ hạng mục", "Hoàn thành".equals(trangThaiHangMuc(p, "DV0002")));
        kiem("Phiếu có hóa đơn giữ trạng thái", "Hoàn thành".equals(trangThaiPhieu(p)));
        kiem("Phiếu có hóa đơn không đổi được trạng thái",
                !controller.NghiepVuPhieu.doiTrangThai(p, TrangThaiPhieu.HOAN_THANH, TrangThaiPhieu.DANG_SUA, NGUOI));

        String h = taoPhieu("Đã hủy");
        kiem("Phiếu đã hủy không đổi được hạng mục", !controller.NghiepVuPhieu.capNhatHangMuc(h, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI));
        ChiTietSuaChua_DichVu cuaNV6 = new ChiTietSuaChua_DichVu();
        kiem("Hạng mục chưa giao: KTV nào cũng đổi được", controller.NghiepVuPhieu.duocDoiHangMuc(cuaNV6, "NV0005"));
        cuaNV6.setKyThuatVien(new NhanVien("NV0006"));
        kiem("KTV không đổi được hạng mục của người khác", !controller.NghiepVuPhieu.duocDoiHangMuc(cuaNV6, "NV0005"));
        kiem("KTV và chủ cửa hàng đổi được hạng mục", controller.NghiepVuPhieu.duocDoiHangMuc(cuaNV6, "NV0006")
                && controller.NghiepVuPhieu.duocDoiHangMuc(cuaNV6, ""));
        kiem("Phiếu đã hủy không mở lại được", "Đã hủy".equals(trangThaiPhieu(h)));
    }

    private static void kiemTraDemHomNay() throws Exception {
        int goc = yc.countDaXuatHomNay();
        String p = taoPhieu("Đang sửa");
        String m = taoYeuCau(p, "SKU_FLT02", 1);
        NghiepVuKho.duyetXuatKho(m, p, "NV0004", dong(m, "SKU_FLT02", 1), NGUOI);
        kiem("Duyệt hôm nay được đếm", yc.countDaXuatHomNay() == goc + 1);
        thucThi("UPDATE PhieuYeuCauXuatKho SET ngayXuat = DATEADD(month, -3, GETDATE()) WHERE maPhieuYC = '" + m + "'");
        kiem("Ngày khác không được đếm", yc.countDaXuatHomNay() == goc);
    }

    private static void kiemTraXoaNhanVien() throws Exception {
        NhanVien_Dao dao = new NhanVien_Dao();
        boolean biChan = false;
        try {
            dao.delete("NV0001", NGUOI);
        } catch (IllegalStateException ex) {
            biChan = true;
        }
        kiem("Không xóa nhân viên giữ tài khoản chủ cuối", biChan);
        kiem("Chủ cuối vẫn còn nhân viên và tài khoản", 1 == so("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap = 'NV0001'")
                && 1 == so("SELECT COUNT(*) FROM NhanVien WHERE maNV = 'NV0001'"));
        kiem("Chủ cuối vẫn đăng nhập được", new DangNhap_Dao().xacThuc("NV0001", "123456") != null);

        thucThi("INSERT INTO NhanVien (maNV, hoTen, soDienThoai, viTriLamViec) VALUES ('NVK01', N'Chủ thứ hai', '0999000101', N'Chủ cửa hàng')");
        thucThi("INSERT INTO TaiKhoan (tenDangNhap, matKhau, vaiTro, trangThai, maNV) VALUES ('chu.kho', 'x', N'Chủ cửa hàng', 1, 'NVK01')");
        kiem("Có chủ khác thì xóa được nhân viên chủ", dao.delete("NVK01", NGUOI));
        kiem("Tài khoản bị xóa theo", 0 == so("SELECT COUNT(*) FROM TaiKhoan WHERE tenDangNhap = 'chu.kho'"));
        kiem("Ghi nhật ký xóa nhân viên", coNhatKy(NGUOI, "Xóa nhân viên", "NVK01"));

        thucThi("INSERT INTO NhanVien (maNV, hoTen, soDienThoai, viTriLamViec) VALUES ('NVK02', N'Không tài khoản', '0999000102', N'Lễ tân')");
        kiem("Xóa nhân viên không có tài khoản", dao.delete("NVK02", NGUOI));
        kiem("Xóa nhân viên không tồn tại", !dao.delete("NVK02", NGUOI));

        int truoc = demNhatKy(NGUOI);
        biChan = false;
        try {
            dao.delete("NV0002", NGUOI);
        } catch (SQLException ex) {
            biChan = true;
        }
        kiem("Nhân viên đã lập phiếu không xóa được", biChan);
        kiem("Xóa thất bại giữ tài khoản", 1 == so("SELECT COUNT(*) FROM TaiKhoan WHERE maNV = 'NV0002'"));
        kiem("Xóa thất bại không ghi nhật ký", demNhatKy(NGUOI) == truoc);
    }

    private static void kiemTraCauHinh() throws Exception {
        File thuMuc = Files.createTempDirectory("autora").toFile();
        File tep = new File(thuMuc, "database.properties");
        try {
            kiem("Thiếu tệp thì báo tên tệp", loiCauHinh(tep).contains("database.properties"));
            Files.write(tep.toPath(), "url=jdbc:x\nuser=u\n".getBytes(StandardCharsets.UTF_8));
            kiem("Thiếu giá trị thì báo tên khóa", loiCauHinh(tep).contains("password"));
            Files.write(tep.toPath(), "url=jdbc:x\nuser=u\npassword=Mật!khẩu\n".getBytes(StandardCharsets.UTF_8));
            kiem("Đọc đủ cấu hình", "Mật!khẩu".equals(ConnectDB.docCauHinh(tep).getProperty("password")));
        } finally {
            tep.delete();
            thuMuc.delete();
        }
    }

    private static void kiemTraBanGiao() throws Exception {
        PhieuBanGiao_Dao dao = new PhieuBanGiao_Dao();
        kiem("Tất cả có phiếu đã và chưa bàn giao", coPhieu(dao.findDanhSach("", "Tất cả"), "PTNSC00001") && coPhieu(dao.findDanhSach("", "Tất cả"), "PTNSC00002"));
        kiem("Chờ bàn giao chỉ có phiếu chưa bàn giao", coPhieu(dao.findDanhSach("", "Chờ bàn giao"), "PTNSC00002") && !coPhieu(dao.findDanhSach("", "Chờ bàn giao"), "PTNSC00001"));
        kiem("Đã bàn giao chỉ có phiếu đã bàn giao", coPhieu(dao.findDanhSach("", "Đã bàn giao"), "PTNSC00001") && !coPhieu(dao.findDanhSach("", "Đã bàn giao"), "PTNSC00002"));
        kiem("Tìm theo biển số", coPhieu(dao.findDanhSach("50E-999", "Chờ bàn giao"), "PTNSC00002") && !coPhieu(dao.findDanhSach("51H-123", "Chờ bàn giao"), "PTNSC00002"));

        String p = taoPhieu("Đang sửa");
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        boolean biChan = false;
        try {
            dao.xacNhan(p, "NV0002", "");
        } catch (SQLException ex) {
            biChan = true;
        }
        kiem("Chưa có hóa đơn thì không bàn giao", biChan);
        lap(p);
        kiem("Có hóa đơn thì bàn giao được", dao.xacNhan(p, "NV0002", ""));
        PhieuTiepNhanVaSuaChua phieuIn = dao.findChiTiet(p);
        kiem("Phiếu xuất xưởng có người bàn giao, ngày và hóa đơn", phieuIn.getBanGiao() != null
                && "NV0002".equals(phieuIn.getBanGiao().getNhanVienBanGiao().getMaNV())
                && phieuIn.getBanGiao().getNgayBanGiao() != null && phieuIn.getHoaDon() != null);
        kiem("Bàn giao xong chuyển sang danh sách đã bàn giao", coPhieu(dao.findDanhSach("", "Đã bàn giao"), p) && !coPhieu(dao.findDanhSach("", "Chờ bàn giao"), p));
        biChan = false;
        try {
            dao.xacNhan(p, "NV0002", "");
        } catch (SQLException ex) {
            biChan = true;
        }
        kiem("Không bàn giao hai lần", biChan);
        String h = taoPhieu("Đã hủy");
        kiem("Phiếu đã hủy không có trong danh sách", !coPhieu(dao.findDanhSach("", "Tất cả"), h));
    }

    private static boolean coPhieu(List<PhieuTiepNhanVaSuaChua> dong, String ma) {
        for (PhieuTiepNhanVaSuaChua d : dong) {
            if (ma.equals(d.getMaPhieuTNSC())) {
                return true;
            }
        }
        return false;
    }

    private static void kiemTraThemDichVuPhieuXong() throws Exception {
        ChiTietSuaChua_DichVu_Dao dao = new ChiTietSuaChua_DichVu_Dao();
        String xong = taoPhieu("Đang sửa");
        controller.NghiepVuPhieu.capNhatHangMuc(xong, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        kiem("Không thêm dịch vụ vào phiếu đã hoàn thành", !dao.insert(dongDichVu(xong)));
        kiem("Phiếu đã hoàn thành vẫn một dịch vụ", 1 == so("SELECT COUNT(*) FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = '" + xong + "'"));
        String ma = lap(xong);
        kiem("Hóa đơn chỉ tính dịch vụ đã làm", 100000 == so("SELECT CAST(tongTienCong AS INT) FROM HoaDon WHERE maHD = '" + ma + "'"));
        kiem("Xe vẫn bàn giao được", new PhieuBanGiao_Dao().xacNhan(xong, "NV0002", ""));
        kiem("Phiếu đang sửa vẫn thêm được dịch vụ", dao.insert(dongDichVu(taoPhieu("Đang sửa"))));
        kiem("Phiếu đã hủy không thêm được dịch vụ", !dao.insert(dongDichVu(taoPhieu("Đã hủy"))));
    }

    private static ChiTietSuaChua_DichVu dongDichVu(String p) {
        ChiTietSuaChua_DichVu d = new ChiTietSuaChua_DichVu();
        d.setPhieu(new PhieuTiepNhanVaSuaChua(p));
        d.setDichVu(new DichVu("DV0002"));
        d.setTrangThaiTienDo(TrangThaiTienDo.CHO_SUA);
        d.setTienCongThucTe(150000);
        return d;
    }

    private static void kiemTraSuaPhuTung() throws Exception {
        PhuTung_Dao dao = new PhuTung_Dao();
        PhuTung cu = dao.findById("SKU_BRK01");
        int ton = cu.getSoLuongTon();
        thucThi("UPDATE PhuTung SET soLuongTon = soLuongTon - 3 WHERE maSKU = 'SKU_BRK01'");
        double giaMoi = cu.getGiaBanLe() + 1000;
        cu.setGiaBanLe(giaMoi);
        kiem("Sửa phụ tùng thành công", dao.update(cu, NGUOI));
        kiem("Sửa giá phụ tùng được ghi nhật ký", so("SELECT COUNT(*) FROM NhatKyHoatDong WHERE hanhDong = N'Sửa giá phụ tùng' AND doiTuong = 'SKU_BRK01'") == 1);
        kiem("Màn hình cũ không ghi đè tồn kho", ton("SKU_BRK01") == ton - 3);
        kiem("Sửa phụ tùng vẫn lưu giá mới", dao.findById("SKU_BRK01").getGiaBanLe() == giaMoi);
    }

    private static void kiemTraYeuCauPhieuDaKhoa() throws Exception {
        for (String trangThai : new String[] {"Đã hủy", "Hoàn thành"}) {
            String p = taoPhieu(trangThai);
            boolean biChan = false;
            try {
                taoYeuCau(p, "SKU_FLT01", 1);
            } catch (SQLException ex) {
                biChan = ex.getMessage().contains("không thể yêu cầu phụ tùng");
            }
            kiem("Không gửi yêu cầu cho phiếu " + trangThai, biChan);
            kiem("Phiếu " + trangThai + " giữ nguyên trạng thái", trangThai.equals(trangThaiPhieu(p)));
            kiem("Phiếu " + trangThai + " không có yêu cầu mồ côi", 0 == so("SELECT COUNT(*) FROM PhieuYeuCauXuatKho WHERE maPhieuTNSC = '" + p + "'"));
        }
    }

    private static void kiemTraThuCongNo() throws Exception {
        TrangChuQuanLy_Dao trangChu = new TrangChuQuanLy_Dao();
        LocalDate homNay = LocalDate.now();
        kiem("Hóa đơn mẫu tính vào ngày thanh toán", trangChu.doanhThuNgay(LocalDate.of(2026, 10, 20)) >= 1506600);
        double goc = trangChu.doanhThuNgay(homNay);

        String p = taoPhieu("Đang sửa");
        controller.NghiepVuPhieu.capNhatHangMuc(p, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        String ma = controller.NghiepVuHoaDon.lapHoaDon(p, null, "VAT08", HinhThucThanhToan.CONG_NO, null, "NV0002");
        double tong = hoaDon.findById(ma).getTongThanhToan();
        kiem("Công nợ chưa thu chưa tính doanh thu", trangChu.doanhThuNgay(homNay) == goc);
        kiem("Công nợ chưa có ngày thanh toán", q("SELECT ngayThanhToan FROM HoaDon WHERE maHD = '" + ma + "'") == null);

        thucThi("UPDATE HoaDon SET ngayLap = DATEADD(month, -1, GETDATE()) WHERE maHD = '" + ma + "'");
        controller.NghiepVuHoaDon.thuCongNo(ma, HinhThucThanhToan.TIEN_MAT, 999999999.0, "thu.ngan");
        kiem("Thu nợ hôm nay tính vào doanh thu hôm nay", trangChu.doanhThuNgay(homNay) == goc + tong);
        kiem("Thu nợ tính vào doanh thu tháng này", trangChu.doanhThuTheoNgay(homNay, homNay).get(homNay) == goc + tong);
        kiem("Thu nợ có trong bảng doanh thu hôm nay", !trangChu.bangDoanhThu(homNay, homNay).isEmpty());
        kiem("Ghi nhật ký thu nợ", coNhatKy("thu.ngan", "Thu tiền công nợ", ma));

        String tra = taoPhieu("Đang sửa");
        controller.NghiepVuPhieu.capNhatHangMuc(tra, "DV0001", TrangThaiTienDo.HOAN_THANH, NGUOI);
        double truoc = trangChu.doanhThuNgay(homNay);
        String maTra = lap(tra);
        kiem("Trả ngay tính vào doanh thu ngay", trangChu.doanhThuNgay(homNay) == truoc + hoaDon.findById(maTra).getTongThanhToan());
        hoaDon.huy(maTra, "Lập sai", NGUOI);
        kiem("Hóa đơn hủy không tính doanh thu", trangChu.doanhThuNgay(homNay) == truoc);
    }

    private static void kiemTraDoiChuXe() throws Exception {
        thucThi("INSERT INTO KhachHang (maKH, hoTen, soDienThoai, diaChi) VALUES ('KHK1', N'Chủ cũ', '0999000201', N'A'), ('KHK2', N'Chủ mới', '0999000202', N'B')");
        thucThi("INSERT INTO Xe (bienSo, soVIN, hangXe, dongXe, doiXe, mauSon, maKH) VALUES ('77K-100.01', 'VINKHO0000000001', 'Honda', 'City', 2020, N'Đỏ', 'KHK1')");
        PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
        List<DichVu> dichVu = Arrays.asList(new DichVu("DV0002"));
        PhieuTiepNhanVaSuaChua cu = phieuXe("77K-100.01");
        controller.NghiepVuPhieu.tiepNhan(null, null, cu, dichVu);
        String maCu = cu.getMaPhieuTNSC();
        kiem("Tiếp nhận lưu chủ xe lúc đó", "KHK1".equals(q("SELECT maKH FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = '" + maCu + "'")));
        thucThi("UPDATE ChiTietSuaChua_DichVu SET trangThaiTienDo = N'Hoàn thành' WHERE maPhieuTNSC = '" + maCu + "'");
        thucThi("UPDATE PhieuTiepNhanVaSuaChua SET trangThai = N'Hoàn thành' WHERE maPhieuTNSC = '" + maCu + "'");
        String ma = lap(maCu);

        Xe_Dao xeDao = new Xe_Dao();
        Xe xe = xeDao.findById("77K-100.01");
        xe.setKhachHang(new KhachHang("KHK2"));
        kiem("Đổi chủ xe", xeDao.update(xe));
        kiem("Hóa đơn cũ vẫn ghi chủ cũ", "Chủ cũ".equals(hoaDon.findById(ma).getPhieu().getXe().getKhachHang().getHoTen()));
        kiem("Thông tin in hóa đơn vẫn ghi chủ cũ", "Chủ cũ".equals(hoaDon.findThongTinPhieu(maCu).getXe().getKhachHang().getHoTen()));
        kiem("Phiếu cũ vẫn ghi chủ cũ", "Chủ cũ".equals(dao.findById(maCu).getXe().getKhachHang().getHoTen()));

        KhachHang_Dao khDao = new KhachHang_Dao();
        kiem("Lịch sử cũ thuộc chủ cũ", khDao.lichSuSuaChua("KHK1").size() == 1 && khDao.lichSuSuaChua("KHK2").isEmpty());
        kiem("Chủ cũ đã có phiếu thì không xóa được", !khDao.delete("KHK1", "admin"));

        PhieuTiepNhanVaSuaChua moi = phieuXe("77K-100.01");
        controller.NghiepVuPhieu.tiepNhan(null, null, moi, dichVu);
        kiem("Phiếu mới ghi chủ mới", "KHK2".equals(q("SELECT maKH FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = '" + moi.getMaPhieuTNSC() + "'")));
        kiem("Phiếu mới đọc ra chủ mới", "Chủ mới".equals(dao.findById(moi.getMaPhieuTNSC()).getXe().getKhachHang().getHoTen()));
    }

    private static PhieuTiepNhanVaSuaChua phieuXe(String bienSo) {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setXe(new Xe(bienSo));
        p.setNhanVienLap(new NhanVien("NV0003"));
        p.setYeuCauBanDau("Kiểm tra");
        p.setSoKm(100);
        p.setMucNhienLieu(50);
        p.setThoiGianTiepNhan(LocalDateTime.now());
        p.setTrangThai(TrangThaiPhieu.CHO_KIEM_TRA);
        p.setUuTien(MucUuTien.THUONG);
        return p;
    }

    private static String loiCauHinh(File tep) {
        try {
            ConnectDB.docCauHinh(tep);
            return "";
        } catch (SQLException ex) {
            return ex.getMessage();
        }
    }

    private static String lap(String p) throws SQLException {
        return controller.NghiepVuHoaDon.lapHoaDon(p, null, "VAT08", HinhThucThanhToan.CHUYEN_KHOAN, null, "NV0002");
    }

    private static String taoPhieu(String trangThai) throws Exception {
        String ma = "KHO" + (++stt);
        thucThi("INSERT INTO PhieuTiepNhanVaSuaChua (maPhieuTNSC, bienSo, maKH, maNV_LapPhieu, trangThai) VALUES ('" + ma + "', '50E-999.12', 'KH0002', 'NV0002', N'" + trangThai + "')");
        thucThi("INSERT INTO ChiTietSuaChua_DichVu (maPhieuTNSC, maDichVu, tienCongThucTe, trangThaiTienDo) VALUES ('" + ma + "', 'DV0001', 100000, N'Đang sửa')");
        return ma;
    }

    private static String taoYeuCau(String p, String sku, int soLuong) throws Exception {
        String m = yc.nextId();
        yc.insertWithDetails(yeuCau(m, p), dong(m, sku, soLuong), NGUOI);
        return m;
    }

    private static PhieuYeuCauXuatKho yeuCau(String m, String p) {
        return new PhieuYeuCauXuatKho(m, LocalDateTime.now(), null, TrangThaiYeuCauXuat.CHO_XUAT,
                new PhieuTiepNhanVaSuaChua(p), new NhanVien("NV0005"), null);
    }

    private static List<ChiTietYeuCauXuatKho> dong(String m, String sku, int soLuong) throws Exception {
        return Arrays.asList(new ChiTietYeuCauXuatKho(new PhieuYeuCauXuatKho(m), new dao.PhuTung_Dao().findById(sku), soLuong));
    }

    private static int ton(String sku) throws Exception {
        return so("SELECT soLuongTon FROM PhuTung WHERE maSKU = '" + sku + "'");
    }

    private static String trangThaiPhieu(String p) throws Exception {
        return q("SELECT trangThai FROM PhieuTiepNhanVaSuaChua WHERE maPhieuTNSC = '" + p + "'");
    }

    private static String trangThaiYeuCau(String m) throws Exception {
        return q("SELECT trangThai FROM PhieuYeuCauXuatKho WHERE maPhieuYC = '" + m + "'");
    }

    private static String trangThaiHangMuc(String p, String dv) throws Exception {
        return q("SELECT trangThaiTienDo FROM ChiTietSuaChua_DichVu WHERE maPhieuTNSC = '" + p + "' AND maDichVu = '" + dv + "'");
    }

    private static boolean coNhatKy(String ai, String hanhDong, String doiTuong) throws Exception {
        return so("SELECT COUNT(*) FROM NhatKyHoatDong WHERE tenDangNhap = '" + ai + "' AND hanhDong = N'" + hanhDong
                + "' AND doiTuong = '" + doiTuong + "'") > 0;
    }

    private static int demNhatKy(String ai) throws Exception {
        return so("SELECT COUNT(*) FROM NhatKyHoatDong WHERE tenDangNhap = '" + ai + "'");
    }

    /** Nhiều phiếu hơn một nhóm mã IN: mỗi phiếu vẫn nhận đúng dòng dịch vụ của nó. Chạy cuối vì thêm nhiều phiếu. */
    private static void kiemTraTienDoNhieuPhieu() throws Exception {
        int soPhieu = dao.TienDoSuaChua_Dao.SO_MA_MOI_LAN + 50;
        thucThi("DECLARE @i INT = 1; WHILE @i <= " + soPhieu + " BEGIN "
                + "DECLARE @ma VARCHAR(30) = 'PTNHIEU' + RIGHT('0000' + CAST(@i AS VARCHAR(10)), 4); "
                + "INSERT INTO PhieuTiepNhanVaSuaChua (maPhieuTNSC, bienSo, maKH, maNV_LapPhieu, trangThai, thoiGianTiepNhan) "
                + "VALUES (@ma, '60A-456.78', 'KH0003', 'NV0002', N'Hoàn thành', DATEADD(DAY, -400, GETDATE())); "
                + "INSERT INTO ChiTietSuaChua_DichVu (maPhieuTNSC, maDichVu, maNV_KyThuat, trangThaiTienDo, tienCongThucTe) "
                + "VALUES (CASE WHEN @i = 1 AND 'a' = 'A' THEN LOWER(@ma) ELSE @ma END, CASE WHEN @i % 2 = 0 THEN 'DV0002' ELSE 'DV0004' END, 'NV0005', N'Hoàn thành', 1); "
                + "SET @i = @i + 1; END");
        List<PhieuTiepNhanVaSuaChua> ds = new dao.TienDoSuaChua_Dao().searchPhieuĐượcGiao("", "", "Tất cả");
        int dung = 0;
        for (PhieuTiepNhanVaSuaChua p : ds) {
            if (p.getMaPhieuTNSC().startsWith("PTNHIEU") && p.getDanhSachDichVu().size() == 1) {
                int i = Integer.parseInt(p.getMaPhieuTNSC().substring(7));
                String mong = i % 2 == 0 ? "DV0002" : "DV0004";
                if (mong.equals(p.getDanhSachDichVu().get(0).getDichVu().getMaDichVu())) {
                    dung++;
                }
            }
        }
        kiem("Hơn một nhóm mã: mọi phiếu nhận đúng một dòng dịch vụ của nó", dung == soPhieu);
        PhieuTiepNhanVaSuaChua mau = null;
        for (PhieuTiepNhanVaSuaChua p : ds) {
            if ("PTNSC00001".equals(p.getMaPhieuTNSC())) {
                mau = p;
            }
        }
        kiem("Phiếu mẫu vẫn đủ 3 dòng dịch vụ", mau != null && mau.getDanhSachDichVu().size() == 3);
    }

    private static void thucThi(String sql) throws Exception {
        try (Connection c = ConnectDB.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate(sql);
        }
    }

    private static String q(String sql) throws Exception {
        try (Connection c = ConnectDB.getConnection(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            return r.next() ? r.getString(1) : null;
        }
    }

    private static int so(String sql) throws Exception {
        return Integer.parseInt(q(sql));
    }

    /** Dữ liệu mẫu: NV0005 xong 2 hạng mục trên phiếu ngày 20/10, phiếu ngày 23/10 chưa xong hạng mục nào. */
    private static void kiemTraThongKeKtvTheoKy() throws Exception {
        dao.ThongKe_Dao thongKe = new dao.ThongKe_Dao();
        kiem("Thống kê KTV: ngày 20/10 có 2 hạng mục xong", hangMucXong(thongKe, java.time.LocalDate.of(2026, 10, 20)) == 2);
        kiem("Thống kê KTV: ngày 23/10 không cộng hạng mục của ngày khác", hangMucXong(thongKe, java.time.LocalDate.of(2026, 10, 23)) == 0);
    }

    /** Doanh thu theo ngày thu tiền như trang chủ: hóa đơn trả sau được tính vào ngày trả. */
    private static void kiemTraThongKeDoanhThu() throws Exception {
        dao.ThongKe_Dao thongKe = new dao.ThongKe_Dao();
        java.time.LocalDate lap = java.time.LocalDate.of(2026, 10, 20);
        java.time.LocalDate tra = java.time.LocalDate.of(2026, 11, 2);
        kiem("Thống kê: doanh thu ngày lập = ngày trả", doanhThu(thongKe, lap) == 1506600);
        thucThi("UPDATE HoaDon SET ngayThanhToan = '2026-11-02 09:00' WHERE maHD = 'HD000001'");
        try {
            kiem("Thống kê: trả ngày khác thì không tính vào ngày lập", doanhThu(thongKe, lap) == 0);
            kiem("Thống kê: tính vào ngày thu tiền", doanhThu(thongKe, tra) == 1506600);
        } finally {
            thucThi("UPDATE HoaDon SET ngayThanhToan = '2026-10-20 16:45' WHERE maHD = 'HD000001'");
        }
    }

    private static double doanhThu(dao.ThongKe_Dao thongKe, java.time.LocalDate ngay) throws Exception {
        return controller.QLThongKeController.tinhChiSo(thongKe.taiDuLieuThongKe(ngay, ngay)).tongDoanhThu;
    }

    /** Lợi nhuận, tỷ trọng, tỷ lệ và giá trị tồn do controller tính từ số liệu đọc được. */
    private static void kiemTraThongKeTuTinh() {
        java.time.LocalDate ngay = java.time.LocalDate.of(2026, 10, 1);
        entity.PhuTung pt = new entity.PhuTung("SKU_TK01");
        pt.setGiaBanLe(2000);
        pt.setGiaNhap(1000);
        pt.setSoLuongTon(4);
        pt.setNguongCanhBao(5);
        entity.NhanVien ktv = new entity.NhanVien("NV0005", "KTV", "0900000005", "Q1", entity.VaiTro.KY_THUAT_VIEN);
        entity.NangSuatKTV ns = new entity.NangSuatKTV(ktv, 1, 1, 3, 0);
        entity.DuLieuThongKe d = new entity.DuLieuThongKe(
                java.util.Arrays.asList(new entity.DoanhThuNgay(ngay, 1, 100, 300, 0, 0, 400)), 500,
                java.util.Arrays.asList(new entity.ThongKePhuTung(pt, 0, 0, 0, 0)), 0, null, 2, 1,
                java.util.Arrays.asList(ns), null);
        controller.QLThongKeController.ChiSo c = controller.QLThongKeController.tinhChiSo(d);
        kiem("Thống kê: lỗ hiện số âm, không bị chặn về 0", c.loiNhuan == -100);
        kiem("Thống kê: tỷ trọng tiền công", c.tyTrongTienCong == 25.0 && c.tyTrongPhuTung == 75.0);
        kiem("Thống kê: tỷ lệ hoàn thành của KTV", controller.QLThongKeController.tyLeHoanThanh(ns) == 25.0);
        kiem("Thống kê: giá trị tồn và cảnh báo", c.giaTriTonKho == 4000 && controller.NghiepVuKho.duoiNguongCanhBao(pt));
        kiem("Thống kê: tỷ lệ xe sửa xong và KTV hoạt động", c.tyLeXeSuaXong == 50.0 && c.soKyThuatVienHoatDong == 1);
    }

    /** Dịch vụ và nhà cung cấp: thêm sinh mã mới, sửa, xóa có ghi nhật ký, chặn xóa khi đã dùng. */
    private static void kiemTraDanhMuc() throws Exception {
        dao.DichVu_Dao dvDao = new dao.DichVu_Dao();
        entity.DichVu dv = new entity.DichVu();
        dv.setTenDichVu("Rửa xe kiểm tra");
        dv.setTienCong(80000);
        dv.setThoiGianChuan(30);
        String ma = dvDao.luu(dv, NGUOI);
        kiem("Dịch vụ mới có mã DV kế tiếp", ma.startsWith("DV") && dvDao.search(ma).size() == 1);
        dv.setMaDichVu(ma);
        dv.setTienCong(90000);
        dvDao.luu(dv, NGUOI);
        kiem("Sửa tiền công dịch vụ", dvDao.search(ma).get(0).getTienCong() == 90000);
        kiem("Dịch vụ đã dùng trên phiếu không xóa được", !dvDao.xoa("DV0001", NGUOI));
        kiem("Dịch vụ chưa dùng xóa được", dvDao.xoa(ma, NGUOI) && dvDao.search(ma).isEmpty());
        kiem("Thêm, sửa, xóa dịch vụ đều ghi nhật ký", so("SELECT COUNT(*) FROM NhatKyHoatDong WHERE doiTuong = '" + ma + "'") == 3);

        dao.NhaCungCap_Dao nccDao = new dao.NhaCungCap_Dao();
        entity.NhaCungCap ncc = new entity.NhaCungCap();
        ncc.setTenNCC("NCC kiểm tra");
        ncc.setSoDienThoai("0901234567");
        ncc.setDiaChi("Q1");
        String maNcc = nccDao.luu(ncc, NGUOI);
        kiem("Nhà cung cấp mới có mã NCC kế tiếp", maNcc.startsWith("NCC") && nccDao.search(maNcc).size() == 1);
        kiem("Nhà cung cấp chưa có phiếu nhập xóa được", nccDao.xoa(maNcc, NGUOI) && nccDao.search(maNcc).isEmpty());
        kiem("Số phút không phải số báo lỗi rõ ràng", baoLoi(() -> controller.QLDanhMucController.docSoPhut("abc")));
    }

    /** Sao lưu bằng tài khoản ứng dụng (db_backupoperator); tệp nằm trên máy chạy SQL Server, ở đây là cùng máy. */
    private static void kiemTraSaoLuu() throws Exception {
        String tep = new dao.SaoLuu_Dao().saoLuu(NGUOI);
        java.io.File f = new java.io.File(tep);
        kiem("Sao lưu tạo tệp .bak", tep.endsWith(".bak") && f.isFile() && f.length() > 0);
        kiem("Sao lưu được ghi nhật ký", so("SELECT COUNT(*) FROM NhatKyHoatDong WHERE hanhDong = N'Sao lưu dữ liệu'") == 1);
        f.delete();
    }

    private static boolean baoLoi(Runnable viec) {
        try {
            viec.run();
            return false;
        } catch (IllegalArgumentException ex) {
            return true;
        }
    }

    private static int hangMucXong(dao.ThongKe_Dao thongKe, java.time.LocalDate ngay) throws Exception {
        for (entity.NangSuatKTV n : thongKe.taiDuLieuThongKe(ngay, ngay).getDanhSachNangSuatKTV()) {
            if ("NV0005".equals(n.getKyThuatVien().getMaNV())) {
                return n.getHangMucHoanThanh();
            }
        }
        return -1;
    }

    private static void kiemTraDinhDangSKU() {
        kiem("SKU: SKU-OIL01 hợp lệ", PhuTung.dungDinhDangSKU("SKU-OIL01"));
        kiem("SKU: 26 ký tự sau SKU- hợp lệ", PhuTung.dungDinhDangSKU("SKU-" + "A".repeat(26)));
        kiem("SKU: 27 ký tự sau SKU- bị từ chối", !PhuTung.dungDinhDangSKU("SKU-" + "A".repeat(27)));
        kiem("SKU: chỉ có SKU- bị từ chối", !PhuTung.dungDinhDangSKU("SKU-"));
        kiem("SKU: thiếu tiền tố bị từ chối", !PhuTung.dungDinhDangSKU("OIL01"));
        kiem("SKU: SKU_ cũ bị từ chối khi tạo mới", !PhuTung.dungDinhDangSKU("SKU_OIL01"));
        kiem("SKU: khoảng trắng hoặc dấu bị từ chối", !PhuTung.dungDinhDangSKU("SKU-DẦU 01"));
        kiem("SKU: mã cũ vẫn đọc được", new PhuTung("SKU_OIL01").getMaSKU().equals("SKU_OIL01"));
    }

    private static void kiem(String ten, boolean dat) {
        if (!dat) {
            soLoi++;
            System.out.println("SAI: " + ten);
        }
    }
}
