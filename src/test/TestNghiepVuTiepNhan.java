package test;

import controller.DangNhapController;
import controller.NghiepVuKho;
import controller.NghiepVuPhieu;
import controller.QLKhuyenMaiController;
import controller.QLTiepNhanSuaChuaController;
import controller.TrangChuQuanLyController;
import dao.ChiTietSuaChua_DichVu_Dao;
import dao.DangNhap_Dao;
import dao.KhuyenMai_Dao;
import dao.PhieuTiepNhanVaSuaChua_Dao;
import entity.ChiTietSuaChua_DichVu;
import entity.DichVu;
import entity.HinhThucKhuyenMai;
import entity.HinhThucThanhToan;
import entity.KhachHang;
import entity.KhuyenMai;
import entity.LoaiKhachHang;
import entity.MucUuTien;
import entity.NhanVien;
import entity.PhamViKhuyenMai;
import util.PhienDangNhap;
import entity.PhieuTiepNhanVaSuaChua;
import entity.Thue;
import entity.TrangThaiHoaDon;
import entity.TrangThaiPhieu;
import entity.TrangThaiTienDo;
import entity.TrangThaiYeuCauXuat;
import entity.VaiTro;
import entity.Xe;
import util.MatKhauUtil;
import util.PdfExporter;
import util.XuatFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Kiểm thử không cần thư viện ngoài. Chạy không tham số: chỉ kiểm tra quy tắc nghiệp vụ.
 * Chạy với tham số "db": kiểm tra thêm trên CSDL mẫu mới tạo (dữ liệu tạo ra được xóa ở cuối).
 */
public class TestNghiepVuTiepNhan {
    private static int soLoi;

    public static void main(String[] args) throws Exception {
        kiemTraEnum();
        kiemTraKhuyenMai();
        kiemTraPhieu();
        kiemTraDieuKienHoanThanh();
        kiemTraHoTro();
        if (args.length > 0 && "db".equals(args[0])) {
            kiemTraDangNhapCsdl();
            kiemTraPhieuCsdl();
            kiemTraKhuyenMaiCsdl();
            kiemTraTiepNhanCsdl();
            kiemTraDatLaiMatKhauCsdl();
            kiemTraBuocKiemTraCsdl();
            kiemTraSwingBaoGia();
        }
        System.out.println(soLoi == 0 ? "TAT CA DAT" : "SO LOI: " + soLoi);
        if (soLoi > 0) {
            System.exit(1);
        }
    }

    private static <E extends Enum<E>> void vongDoiEnum(String ten, Class<E> loai, java.util.function.Function<String, E> fromDb) {
        for (E giaTri : loai.getEnumConstants()) {
            dung(ten + " khứ hồi " + giaTri.name(), fromDb.apply(giaTri.toString()) == giaTri);
        }
        loi(ten + " nhận chữ lạ", () -> fromDb.apply("Chữ lạ"));
        loi(ten + " nhận null", () -> fromDb.apply(null));
    }

    private static void kiemTraEnum() {
        vongDoiEnum("HinhThucThanhToan", HinhThucThanhToan.class, HinhThucThanhToan::fromDb);
        vongDoiEnum("TrangThaiHoaDon", TrangThaiHoaDon.class, TrangThaiHoaDon::fromDb);
        vongDoiEnum("LoaiKhachHang", LoaiKhachHang.class, LoaiKhachHang::fromDb);
        vongDoiEnum("HinhThucKhuyenMai", HinhThucKhuyenMai.class, HinhThucKhuyenMai::fromDb);
        vongDoiEnum("PhamViKhuyenMai", PhamViKhuyenMai.class, PhamViKhuyenMai::fromDb);
        vongDoiEnum("VaiTro", VaiTro.class, VaiTro::fromDb);
        vongDoiEnum("TrangThaiPhieu", TrangThaiPhieu.class, TrangThaiPhieu::fromDb);
        vongDoiEnum("MucUuTien", MucUuTien.class, MucUuTien::fromDb);
        vongDoiEnum("TrangThaiTienDo", TrangThaiTienDo.class, TrangThaiTienDo::fromDb);
        vongDoiEnum("TrangThaiYeuCauXuat", TrangThaiYeuCauXuat.class, TrangThaiYeuCauXuat::fromDb);
        dung("Chờ sửa là trạng thái sau chốt báo giá", TrangThaiPhieu.tuNhan("Chờ sửa") == TrangThaiPhieu.CHO_SUA);
        dung("Phiếu Chờ kiểm tra hiện là Chờ sửa cho kỹ thuật viên",
                "Chờ sửa".equals(controller.NghiepVuPhieu.trangThaiHienThiKTV(new PhieuTiepNhanVaSuaChua())));
    }

    private static void kiemTraKhuyenMai() {
        LocalDate d1 = LocalDate.of(2026, 1, 1);
        LocalDate d2 = LocalDate.of(2026, 1, 31);
        dat("KM % 100 hợp lệ (biên)", () -> new KhuyenMai("KM1", "A", HinhThucKhuyenMai.PHAN_TRAM, 100, d1, d2, true));
        loi("KM % trên 100", () -> new KhuyenMai("KM1", "A", HinhThucKhuyenMai.PHAN_TRAM, 100.5, d1, d2, true));
        loi("KM giá trị 0", () -> new KhuyenMai("KM1", "A", HinhThucKhuyenMai.TIEN_MAT, 0, d1, d2, true));
        loi("KM hình thức lạ", () -> new KhuyenMai("KM1", "A", HinhThucKhuyenMai.fromDb("Tặng quà"), 5, d1, d2, true));
        loi("KM kết thúc trước bắt đầu", () -> new KhuyenMai("KM1", "A", HinhThucKhuyenMai.TIEN_MAT, 5, d2, d1, true));
        loi("KM thiếu tên", () -> new KhuyenMai("KM1", " ", HinhThucKhuyenMai.TIEN_MAT, 5, d1, d2, true));

        KhuyenMai km = new KhuyenMai("KM1", "A", HinhThucKhuyenMai.TIEN_MAT, 5, d1, d2, true);
        dung("Sắp diễn ra", "Sắp diễn ra".equals(controller.NghiepVuHoaDon.tinhTrangKhuyenMai(km, d1.minusDays(1))));
        dung("Đang áp dụng ngày đầu", "Đang áp dụng".equals(controller.NghiepVuHoaDon.tinhTrangKhuyenMai(km, d1)));
        dung("Đang áp dụng ngày cuối", "Đang áp dụng".equals(controller.NghiepVuHoaDon.tinhTrangKhuyenMai(km, d2)));
        dung("Hết hạn", "Hết hạn".equals(controller.NghiepVuHoaDon.tinhTrangKhuyenMai(km, d2.plusDays(1))));
        km.setTrangThai(false);
        dung("Ngừng áp dụng ưu tiên", "Ngừng áp dụng".equals(controller.NghiepVuHoaDon.tinhTrangKhuyenMai(km, d1)));
    }

    private static void kiemTraPhieu() {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua("P1");
        loi("Số km âm", () -> p.setSoKm(-1));
        loi("Nhiên liệu trên 100", () -> p.setMucNhienLieu(100.1));
        loi("Trạng thái lạ", () -> p.setTrangThai(TrangThaiPhieu.fromDb("Đã xóa")));
        LocalDateTime gio = LocalDateTime.of(2026, 1, 1, 8, 0);
        PhieuTiepNhanVaSuaChua q = new PhieuTiepNhanVaSuaChua("P2");
        q.setXe(new Xe("51H-123.45"));
        q.setNhanVienLap(new NhanVien("NV0002"));
        q.setThoiGianTiepNhan(gio);
        q.setThoiGianDuKien(gio.minusMinutes(1));
        loi("Dự kiến trước tiếp nhận", q::kiemTraHopLe);
    }

    private static boolean coTheHoanThanh(List<ChiTietSuaChua_DichVu> dong) {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setDanhSachDichVu(dong);
        return controller.NghiepVuPhieu.coTheHoanThanh(p);
    }

    private static int tienDo(TrangThaiPhieu trangThai, int tong, int xong) {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setTrangThai(trangThai);
        List<ChiTietSuaChua_DichVu> hangMuc = new ArrayList<>();
        for (int i = 0; i < tong; i++) {
            hangMuc.add(dong(i < xong ? TrangThaiTienDo.HOAN_THANH : TrangThaiTienDo.DANG_SUA));
        }
        p.setDanhSachDichVu(hangMuc);
        return controller.NghiepVuPhieu.phanTramTienDo(p);
    }

    private static void kiemTraDieuKienHoanThanh() {
        dung("Tiến độ: xong là 100", tienDo(TrangThaiPhieu.HOAN_THANH, 2, 2) == 100);
        dung("Tiến độ: chờ kiểm tra chưa làm là 0", tienDo(TrangThaiPhieu.CHO_KIEM_TRA, 2, 0) == 0);
        dung("Tiến độ: đang sửa theo hạng mục", tienDo(TrangThaiPhieu.DANG_SUA, 4, 1) == 25);
        dung("Tiến độ: đang sửa chưa xong mục nào là 0", tienDo(TrangThaiPhieu.DANG_SUA, 4, 0) == 0
                && tienDo(TrangThaiPhieu.DANG_SUA, 0, 0) == 0);
        dung("Tiến độ: chờ phụ tùng theo hạng mục", tienDo(TrangThaiPhieu.CHO_PHU_TUNG, 2, 1) == 50
                && tienDo(TrangThaiPhieu.CHO_PHU_TUNG, 0, 0) == 0);
        dung("Phiếu rỗng không hoàn thành được", !coTheHoanThanh(new ArrayList<>()));
        dung("Còn dòng chưa xong", !coTheHoanThanh(Arrays.asList(dong(TrangThaiTienDo.HOAN_THANH), dong(TrangThaiTienDo.DANG_SUA))));
        dung("Mọi dòng đã xong", coTheHoanThanh(Arrays.asList(dong(TrangThaiTienDo.HOAN_THANH))));
    }

    private static void kiemTraHoTro() {
        dung("Mật khẩu quá ngắn", DangNhapController.kiemTraMatKhauMoi("a", "12345", "12345") != null);
        dung("Mật khẩu không khớp", DangNhapController.kiemTraMatKhauMoi("a", "123456", "123457") != null);
        dung("Thiếu tài khoản", DangNhapController.kiemTraMatKhauMoi("", "123456", "123456") != null);
        dung("Mật khẩu có khoảng trắng", DangNhapController.kiemTraMatKhauMoi("a", "123 456", "123 456") != null);
        String bam = MatKhauUtil.bam("abc123");
        dung("Băm khớp", MatKhauUtil.kiemTra("abc123", bam));
        dung("Băm không chứa mật khẩu", !bam.contains("abc123"));
        dung("Băm sai mật khẩu", !MatKhauUtil.kiemTra("abc124", bam));
        dung("Mỗi lần băm khác muối", !bam.equals(MatKhauUtil.bam("abc123")));
        dung("Mật khẩu rõ còn sót không đăng nhập được", !MatKhauUtil.kiemTra("123456", "123456"));
        dung("Giá trị băm hỏng", !MatKhauUtil.kiemTra("a", "pbkdf2$x$y$z") && !MatKhauUtil.kiemTra("a", null));

        PhieuTiepNhanVaSuaChua chonSan = new PhieuTiepNhanVaSuaChua("PX");
        chonSan.setTrangThai(TrangThaiPhieu.CHO_KIEM_TRA);
        ChiTietSuaChua_DichVu sua = new ChiTietSuaChua_DichVu(chonSan, new DichVu("DV0002"), null, TrangThaiTienDo.CHO_SUA, 0);
        chonSan.setDanhSachDichVu(List.of(sua));
        dung("Có hạng mục chưa bắt đầu thì phiếu Chờ sửa",
                NghiepVuPhieu.trangThaiTheoTienDo(chonSan, false) == TrangThaiPhieu.CHO_KIEM_TRA
                && "Chờ sửa".equals(NghiepVuPhieu.trangThaiHienThiKTV(chonSan)));
        chonSan.setTrangThai(TrangThaiPhieu.DANG_SUA);
        dung("Phiếu từ luồng cũ chưa bắt đầu hạng mục hiển thị Chờ sửa",
                "Chờ sửa".equals(NghiepVuPhieu.trangThaiHienThiKTV(chonSan)));
        sua.setTrangThaiTienDo(TrangThaiTienDo.DANG_SUA);
        dung("Có hạng mục đã bắt đầu thì phiếu Đang sửa",
                NghiepVuPhieu.trangThaiTheoTienDo(chonSan, false) == TrangThaiPhieu.DANG_SUA);
        sua.setTrangThaiTienDo(TrangThaiTienDo.HOAN_THANH);
        dung("Chờ xuất kho ưu tiên hơn hoàn thành",
                NghiepVuPhieu.trangThaiTheoTienDo(chonSan, true) == TrangThaiPhieu.CHO_PHU_TUNG
                && NghiepVuPhieu.trangThaiTheoTienDo(chonSan, false) == TrangThaiPhieu.HOAN_THANH);
        loi("Tiếp nhận ở tương lai", () -> new PhieuTiepNhanVaSuaChua().setThoiGianTiepNhan(LocalDateTime.now().plusDays(1)));

        dung("VIN đúng", QLTiepNhanSuaChuaController.soVinHopLe("1HGCR2F83HA001234"));
        dung("VIN ngắn", !QLTiepNhanSuaChuaController.soVinHopLe("VINTEST"));
        dung("VIN có chữ O", !QLTiepNhanSuaChuaController.soVinHopLe("1HGCR2F83HO001234"));
        KhachHang kh = khachMau("0911000009");
        dat("Email và mã số thuế được để trống", () -> {
            kh.setEmail("");
            kh.setMaSoThue("");
        });
        dat("Mã số thuế đúng", () -> kh.setMaSoThue("0312456789"));
        loi("Mã số thuế sai", () -> kh.setMaSoThue("12"));
        dat("Ba loại khách hàng hợp lệ", () -> {
            for (LoaiKhachHang loai : LoaiKhachHang.values()) {
                kh.setLoaiKhachHang(loai);
            }
        });
        dung("Loại mặc định là Khách vãng lai", new KhachHang().getLoaiKhachHang() == LoaiKhachHang.KHACH_VANG_LAI);
        kiemTraXuatFile();

        dung("Mật khẩu hợp lệ", DangNhapController.kiemTraMatKhauMoi("a", "123456", "123456") == null);

        dung("Xu hướng tăng", "\u25B2 50%".equals(TrangChuQuanLyController.xuHuong(150, 100)));
        dung("Xu hướng giảm", "\u25BC 25%".equals(TrangChuQuanLyController.xuHuong(75, 100)));
        dung("Kỳ trước bằng 0", TrangChuQuanLyController.xuHuong(5, 0) == null);
        dung("Tên thứ", "Thứ Hai".equals(TrangChuQuanLyController.tenThu(LocalDate.of(2026, 11, 2))));
        List<LocalDate> ngay = TrangChuQuanLyController.cacNgay(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3));
        dung("Danh sách ngày mới đến cũ", ngay.size() == 3 && ngay.get(0).getDayOfMonth() == 3);

        dung("Giá trị tiền mặt có dấu chấm", QLKhuyenMaiController.docGiaTri("100.000", HinhThucKhuyenMai.TIEN_MAT) == 100000);
        dung("Phần trăm có dấu phẩy", QLKhuyenMaiController.docGiaTri("7,5", HinhThucKhuyenMai.PHAN_TRAM) == 7.5);
        loi("Phần trăm trên 100", () -> QLKhuyenMaiController.docGiaTri("101", HinhThucKhuyenMai.PHAN_TRAM));
        loi("Giá trị chữ", () -> QLKhuyenMaiController.docGiaTri("abc", HinhThucKhuyenMai.TIEN_MAT));
        loi("Tiền mặt có phần lẻ không bị đọc thành số lớn", () -> QLKhuyenMaiController.docGiaTri("150.5", HinhThucKhuyenMai.TIEN_MAT));
        dung("Số lượt trống là không giới hạn", QLKhuyenMaiController.docSoLuot(" ") == null);
        loi("Số lượt bằng 0", () -> QLKhuyenMaiController.docSoLuot("0"));
        loi("Ngày không tồn tại", () -> QLKhuyenMaiController.docNgay("31/02/2026", "Ngày"));

        loi("Email sai", () -> new KhachHang().setEmail("abc"));
        loi("Loại khách cũ", () -> new KhachHang().setLoaiKhachHang(LoaiKhachHang.fromDb("Doanh nghiệp")));
        loi("Ưu tiên lạ", () -> new PhieuTiepNhanVaSuaChua().setUuTien(MucUuTien.fromDb("Rất gấp")));
        loi("Phạm vi lạ", () -> new KhuyenMai().setPhamViApDung(PhamViKhuyenMai.fromDb("Tất cả")));
    }

    private static void kiemTraTiepNhanCsdl() throws Exception {
        PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
        DichVu dv = new DichVu("DV0001");
        dv.setTienCong(250000);

        // Khách và xe mới được tạo cùng phiếu.
        KhachHang kh = khachMau("0911000001");
        Xe xe = xeMau("59A-111.11");
        PhieuTiepNhanVaSuaChua p = phieuMau("59A-111.11");
        controller.NghiepVuPhieu.tiepNhan(kh, xe, p, Arrays.asList(dv));
        dung("Tạo khách, xe, phiếu cùng lúc", dao.findById(p.getMaPhieuTNSC()) != null
                && dao.findXeDayDu("59A-111.11") != null && dao.findKhachTheoSdt("0911000001") != null);
        dung("Có dòng dịch vụ", new ChiTietSuaChua_DichVu_Dao().findByPhieu(p.getMaPhieuTNSC()).size() == 1);
        dung("Lưu trường mới", dao.findById(p.getMaPhieuTNSC()).getUuTien() == MucUuTien.KHAN
                && "Ghế sạch".equals(dao.findById(p.getMaPhieuTNSC()).getDanhGiaNoiThat()));

        // SĐT trùng làm hỏng bước khách: không được để lại xe hay phiếu.
        KhachHang trung = khachMau("0911000001");
        Xe xe2 = xeMau("59A-222.22");
        PhieuTiepNhanVaSuaChua p2 = phieuMau("59A-222.22");
        boolean baoLoi = false;
        try {
            controller.NghiepVuPhieu.tiepNhan(trung, xe2, p2, Arrays.asList(dv));
        } catch (java.sql.SQLException ex) {
            baoLoi = true;
        }
        dung("Trùng SĐT báo lỗi", baoLoi);
        dung("Hoàn tác xe khi lỗi", dao.findXeDayDu("59A-222.22") == null);

        // Dịch vụ không tồn tại làm hỏng bước cuối: khách và xe vừa tạo phải bị hủy.
        KhachHang kh3 = khachMau("0911000003");
        Xe xe3 = xeMau("59A-333.33");
        PhieuTiepNhanVaSuaChua p3 = phieuMau("59A-333.33");
        try {
            controller.NghiepVuPhieu.tiepNhan(kh3, xe3, p3, Arrays.asList(new DichVu("KHONGCO")));
        } catch (java.sql.SQLException ex) {
            baoLoi = true;
        }
        dung("Hoàn tác khách khi lỗi bước cuối", dao.findKhachTheoSdt("0911000003") == null);
        dung("Hoàn tác xe khi lỗi bước cuối", dao.findXeDayDu("59A-333.33") == null);

        // Phiếu mới được tự phân công: DV0001 chỉ NV0005 và NV0006 làm được.
        NhanVien tuDong = dao.findById(p.getMaPhieuTNSC()).getNhanVienPhuTrach();
        dung("Phiếu mới được tự chọn KTV phụ trách có kỹ năng", tuDong != null
                && ("NV0005".equals(tuDong.getMaNV()) || "NV0006".equals(tuDong.getMaNV())));
        dung("Lưu phân công", dao.capNhatPhanCong(p.getMaPhieuTNSC(), "NV0005", "Kiểm tra lại")
                && dao.findById(p.getMaPhieuTNSC()).getNhanVienPhuTrach() != null
                && "NV0005".equals(dao.findById(p.getMaPhieuTNSC()).getNhanVienPhuTrach().getMaNV())
                && dao.findById(p.getMaPhieuTNSC()).getNhanVienPhuTrach().getHoTen() != null);
        dung("Phiếu khóa không lưu phân công", !dao.capNhatPhanCong("PTNSC00001", "NV0005", "x"));
        dao.PhieuYeuCauXuatKho_Dao yc = new dao.PhieuYeuCauXuatKho_Dao();
        dung("Bước phiếu đã có hóa đơn", controller.NghiepVuPhieu.buocTienTrinh(
                yc.kiemTraTonTaiHoaDonHopLe("PTNSC00001"), yc.coYeuCauXuatKho("PTNSC00001")) == 4);
        dung("Bước phiếu mới", controller.NghiepVuPhieu.buocTienTrinh(
                yc.kiemTraTonTaiHoaDonHopLe(p.getMaPhieuTNSC()), yc.coYeuCauXuatKho(p.getMaPhieuTNSC())) == 2);
        dao.huy(p.getMaPhieuTNSC(), "letan02");
    }

    private static void kiemTraXuatFile() {
        try {
            java.io.File xlsx = java.io.File.createTempFile("autora", ".xlsx");
            XuatFile.ghiXlsx(xlsx, new String[] {"Tên", "Số"}, Arrays.asList(new Object[] {"=SUM(A1) <&> đ", 5}, new Object[] {null, 2.5}));
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(xlsx)) {
                String sheet = new java.util.Scanner(zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")), "UTF-8").useDelimiter("\\A").next();
                dung("Excel thoát ký tự và không tạo công thức", sheet.contains("=SUM(A1) &lt;&amp;&gt; đ") && !sheet.contains("<f>"));
                dung("Excel giữ số", sheet.contains("<v>5</v>"));
            }
            System.out.println("XLSX " + xlsx.getAbsolutePath());

            java.io.File pdf = java.io.File.createTempFile("autora", ".pdf");
            PhieuTiepNhanVaSuaChua p = phieuMau("59A-111.11");
            p.setMaPhieuTNSC("PTNSC00009");
            Xe xePdf = new Xe("59A-111.11");
            xePdf.setKhachHang(khachMau("0911000009"));
            p.setXe(xePdf);
            ChiTietSuaChua_DichVu d = dong(TrangThaiTienDo.CHO_SUA);
            d.setTienCongThucTe(150000);
            d.setDichVu(new DichVu("DV0001"));
            PdfExporter.xuatPhieuSuaChua(pdf, p, Arrays.asList(d));
            String chu = com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(new com.itextpdf.text.pdf.PdfReader(pdf.getAbsolutePath()), 1);
            dung("PDF có tiếng Việt và mã phiếu", chu.contains("PTNSC00009") && chu.contains("Nguyễn Văn Thử"));
            dung("PDF có tổng tiền công", chu.contains("150.000"));
            System.out.println("PDF " + pdf.getAbsolutePath());
        } catch (Exception ex) {
            dung("Xuất file: " + ex, false);
        }
    }

    /** Phiếu không chọn dịch vụ: KTV kiểm tra, thêm việc cần sửa, rồi mới sang Đang sửa. */
    private static void kiemTraBuocKiemTraCsdl() throws Exception {
        PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
        ChiTietSuaChua_DichVu_Dao chiTietDao = new ChiTietSuaChua_DichVu_Dao();
        PhieuTiepNhanVaSuaChua p = phieuMau("59A-555.55");
        controller.NghiepVuPhieu.tiepNhan(khachMau("0911000555"), xeMau("59A-555.55"), p, new ArrayList<>());
        String ma = p.getMaPhieuTNSC();
        List<ChiTietSuaChua_DichVu> ds = chiTietDao.findByPhieu(ma);
        dung("Không chọn dịch vụ thì phiếu có bước Kiểm tra tổng quát đã giao thợ, 0đ", ds.size() == 1
                && DichVu.MA_KIEM_TRA_TONG_QUAT.equals(ds.get(0).getDichVu().getMaDichVu())
                && ds.get(0).getKyThuatVien() != null && ds.get(0).getTienCongThucTe() == 0);
        PhieuTiepNhanVaSuaChua doc = dao.findById(ma);
        doc.setDanhSachDichVu(ds);
        dung("KTV thấy Chờ kiểm tra", "Chờ kiểm tra".equals(controller.NghiepVuPhieu.trangThaiHienThiKTV(doc)));

        String tho = ds.get(0).getKyThuatVien().getMaNV();
        String khac = "NV0005".equals(tho) ? "NV0006" : "NV0005";
        DichVu thayDau = new dao.DichVu_Dao().findById("DV0002");
        dung("Phiếu kiểm tra nằm đúng bộ lọc trước khi bắt đầu",
                controller.NghiepVuPhieu.timPhieuDuocGiao(tho, ma, "Chờ kiểm tra").size() == 1
                && controller.NghiepVuPhieu.timPhieuDuocGiao(tho, ma, "Chờ sửa").isEmpty());
        boolean chanNguoiKhac = false;
        try {
            controller.NghiepVuPhieu.capNhatKiemTra(ma, TrangThaiTienDo.CHO_SUA, khac, "ktv02");
        } catch (IllegalArgumentException ex) {
            chanNguoiKhac = true;
        }
        dung("KTV khác không bắt đầu được bước kiểm tra", chanNguoiKhac);
        dung("Bắt đầu kiểm tra đúng một lần",
                controller.NghiepVuPhieu.capNhatKiemTra(ma, TrangThaiTienDo.CHO_SUA, tho, "ktv01")
                && !controller.NghiepVuPhieu.capNhatKiemTra(ma, TrangThaiTienDo.CHO_SUA, tho, "ktv01"));
        List<PhieuTiepNhanVaSuaChua> dangKiemTra = controller.NghiepVuPhieu.timPhieuDuocGiao(tho, ma, "Đang kiểm tra");
        dung("Phiếu đang kiểm tra rời tab chờ kiểm tra", dangKiemTra.size() == 1
                && controller.NghiepVuPhieu.timPhieuDuocGiao(tho, ma, "Chờ kiểm tra").isEmpty());
        doc.setDanhSachDichVu(chiTietDao.findByPhieu(ma));
        boolean chan = false;
        try {
            controller.NghiepVuPhieu.themHangMucSauKiemTra(doc, Arrays.asList(thayDau), khac, "ktv02");
        } catch (IllegalArgumentException ex) {
            chan = true;
        }
        dung("KTV khác không thêm được hạng mục", chan && chiTietDao.findByPhieu(ma).size() == 1);

        LocalDateTime duKienCu = dao.findById(ma).getThoiGianDuKien();
        controller.NghiepVuPhieu.themHangMucSauKiemTra(doc, Arrays.asList(thayDau), tho, "ktv01");
        ds = chiTietDao.findByPhieu(ma);
        ChiTietSuaChua_DichVu moi = ds.size() == 2 ? ds.get(1) : null;
        dung("Thợ kiểm tra thêm được hạng mục, tự giao thợ và lấy tiền công danh mục", moi != null
                && "DV0002".equals(moi.getDichVu().getMaDichVu()) && moi.getKyThuatVien() != null
                && moi.getTienCongThucTe() == 150000 && moi.getTrangThaiTienDo() == TrangThaiTienDo.CHO_SUA);
        dung("Không xóa được bước kiểm tra", !chiTietDao.delete(ma, DichVu.MA_KIEM_TRA_TONG_QUAT, NghiepVuPhieu::trangThaiTheoTienDo));
        for (TrangThaiTienDo som : Arrays.asList(TrangThaiTienDo.DANG_SUA, TrangThaiTienDo.HOAN_THANH)) {
            boolean biChan = false;
            try {
                controller.NghiepVuPhieu.capNhatHangMuc(ma, "DV0002", som, "ktv01");
            } catch (IllegalArgumentException ex) {
                biChan = true;
            }
            dung("Không sửa trước khi kiểm tra xong: " + som, biChan
                    && chiTietDao.findByPhieu(ma).get(1).getTrangThaiTienDo() == TrangThaiTienDo.CHO_SUA
                    && dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_KIEM_TRA);
        }
        LocalDateTime duKienMoi = dao.findById(ma).getThoiGianDuKien();
        dung("Giờ dự kiến không sớm hơn trước", duKienMoi != null && !duKienMoi.isBefore(duKienCu));
        dung("Thêm hạng mục có nhật ký", tonTaiNhatKy("Thêm hạng mục sau kiểm tra", ma, null, "DV0002", "ktv01"));

        dao.PhieuYeuCauXuatKho_Dao ycDao = new dao.PhieuYeuCauXuatKho_Dao();
        dao.BaoGiaSuaChua_Dao bgDao = new dao.BaoGiaSuaChua_Dao();
        String maYC = ycDao.nextId();
        var phieuYC = new entity.PhieuYeuCauXuatKho(maYC, LocalDateTime.now(), null, TrangThaiYeuCauXuat.CHO_XUAT,
                new PhieuTiepNhanVaSuaChua(ma), new NhanVien(tho), null);
        var ptDao = new dao.PhuTung_Dao();
        var dongYC = List.of(new entity.ChiTietYeuCauXuatKho(phieuYC, ptDao.findById("SKU_FLT01"), 1));
        bgDao.luuPhuTungDuKien(ma, "SKU_FLT01", 1, tho, "ktv01");
        bgDao.luuPhuTungDuKien(ma, "SKU_BRK01", 1, tho, "ktv01");
        bgDao.luuPhuTungDuKien(ma, "SKU_OIL01", 1, tho, "ktv01");
        kiemTraNutDeXuatCuaChu(ma, true);
        bgDao.luuPhuTungDuKien(ma, "SKU_SPK01", 1, "NV0001", "NV0001");
        dung("Chủ cửa hàng đề xuất được khi KTV khác đang kiểm tra",
                bgDao.docNhap(ma).stream().anyMatch(d -> d.phuTung() && "SKU_SPK01".equals(d.ma()) && d.soLuong() == 1)
                && tonTaiNhatKy("Sửa phụ tùng dự kiến", ma, null, "SKU_SPK01: 1", "NV0001"));
        thuLoi("Lễ tân không có quyền đề xuất phụ tùng", () ->
                bgDao.luuPhuTungDuKien(ma, "SKU_SPK01", 1, "NV0002", "NV0002"));
        thuLoi("Không được đề xuất phụ tùng khi thiếu người được giao", () ->
                bgDao.luuPhuTungDuKien(ma, "SKU_SPK01", 1, null, "NV0002"));
        dung("Đề xuất phụ tùng lúc kiểm tra không xuất kho", !ycDao.coYeuCauXuatKho(ma));
        thuLoi("Chưa chốt không tạo yêu cầu xuất kho", () -> ycDao.insertWithDetails(phieuYC, dongYC, "ktv01"));
        thuLoi("Chưa kiểm tra xong không trình khách", () -> trinhBaoGia(ma, bgDao));
        dung("Kết thúc kiểm tra đúng một lần và lưu kết quả",
                NghiepVuPhieu.capNhatKiemTra(ma, TrangThaiTienDo.DANG_SUA, tho, "ktv01", "Thay lọc dầu")
                && !NghiepVuPhieu.capNhatKiemTra(ma, TrangThaiTienDo.DANG_SUA, tho, "ktv01")
                && "Thay lọc dầu".equals(dao.findById(ma).getGhiChuKyThuat()));
        dung("Kiểm tra xong chuyển chờ báo giá", dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_BAO_GIA);
        kiemTraNutDeXuatCuaChu(ma, true);
        bgDao.luuPhuTungDuKien(ma, "SKU_SPK01", 2, "NV0001", "NV0001");
        dung("Chủ cửa hàng sửa được đề xuất sau khi kiểm tra xong",
                bgDao.docNhap(ma).stream().anyMatch(d -> d.phuTung() && "SKU_SPK01".equals(d.ma()) && d.soLuong() == 2));
        bgDao.luuPhuTungDuKien(ma, "SKU_SPK01", 0, "NV0001", "NV0001");
        String nguoiSua = chiTietDao.findByPhieu(ma).get(1).getKyThuatVien().getMaNV();
        thuLoi("Kiểm tra xong nhưng khách chưa chốt không được bắt đầu sửa", () -> NghiepVuPhieu.capNhatHangMuc(ma,
                "DV0002", TrangThaiTienDo.DANG_SUA, TrangThaiTienDo.CHO_SUA, nguoiSua, "ktv01"));

        dung("Lễ tân bổ sung dịch vụ khi lập báo giá",
                chiTietDao.insert(dongMoi(ma, "DV0003"), NghiepVuPhieu::trangThaiTheoTienDo));
        bgDao.boPhuTungBaoGia(ma, "SKU_OIL01", null, "NV0002", "NV0002");
        dung("Bỏ một phụ tùng trong bản nháp, giữ phụ tùng còn lại",
                bgDao.docNhap(ma).stream().filter(entity.BaoGiaSuaChua.Dong::phuTung)
                        .map(entity.BaoGiaSuaChua.Dong::ma).toList().equals(List.of("SKU_BRK01", "SKU_FLT01")));
        int banCu = trinhBaoGia(ma, bgDao);
        thuLoi("Bản xem trước mở song song không được ghi đè báo giá đã trình", () -> trinhBaoGia(ma, bgDao));
        dung("Trình lại bị chặn thì giữ nguyên phiên bản đang chờ", bgDao.timMoiNhat(ma).phienBan() == banCu);
        dung("Lưu phân công không đổi hạng mục thì giữ hiệu lực báo giá",
                chiTietDao.luuPhanCong(ma, chiTietDao.findByPhieu(ma), tho, "Thay lọc dầu", "NV0002")
                && bgDao.timMoiNhat(ma).trangThai() == entity.BaoGiaSuaChua.TrangThai.CHO_XAC_NHAN);
        dung("Báo giá đã trình còn chờ khách", dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_KHACH_XAC_NHAN);
        thuLoi("Bản đã trình vẫn chưa cho KTV sửa", () -> NghiepVuPhieu.capNhatHangMuc(ma, "DV0002",
                TrangThaiTienDo.DANG_SUA, TrangThaiTienDo.CHO_SUA, nguoiSua, "ktv01"));
        thuLoi("Bản nháp cũ không bỏ phụ tùng khỏi bản đã trình", () ->
                bgDao.boPhuTungBaoGia(ma, "SKU_BRK01", null, "NV0002", "NV0002"));
        bgDao.boPhuTungBaoGia(ma, "SKU_BRK01", banCu, "NV0002", "NV0002");
        dung("Bỏ phụ tùng khiến bản đã trình hết hiệu lực và giữ dòng trong lịch sử",
                dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_BAO_GIA
                && bgDao.timMoiNhat(ma).trangThai() == entity.BaoGiaSuaChua.TrangThai.HET_HIEU_LUC
                && bgDao.timMoiNhat(ma).dong().stream().anyMatch(d -> "SKU_BRK01".equals(d.ma()))
                && bgDao.docNhap(ma).stream().noneMatch(d -> "SKU_BRK01".equals(d.ma())));
        dung("Lễ tân bỏ dịch vụ khách không chọn", chiTietDao.delete(ma, "DV0003", NghiepVuPhieu::trangThaiTheoTienDo));
        var phanCong = chiTietDao.findByPhieu(ma);
        String nguoiSuaMoi = "NV0005".equals(nguoiSua) ? "NV0006" : "NV0005";
        phanCong.get(1).setKyThuatVien(new NhanVien(nguoiSuaMoi));
        phanCong.get(1).setTienCongThucTe(1);
        dung("Đổi thợ trước chốt nhưng không đổi tiền công",
                chiTietDao.luuPhanCong(ma, phanCong, nguoiSuaMoi, "Thay lọc dầu", "NV0002")
                && chiTietDao.findByPhieu(ma).get(1).getTienCongThucTe() == 150000);
        thuLoi("Cửa sổ cũ không chốt được báo giá đã thay phân công", () ->
                bgDao.ghiNhanPhanHoi(ma, banCu, true, "NV0002", "NV0002", ""));
        int banMoi = trinhBaoGia(ma, bgDao);
        dung("Phiên bản mới dùng thợ khách chọn", banMoi > banCu && bgDao.timMoiNhat(ma).dong().stream()
                .anyMatch(d -> "DV0002".equals(d.ma()) && nguoiSuaMoi.equals(d.maTho())));
        thuLoi("KTV không có quyền chốt báo giá", () ->
                bgDao.ghiNhanPhanHoi(ma, banMoi, true, nguoiSuaMoi, "ktv01", ""));
        int tonTruoc = ptDao.findById("SKU_FLT01").getSoLuongTon();
        bgDao.ghiNhanPhanHoi(ma, banMoi, true, "NV0002", "NV0002", "Khách đồng ý tại quầy");
        var chot = bgDao.timDaChot(ma);
        dung("Báo giá ghi nhận lễ tân, thời điểm và tổng tiền",
                "NV0002".equals(chot.maNVXacNhan()) && chot.ngayXacNhan() != null
                && chot.tongTien() == 324000 && dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_PHU_TUNG);
        var dsYc = ycDao.searchYeuCauThongMinh(ma, TrangThaiYeuCauXuat.CHO_XUAT);
        dung("Chốt tạo đúng một yêu cầu kho gắn phiên bản đã chốt",
                dsYc.size() == 1 && Integer.valueOf(banMoi).equals(dsYc.get(0).getPhienBanBaoGia()));
        String maTuDongBanDau = dsYc.get(0).getMaPhieuYC();
        var dongTuDong = ycDao.getChiTietByMaPhieuYC(maTuDongBanDau);
        dung("Chỉ gửi SKU và số lượng khách chốt, chưa trừ tồn",
                dongTuDong.size() == 1 && "SKU_FLT01".equals(dongTuDong.get(0).getPhuTung().getMaSKU())
                && dongTuDong.get(0).getSoLuong() == 1 && ptDao.findById("SKU_FLT01").getSoLuongTon() == tonTruoc);
        var tomTatKho = ycDao.tomTatTheoPhieuSuaChua(ma);
        dung("Màn KTV nhận đúng yêu cầu và số lượng của phiếu",
                tomTatKho.size() == 1 && maTuDongBanDau.equals(tomTatKho.get(0).ma())
                && tomTatKho.get(0).phuTung().equals(dongTuDong.get(0).getPhuTung().getTenPhuTung() + " x1"));
        thuLoi("Chốt lần hai bị chặn", () -> bgDao.ghiNhanPhanHoi(ma, banMoi, true, "NV0002", "NV0002", ""));
        dung("Đối soát không gửi lại phiếu đang chờ xuất", ycDao.doiSoatBaoGia(ma, "NV0004") == null);

        // Mô phỏng báo giá chốt bằng bản cũ: trạng thái Chờ sửa và chưa từng gửi yêu cầu kho.
        try (var c = connection.ConnectDB.getConnection();
                var xoaDong = c.prepareStatement("DELETE FROM ChiTietYeuCauXuatKho WHERE maPhieuYC = ?");
                var xoaPhieu = c.prepareStatement("DELETE FROM PhieuYeuCauXuatKho WHERE maPhieuYC = ?");
                var doiTrangThai = c.prepareStatement("UPDATE PhieuTiepNhanVaSuaChua SET trangThai = N'Chờ sửa' WHERE maPhieuTNSC = ?")) {
            xoaDong.setString(1, maTuDongBanDau);
            xoaDong.executeUpdate();
            xoaPhieu.setString(1, maTuDongBanDau);
            xoaPhieu.executeUpdate();
            doiTrangThai.setString(1, ma);
            doiTrangThai.executeUpdate();
        }
        kiemTraHienThiChoKho(ma, nguoiSuaMoi, true);
        dung("Bộ lọc KTV dùng trạng thái thực khi dữ liệu cũ chưa đối soát",
                NghiepVuPhieu.timPhieuDuocGiao(nguoiSuaMoi, ma, "Chờ sửa").isEmpty()
                && NghiepVuPhieu.timPhieuDuocGiao(nguoiSuaMoi, ma, "Chờ phụ tùng").size() == 1);
        dung("Phục hồi đúng một yêu cầu thiếu, chạy lại không sinh thêm",
                ycDao.khoiPhucYeuCauChuaTao(ma) == 1 && ycDao.khoiPhucYeuCauChuaTao(ma) == 0
                && ptDao.findById("SKU_FLT01").getSoLuongTon() == tonTruoc);
        String maTuDong = ycDao.searchYeuCauThongMinh(ma, TrangThaiYeuCauXuat.CHO_XUAT).get(0).getMaPhieuYC();
        dung("Chốt xong không đổi phân công, thêm dịch vụ hoặc hủy phiếu",
                !chiTietDao.luuPhanCong(ma, phanCong, nguoiSuaMoi, "", "NV0001")
                && !chiTietDao.insert(dongMoi(ma, "DV0003"), NghiepVuPhieu::trangThaiTheoTienDo)
                && !dao.huy(ma, "NV0001"));
        thuLoi("Chốt xong không được bỏ phụ tùng", () ->
                bgDao.boPhuTungBaoGia(ma, "SKU_FLT01", banMoi, "NV0002", "NV0002"));
        kiemTraNutDeXuatCuaChu(ma, false);
        thuLoi("Chủ cửa hàng không sửa đề xuất sau khi chốt báo giá", () ->
                bgDao.luuPhuTungDuKien(ma, "SKU_FLT01", 2, "NV0001", "NV0001"));
        thuLoi("Chốt nhưng kho chưa xuất thì KTV không được bắt đầu", () ->
                NghiepVuPhieu.capNhatHangMuc(ma, "DV0002", TrangThaiTienDo.DANG_SUA, TrangThaiTienDo.CHO_SUA,
                        nguoiSuaMoi, "ktv01"));
        thuLoi("KTV không lập thêm yêu cầu cho phiếu đã chốt", () -> ycDao.insertWithDetails(phieuYC, dongYC, "ktv01"));
        dung("Kho từ chối thì phiếu vẫn chờ phụ tùng và lưu lý do",
                NghiepVuKho.tuChoiYeuCau(maTuDong, "NV0004", "NV0004", "Chờ nhập hàng")
                && dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_PHU_TUNG
                && "Chờ nhập hàng".equals(ycDao.searchYeuCauThongMinh(ma, TrangThaiYeuCauXuat.TU_CHOI).get(0).getLyDoTuChoi()));
        dung("Không tự gửi lại khi thủ kho đã từ chối", ycDao.khoiPhucYeuCauChuaTao(ma) == 0);
        String maGuiLai = ycDao.doiSoatBaoGia(ma, "NV0004");
        var dongGuiLai = ycDao.getChiTietByMaPhieuYC(maGuiLai);
        dung("Kho có thể gửi lại đúng số lượng còn thiếu",
                maGuiLai != null && !maGuiLai.equals(maTuDong) && dongGuiLai.get(0).getSoLuong() == 1
                && ycDao.doiSoatBaoGia(ma, "NV0004") == null);
        dongGuiLai.get(0).getPhuTung().setGiaBanLe(999000);
        dung("Xuất kho áp giá đã chốt",
                NghiepVuKho.duyetXuatKho(maGuiLai, ma, "NV0004", dongGuiLai, "kho01")
                && new dao.HoaDon_Dao().findPhuTung(ma).get(0).getGiaBanThucTe() == 150000
                && ptDao.findById("SKU_FLT01").getSoLuongTon() == tonTruoc - 1
                && dao.findById(ma).getTrangThai() == TrangThaiPhieu.CHO_SUA
                && ycDao.doiSoatBaoGia(ma, "NV0004") == null);
        kiemTraHienThiChoKho(ma, nguoiSuaMoi, false);
        dung("Xuất đủ thì KTV được bắt đầu và kết thúc sửa",
                NghiepVuPhieu.capNhatHangMuc(ma, "DV0002", TrangThaiTienDo.DANG_SUA, TrangThaiTienDo.CHO_SUA,
                        nguoiSuaMoi, "ktv01")
                && NghiepVuPhieu.capNhatHangMuc(ma, "DV0002", TrangThaiTienDo.HOAN_THANH, TrangThaiTienDo.DANG_SUA,
                        nguoiSuaMoi, "ktv01") && dao.findById(ma).getTrangThai() == TrangThaiPhieu.HOAN_THANH);
        String maHD = controller.NghiepVuHoaDon.lapHoaDon(ma, null, "VAT10",
                HinhThucThanhToan.CHUYEN_KHOAN, null, "NV0002");
        dung("Hóa đơn giữ số tiền và thuế của báo giá", new dao.HoaDon_Dao().findById(maHD).getTongThanhToan() == chot.tongTien()
                && new dao.HoaDon_Dao().findById(maHD).getThue().getThueSuat() == 8);

        var danhMuc = new dao.DichVu_Dao();
        PhieuTiepNhanVaSuaChua phieuKetHop = phieuMau("59A-555.55");
        NghiepVuPhieu.tiepNhan(null, null, phieuKetHop,
                List.of(danhMuc.findById("DV0000"), danhMuc.findById("DV0002")));
        String maKetHop = phieuKetHop.getMaPhieuTNSC();
        var dsKetHop = chiTietDao.findByPhieu(maKetHop);
        dung("Chọn cùng kiểm tra tổng quát và dịch vụ", dsKetHop.size() == 2 && phieuKetHop.getTrangThai() == TrangThaiPhieu.CHO_KIEM_TRA);
        String thoKiemTra = dsKetHop.get(0).getKyThuatVien().getMaNV();
        NghiepVuPhieu.capNhatKiemTra(maKetHop, TrangThaiTienDo.CHO_SUA, thoKiemTra, "ktv01");
        NghiepVuPhieu.capNhatKiemTra(maKetHop, TrangThaiTienDo.DANG_SUA, thoKiemTra, "ktv01");
        int banKetHop = trinhBaoGia(maKetHop, bgDao);
        bgDao.ghiNhanPhanHoi(maKetHop, banKetHop, false, "NV0002", "NV0002", "Khách chỉ kiểm tra");
        var banGiaoDao = new dao.PhieuBanGiao_Dao();
        dung("Khách từ chối sửa được bàn giao miễn phí, giữ lịch sử bản đã trình",
                NghiepVuPhieu.duDieuKienBanGiao(banGiaoDao.findChiTiet(maKetHop))
                && banGiaoDao.xacNhan(maKetHop, "NV0002", "Khách")
                && bgDao.timMoiNhat(maKetHop).dong().size() == 2);

        PhieuTiepNhanVaSuaChua phieuCoDichVu = phieuMau("59A-555.55");
        NghiepVuPhieu.tiepNhan(null, null, phieuCoDichVu, List.of(danhMuc.findById("DV0002")));
        String maCoDichVu = phieuCoDichVu.getMaPhieuTNSC();
        String ktvCoDichVu = chiTietDao.findByPhieu(maCoDichVu).get(0).getKyThuatVien().getMaNV();
        bgDao.luuPhuTungDuKien(maCoDichVu, "SKU_FLT01", 1, ktvCoDichVu, ktvCoDichVu);
        dung("Phiếu không qua kiểm tra vẫn nhận đề xuất từ KTV khi đang chờ báo giá",
                bgDao.docNhap(maCoDichVu).stream().anyMatch(d -> "SKU_FLT01".equals(d.ma()))
                && !ycDao.coYeuCauXuatKho(maCoDichVu));
        trinhBaoGia(maCoDichVu, bgDao);
        thuLoi("KTV không đổi đề xuất của phiếu không qua kiểm tra khi báo giá đã trình", () ->
                bgDao.luuPhuTungDuKien(maCoDichVu, "SKU_FLT01", 2, ktvCoDichVu, ktvCoDichVu));

        PhieuTiepNhanVaSuaChua phieuKhongPhuTung = phieuMau("59A-555.55");
        NghiepVuPhieu.tiepNhan(null, null, phieuKhongPhuTung, List.of(danhMuc.findById("DV0002")));
        String maKhongPhuTung = phieuKhongPhuTung.getMaPhieuTNSC();
        int banKhongPhuTung = trinhBaoGia(maKhongPhuTung, bgDao);
        bgDao.ghiNhanPhanHoi(maKhongPhuTung, banKhongPhuTung, true, "NV0002", "NV0002", "");
        dung("Chốt báo giá không phụ tùng thì chờ sửa và không gửi kho",
                dao.findById(maKhongPhuTung).getTrangThai() == TrangThaiPhieu.CHO_SUA
                && !ycDao.coYeuCauXuatKho(maKhongPhuTung));
    }

    private static void kiemTraNutDeXuatCuaChu(String maPhieu, boolean duocDeXuat) throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            PhienDangNhap phienCu = PhienDangNhap.getHienTai();
            PhienDangNhap.batDau(new PhienDangNhap("NV0001", "NV0001", "Chủ cửa hàng", VaiTro.CHU_CUA_HANG));
            try {
                var view = new gui.QLTienDoSuaChua();
                var controller = new controller.QLTienDoSuaChuaController(view);
                controller.chonPhieuVaMoManHinh(maPhieu, false);
                var nut = view.getBtnMoYeuCauPhuTung();
                String nhan = duocDeXuat ? "Đề xuất phụ tùng" : "Xem yêu cầu xuất kho";
                dung("Chủ cửa hàng thấy nút " + nhan + " được bật", nut.isEnabled() && nhan.equals(nut.getText()));
            } finally {
                PhienDangNhap.batDau(phienCu);
            }
        });
    }

    private static void kiemTraHienThiChoKho(String maPhieu, String maKtv, boolean choKho) throws Exception {
        String nhan = choKho ? "Chờ phụ tùng" : "Chờ sửa";
        var phieu = new dao.PhieuBanGiao_Dao().findChiTiet(maPhieu);
        if (choKho) {
            // Dữ liệu cũ có thể đã đánh dấu tất cả hạng mục xong dù kho còn thiếu.
            phieu.setSoHangMucHoanThanh(phieu.getTongSoHangMuc());
        }
        var thanhDong = controller.TrangChuLeTanController.class.getDeclaredMethod("thanhDong", List.class);
        thanhDong.setAccessible(true);
        List<?> cacDong = (List<?>) thanhDong.invoke(null, List.of(phieu));
        dung("Trang chủ lễ tân hiển thị " + nhan, nhan.equals(((Object[]) cacDong.get(0))[4]));

        javax.swing.SwingUtilities.invokeAndWait(() -> {
            PhienDangNhap phienCu = PhienDangNhap.getHienTai();
            PhienDangNhap.batDau(new PhienDangNhap(maKtv, maKtv, "Kỹ thuật viên", VaiTro.KY_THUAT_VIEN));
            try {
                var view = new gui.QLTienDoSuaChua();
                var controller = new controller.QLTienDoSuaChuaController(view);
                controller.loadDanhSachPhieu(maPhieu);
                view.getTblHangMuc().setRowSelectionInterval(0, 0);
                dung("Màn KTV hiển thị " + nhan, ("\u25CF " + nhan).equals(view.getBadgeTrangThaiPhieu().getText()));
                dung("Hạng mục chưa làm vẫn hiển thị Chờ sửa, kể cả khi cả phiếu chờ kho",
                        view.getModelHangMuc().getValueAt(0, 3) == TrangThaiTienDo.CHO_SUA);
                dung(choKho ? "KTV chưa thể bắt đầu khi kho còn thiếu" : "KTV được cập nhật sau khi kho xuất đủ",
                        view.getBtnCapNhatHangMuc().isVisible() == !choKho
                        && view.getBtnCapNhatHangMuc().isEnabled() == !choKho);
            } finally {
                PhienDangNhap.batDau(phienCu);
            }
        });
    }

    private static void kiemTraSwingBaoGia() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            var tiepNhan = new gui.QLTiepNhanSuaChua();
            new QLTiepNhanSuaChuaController(tiepNhan, null);
            var lst = tiepNhan.getLstDichVu();
            int kiemTra = -1;
            int thayDau = -1;
            for (int i = 0; i < lst.getModel().getSize(); i++) {
                DichVu dv = lst.getModel().getElementAt(i);
                if ("DV0000".equals(dv.getMaDichVu())) kiemTra = i;
                if ("DV0002".equals(dv.getMaDichVu())) thayDau = i;
            }
            dung("Màn tiếp nhận cho chọn hai dịch vụ cùng lúc", kiemTra >= 0 && thayDau >= 0);
            if (kiemTra >= 0 && thayDau >= 0) {
                lst.setSelectedIndices(new int[]{kiemTra, thayDau});
                dung("Danh sách giữ lựa chọn kiểm tra và thay dầu", lst.getSelectedValuesList().size() == 2);
            }

            var phieu = new gui.ChiTietPhieuSuaChua();
            var thueBaoGia = phieu.getCboThueBaoGia();
            var khuyenMaiBaoGia = phieu.getCboKhuyenMaiBaoGia();
            thueBaoGia.addItem(new Thue("VAT08", "Thuế giá trị gia tăng 8%", 8));
            khuyenMaiBaoGia.addItem(null);
            var nhanKhuyenMai = khuyenMaiBaoGia.getRenderer().getListCellRendererComponent(
                    new javax.swing.JList<KhuyenMai>(), null, -1, false, false);
            dung("Ô thuế và khuyến mãi vẫn đủ rộng khi dữ liệu được nạp sau lúc tạo giao diện",
                    thueBaoGia.getPreferredSize().width >= 200 && khuyenMaiBaoGia.getPreferredSize().width >= 200);
            dung("Ô khuyến mãi hiển thị Không áp dụng khi chưa chọn chương trình",
                    nhanKhuyenMai instanceof javax.swing.JLabel nhan && "Không áp dụng".equals(nhan.getText()));
            phieu.getTableModel().addRow(new Object[]{1, "Thay dầu", new NhanVien("NV0005"), TrangThaiTienDo.CHO_SUA, "150.000"});
            dung("Màn chi tiết chỉ cho sửa thợ, không sửa tiền công",
                    phieu.getTblChiTiet().isCellEditable(0, gui.ChiTietPhieuSuaChua.COT_THO)
                    && !phieu.getTblChiTiet().isCellEditable(0, gui.ChiTietPhieuSuaChua.COT_TIEN_CONG));
            phieu.setKhoa(true, true);
            dung("Màn chi tiết khóa cả thợ và các nút chỉnh sửa sau chốt",
                    !phieu.getTblChiTiet().isCellEditable(0, gui.ChiTietPhieuSuaChua.COT_THO)
                    && !phieu.getBtnThemDichVu().isEnabled() && !phieu.getBtnLuuPhanCong().isEnabled());
            var dong = List.of(
                    new entity.BaoGiaSuaChua.Dong(false, "DV0002", "Thay dầu", "NV0005", "KTV", 1, 150000),
                    new entity.BaoGiaSuaChua.Dong(true, "SKU_FLT01", "Lọc dầu", null, null, 1, 150000));
            phieu.hienPhuTungBaoGia(dong, true, false, true, true);
            dung("Màn chi tiết có bảng phụ tùng riêng và nút bỏ khi báo giá còn mở",
                    phieu.getTblPhuTung().getRowCount() == 1 && phieu.getBtnBoPhuTung().isVisible());
            phieu.hienPhuTungBaoGia(dong, true, true, false, true);
            dung("Bảng phụ tùng đã chốt vẫn xem được và nút bỏ bị ẩn",
                    phieu.getTblPhuTung().getRowCount() == 1 && !phieu.getBtnBoPhuTung().isVisible());
        });
    }

    private static int trinhBaoGia(String ma, dao.BaoGiaSuaChua_Dao dao) throws Exception {
        Thue thue = new Thue("VAT08", "VAT 8%", 8);
        return dao.trinhKhach(ma, dao.docNhap(ma), "NV0002", "NV0002", ds ->
                controller.NghiepVuHoaDon.tinhHoaDon(new PhieuTiepNhanVaSuaChua(ma), null, thue,
                        HinhThucThanhToan.TIEN_MAT,
                        ds.stream().filter(d -> !d.phuTung()).mapToDouble(entity.BaoGiaSuaChua.Dong::donGia).sum(),
                        ds.stream().filter(entity.BaoGiaSuaChua.Dong::phuTung)
                                .mapToDouble(d -> d.soLuong() * d.donGia()).sum()));
    }

    @FunctionalInterface
    private interface ThaoTacCsdl {
        void chay() throws Exception;
    }

    private static void thuLoi(String ten, ThaoTacCsdl thaoTac) throws Exception {
        try {
            thaoTac.chay();
            dung(ten, false);
        } catch (IllegalArgumentException | java.sql.SQLException ex) {
            dung(ten, true);
        }
    }

    private static boolean tonTaiNhatKy(String hanhDong, String doiTuong, String cu, String moi, String nguoi) throws Exception {
        for (entity.NhatKyHoatDong r : new dao.NhatKy_Dao().search(doiTuong)) {
            if (hanhDong.equals(r.getHanhDong()) && doiTuong.equals(r.getDoiTuong()) && java.util.Objects.equals(cu, r.getGiaTriCu())
                    && java.util.Objects.equals(moi, r.getGiaTriMoi()) && nguoi.equals(r.getTenDangNhap())) {
                return true;
            }
        }
        return false;
    }

    private static ChiTietSuaChua_DichVu dongMoi(String ma, String maDichVu) {
        ChiTietSuaChua_DichVu d = dong(TrangThaiTienDo.CHO_SUA);
        d.setPhieu(new PhieuTiepNhanVaSuaChua(ma));
        d.setDichVu(new DichVu(maDichVu));
        return d;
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

    private static PhieuTiepNhanVaSuaChua phieuMau(String bienSo) {
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua();
        p.setXe(new Xe(bienSo));
        p.setNhanVienLap(new NhanVien("NV0003"));
        p.setYeuCauBanDau("Kiểm tra");
        p.setSoKm(100);
        p.setMucNhienLieu(50);
        p.setThoiGianTiepNhan(LocalDateTime.now());
        p.setTrangThai(TrangThaiPhieu.CHO_KIEM_TRA);
        p.setUuTien(MucUuTien.KHAN);
        p.setDanhGiaNoiThat("Ghế sạch");
        return p;
    }

    private static void kiemTraDatLaiMatKhauCsdl() throws Exception {
        DangNhap_Dao dao = new DangNhap_Dao();
        dung("Đặt lại mật khẩu", dao.datLaiMatKhau("NV0006", "MatKhauMoi", "NV0001"));
        dung("Đăng nhập bằng mật khẩu mới", dao.xacThuc("NV0006", "MatKhauMoi") != null);
        dung("Mật khẩu phân biệt hoa thường", dao.xacThuc("NV0006", "matkhaumoi") == null);
        dung("Mật khẩu cũ hết hiệu lực", dao.xacThuc("NV0006", "123456") == null);
        dung("Tài khoản không tồn tại", !dao.datLaiMatKhau("khongco", "MatKhauMoi", "NV0001"));
        dung("Đặt lại có nhật ký, không lộ mật khẩu", tonTaiNhatKy("Đặt lại mật khẩu", "NV0006", null, null, "NV0001"));
        dung("Đặt lại theo mã viết tắt", dao.datLaiMatKhau("nv006", "123456", "NV0001"));
        dung("Đăng nhập lại sau khi khôi phục mật khẩu", dao.xacThuc("NV0006", "123456") != null);
    }

    private static ChiTietSuaChua_DichVu dong(TrangThaiTienDo tienDo) {
        ChiTietSuaChua_DichVu d = new ChiTietSuaChua_DichVu();
        d.setDichVu(new DichVu("DV0001"));
        d.setTrangThaiTienDo(tienDo);
        return d;
    }

    private static void kiemTraDangNhapCsdl() throws Exception {
        DangNhap_Dao dao = new DangNhap_Dao();
        PhienDangNhap phien = dao.xacThuc("NV0003", "123456");
        dung("Đăng nhập đúng", phien != null && "NV0003".equals(phien.getMaNV()) && phien.getVaiTro() == VaiTro.LE_TAN);
        PhienDangNhap phien3 = dao.xacThuc("NV003", "123456");
        dung("Đăng nhập mã 3 chữ số tự chuẩn hóa", phien3 != null && "NV0003".equals(phien3.getMaNV()));
        PhienDangNhap phienThuong = dao.xacThuc("  nv3 ", "123456");
        dung("Đăng nhập mã chữ thường không đủ số 0 tự chuẩn hóa", phienThuong != null && "NV0003".equals(phienThuong.getMaNV()));
        dung("Từ chối tên đăng nhập cũ", dao.xacThuc("admin", "123456") == null && dao.xacThuc("letan02", "123456") == null);
        dung("Sai mật khẩu", dao.xacThuc("NV0003", "sai") == null);
        dung("Chuỗi SQL injection không vào được", dao.xacThuc("NV0001' --", "x") == null && dao.xacThuc("NV0001", "' OR '1'='1") == null);
    }

    private static void kiemTraPhieuCsdl() throws Exception {
        PhieuTiepNhanVaSuaChua_Dao dao = new PhieuTiepNhanVaSuaChua_Dao();
        ChiTietSuaChua_DichVu_Dao chiTietDao = new ChiTietSuaChua_DichVu_Dao();

        dung("Tra xe theo biển số", dao.findXeVaChuXe("60A-456.78") != null);
        dung("Xe không tồn tại", dao.findXeVaChuXe("99Z-000.00") == null);
        dung("Xe đang có phiếu mở", dao.coPhieuDangMo("50E-999.12"));
        dung("Xe không có phiếu mở", !dao.coPhieuDangMo("60A-456.78"));
        dung("Tìm theo khách có dấu", !dao.search("Phạm Minh", null, null, null).isEmpty());
        dung("Lọc trạng thái có dấu", dao.search("", TrangThaiPhieu.DANG_SUA, null, null).size() == 1);
        dung("Lọc theo khoảng ngày bao gồm ngày cuối",
                dao.search("", null, LocalDate.of(2026, 10, 23), LocalDate.of(2026, 10, 23)).size() == 1);

        // Phiếu mẫu 1 đã có hóa đơn nên phải bị khóa.
        String maKhoa = "PTNSC00001";
        dung("Phiếu có hóa đơn bị khóa", dao.isKhoa(maKhoa));
        dung("Không xóa phiếu có hóa đơn", !dao.huy(maKhoa, "admin"));
        ChiTietSuaChua_DichVu dongKhoa = dong(TrangThaiTienDo.CHO_SUA);
        dongKhoa.setPhieu(new PhieuTiepNhanVaSuaChua(maKhoa));
        dongKhoa.setDichVu(new DichVu("DV0006"));
        dung("Không thêm dòng vào phiếu khóa", !chiTietDao.insert(dongKhoa, NghiepVuPhieu::trangThaiTheoTienDo));
        dung("Không xóa dòng phiếu khóa", !chiTietDao.delete(maKhoa, "DV0001", NghiepVuPhieu::trangThaiTheoTienDo));

        // Vòng đời phiếu mới.
        String ma = dao.nextId();
        dung("Sinh mã phiếu kế tiếp", "PTNSC00003".equals(ma));
        PhieuTiepNhanVaSuaChua p = new PhieuTiepNhanVaSuaChua(ma);
        p.setXe(new Xe("60A-456.78"));
        p.setNhanVienLap(new NhanVien("NV0003"));
        p.setYeuCauBanDau("Thay nhớt và kiểm tra tiếng ồn");
        p.setSoKm(1000);
        p.setMucNhienLieu(40);
        p.setThoiGianTiepNhan(LocalDateTime.now());
        p.setTrangThai(TrangThaiPhieu.CHO_KIEM_TRA);
        dung("Thêm phiếu", dao.insert(p));
        PhieuTiepNhanVaSuaChua doc = dao.findById(ma);
        dung("Đọc lại tiếng Việt nguyên vẹn", doc != null && p.getYeuCauBanDau().equals(doc.getYeuCauBanDau()));
        dung("Phiếu đọc lại có xe, chủ xe và nhân viên lập", doc.getXe() != null
                && "60A-456.78".equals(doc.getXe().getBienSo()) && doc.getXe().getHangXe() != null
                && doc.getXe().getKhachHang() != null && "0966333444".equals(doc.getXe().getKhachHang().getSoDienThoai())
                && doc.getXe().getKhachHang().getHoTen() != null
                && doc.getNhanVienLap() != null && "NV0003".equals(doc.getNhanVienLap().getMaNV())
                && doc.getNhanVienLap().getHoTen() != null);

        ChiTietSuaChua_DichVu d = dong(TrangThaiTienDo.CHO_SUA);
        d.setPhieu(new PhieuTiepNhanVaSuaChua(ma));
        d.setDichVu(new DichVu("DV0002"));
        d.setKyThuatVien(new NhanVien("NV0005"));
        d.setTienCongThucTe(150000);
        dung("Chỉ định thợ", chiTietDao.insert(d, NghiepVuPhieu::trangThaiTheoTienDo));
        d.setKyThuatVien(null);
        d.setTienCongThucTe(200000);
        dung("Bỏ chỉ định và đổi tiền công", chiTietDao.update(d));
        List<ChiTietSuaChua_DichVu> ds = chiTietDao.findByPhieu(ma);
        dung("Đọc dòng dịch vụ", ds.size() == 1 && ds.get(0).getKyThuatVien() == null && ds.get(0).getTienCongThucTe() == 200000
                && ds.get(0).getDichVu().getTenDichVu() != null);
        d.setTienCongThucTe(300000);
        dung("Lưu phân công một lần", chiTietDao.luuPhanCong(ma, Arrays.asList(d), "NV0006", "Ghi chú", "letan02"));
        dung("Sửa tiền công có nhật ký", tonTaiNhatKy("Sửa tiền công", ma + " / DV0002", "200000", "300000", "letan02"));
        dung("Bắt đầu hạng mục tự đưa phiếu sang Đang sửa",
                NghiepVuPhieu.capNhatHangMuc(ma, "DV0002", TrangThaiTienDo.DANG_SUA, "NV0006")
                && dao.findById(ma).getTrangThai() == TrangThaiPhieu.DANG_SUA);
        dung("Hủy phiếu", dao.huy(ma, "letan02"));
        dung("Hủy giữ lại dữ liệu", dao.findById(ma).getTrangThai() == TrangThaiPhieu.DA_HUY && chiTietDao.findByPhieu(ma).size() == 1);
        dung("Hủy có nhật ký", tonTaiNhatKy("Hủy phiếu sửa chữa", ma, "Đang sửa", "Đã hủy", "letan02"));
        dung("Không hủy hai lần", !dao.huy(ma, "letan02"));
        dung("Phiếu hủy bị khóa", dao.isKhoa(ma) && !dao.capNhatPhanCong(ma, "NV0005", "x"));
        dung("Phiếu hủy không thêm được dòng", !chiTietDao.insert(dongMoi(ma, "DV0003"), NghiepVuPhieu::trangThaiTheoTienDo));
        dung("Phiếu hủy không tính là đang mở", !dao.coPhieuDangMo("60A-456.78"));
    }

    private static void kiemTraKhuyenMaiCsdl() throws Exception {
        KhuyenMai_Dao dao = new KhuyenMai_Dao();
        dung("KM đã dùng trong hóa đơn", dao.isDangDuocDung("KM0001"));
        dung("Tìm KM theo tên có dấu", !dao.search("Tri ân", null).isEmpty());
        dung("Lọc KM theo hình thức", dao.search("", HinhThucKhuyenMai.TIEN_MAT).size() == 1);
        String ma = dao.nextId();
        dung("Sinh mã KM", "KM0003".equals(ma));
        LocalDate d = LocalDate.of(2026, 12, 1);
        KhuyenMai km = new KhuyenMai(ma, "Giảm cuối năm", HinhThucKhuyenMai.PHAN_TRAM, 5, d, d.plusDays(30), true);
        dung("Thêm KM", dao.insert(km));
        km.setTrangThai(false);
        dung("Sửa KM", dao.update(km));
        KhuyenMai doc = dao.findById(ma);
        dung("Đọc lại ngày và trạng thái", doc != null && d.equals(doc.getThoiGianBatDau()) && !doc.isTrangThai());
        km.setPhamViApDung(PhamViKhuyenMai.PHU_TUNG);
        km.setSoLuotToiDa(20);
        km.setGhiChu("Thử ghi chú");
        dao.update(km);
        doc = dao.findById(ma);
        dung("Đọc lại trường KM mới", doc.getPhamViApDung() == PhamViKhuyenMai.PHU_TUNG && doc.getSoLuotToiDa() == 20
                && "Thử ghi chú".equals(doc.getGhiChu()) && doc.getSoLuotDaDung() == 0);
        dung("Đếm lượt đã dùng từ hóa đơn", dao.findById("KM0001").getSoLuotDaDung() == 1);
        dung("Xóa KM chưa dùng", dao.delete(ma));
    }

    private interface ThaoTac {
        void chay();
    }

    private static void dat(String ten, ThaoTac t) {
        try {
            t.chay();
        } catch (IllegalArgumentException ex) {
            dung(ten + " - " + ex.getMessage(), false);
        }
    }

    private static void loi(String ten, ThaoTac t) {
        try {
            t.chay();
            dung(ten + " - phải báo lỗi", false);
        } catch (IllegalArgumentException ex) {
            // Đúng kỳ vọng.
        }
    }

    private static void dung(String ten, boolean ketQua) {
        if (!ketQua) {
            soLoi++;
            System.out.println("LOI: " + ten);
        }
    }
}
