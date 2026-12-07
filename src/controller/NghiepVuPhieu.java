package controller;

import dao.ChiTietSuaChua_DichVu_Dao;
import dao.DichVu_Dao;
import dao.PhieuTiepNhanVaSuaChua_Dao;
import dao.TienDoSuaChua_Dao;
import entity.ChiTietSuaChua_DichVu;
import entity.HoaDon;
import entity.PhieuTiepNhanVaSuaChua;
import entity.TrangThaiHoaDon;
import entity.TrangThaiPhieu;
import entity.TrangThaiTienDo;

import dao.PhanCong_Dao;
import entity.DichVu;
import entity.KhachHang;
import entity.NhanVien;
import entity.Xe;
import util.PhanCongTuDong;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Nghiệp vụ phiếu sửa chữa: luồng trạng thái, tiến độ và điều kiện bàn giao.
 * Màn hình tiếp nhận, tiến độ, bàn giao, hồ sơ xe và trang chủ dùng chung lớp này.
 */
public final class NghiepVuPhieu {

    private NghiepVuPhieu() {
    }

    /** Dòng "Kiểm tra tổng quát" của phiếu; null khi lễ tân đã chọn sẵn dịch vụ. */
    public static ChiTietSuaChua_DichVu dongKiemTra(PhieuTiepNhanVaSuaChua p) {
        for (ChiTietSuaChua_DichVu d : p.getDanhSachDichVu()) {
            if (DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.getDichVu().getMaDichVu())) {
                return d;
            }
        }
        return null;
    }

    /** Phiếu có bước kiểm tra và bước đó chưa xong. */
    public static boolean dangChoKiemTra(PhieuTiepNhanVaSuaChua p) {
        ChiTietSuaChua_DichVu d = dongKiemTra(p);
        return d != null && d.getTrangThaiTienDo() != TrangThaiTienDo.HOAN_THANH;
    }

    public static String nhanKiemTra(TrangThaiTienDo tienDo) {
        switch (tienDo) {
            case CHO_SUA: return "Chờ kiểm tra";
            case DANG_SUA: return "Đang kiểm tra";
            default: return "Kiểm tra xong";
        }
    }

    public static boolean choKhachChot(PhieuTiepNhanVaSuaChua p) {
        return p.isCanBaoGia() && !p.isDaChotBaoGia() && !p.isChiKiemTra();
    }

    /** Tính trạng thái sau mỗi thay đổi hạng mục hoặc phụ tùng. */
    public static TrangThaiPhieu trangThaiTheoTienDo(PhieuTiepNhanVaSuaChua phieu, boolean conChoPhuTung) {
        if (conChoPhuTung) {
            return TrangThaiPhieu.CHO_PHU_TUNG;
        }
        if (dangChoKiemTra(phieu)) {
            return TrangThaiPhieu.CHO_KIEM_TRA;
        }
        if (choKhachChot(phieu)) {
            return phieu.getTrangThai() == TrangThaiPhieu.CHO_KHACH_XAC_NHAN
                    ? TrangThaiPhieu.CHO_KHACH_XAC_NHAN : TrangThaiPhieu.CHO_BAO_GIA;
        }
        if (coTheHoanThanh(phieu)) {
            return TrangThaiPhieu.HOAN_THANH;
        }
        boolean daSua = phieu.getDanhSachDichVu().stream()
                .anyMatch(d -> !DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.getDichVu().getMaDichVu())
                        && d.getTrangThaiTienDo() != TrangThaiTienDo.CHO_SUA);
        return daSua ? TrangThaiPhieu.DANG_SUA
                : (phieu.isDaChotBaoGia() ? TrangThaiPhieu.CHO_SUA : TrangThaiPhieu.CHO_KIEM_TRA);
    }

    /** Phiếu chỉ được đánh dấu hoàn thành khi có dịch vụ và mọi dịch vụ đã xong. */
    public static boolean coTheHoanThanh(PhieuTiepNhanVaSuaChua p) {
        if (p.getDanhSachDichVu().isEmpty()) {
            return false;
        }
        for (ChiTietSuaChua_DichVu d : p.getDanhSachDichVu()) {
            if (d.getTrangThaiTienDo() != TrangThaiTienDo.HOAN_THANH) {
                return false;
            }
        }
        return true;
    }

    /** Đếm hạng mục, số hạng mục xong và ghi tóm tắt tên dịch vụ của phiếu từ danh sách dịch vụ đã đọc. */
    public static void tomTatTienDo(PhieuTiepNhanVaSuaChua p) {
        int xong = 0;
        StringBuilder ten = new StringBuilder();
        for (ChiTietSuaChua_DichVu ct : p.getDanhSachDichVu()) {
            if (ct.getTrangThaiTienDo() == TrangThaiTienDo.HOAN_THANH) {
                xong++;
            }
            if (ten.length() > 0) {
                ten.append(", ");
            }
            ten.append(ct.getDichVu().getTenDichVu());
        }
        p.setTongSoHangMuc(p.getDanhSachDichVu().size());
        p.setSoHangMucHoanThanh(xong);
        p.setTomTatHangMuc(ten.length() > 0 ? ten.toString() : p.getYeuCauBanDau());
    }

    /** Phiếu được giao cho kỹ thuật viên (chuỗi rỗng: mọi phiếu), kèm tiến độ đã tóm tắt. */
    public static List<PhieuTiepNhanVaSuaChua> timPhieuDuocGiao(String maKyThuatVien, String tuKhoa, String trangThai)
            throws SQLException {
        boolean locBuocDau = "Chờ kiểm tra".equals(trangThai) || "Đang kiểm tra".equals(trangThai)
                || "Chờ sửa".equals(trangThai) || "Đang sửa".equals(trangThai);
        List<PhieuTiepNhanVaSuaChua> ds = new TienDoSuaChua_Dao().searchPhieuĐượcGiao(
                maKyThuatVien, tuKhoa, locBuocDau ? "Chưa xong" : trangThai);
        if (locBuocDau) {
            ds.removeIf(p -> !trangThai.equals(trangThaiHienThiKTV(p)));
        }
        for (PhieuTiepNhanVaSuaChua p : ds) {
            tomTatTienDo(p);
        }
        return ds;
    }

    /** Phần trăm tiến độ của phiếu theo trạng thái và số hạng mục đã xong, dùng ở màn hình kỹ thuật viên. */
    public static int phanTramTienDo(PhieuTiepNhanVaSuaChua p) {
        int tong = soHangMucSua(p, false);
        return tong == 0 ? (p.getTrangThai() == TrangThaiPhieu.HOAN_THANH ? 100 : 0)
                : soHangMucSua(p, true) * 100 / tong;
    }

    public static int soHangMucSua(PhieuTiepNhanVaSuaChua p, boolean chiDaXong) {
        int soLuong = 0;
        for (ChiTietSuaChua_DichVu dong : p.getDanhSachDichVu()) {
            if (!DichVu.MA_KIEM_TRA_TONG_QUAT.equals(dong.getDichVu().getMaDichVu())
                    && (!chiDaXong || dong.getTrangThaiTienDo() == TrangThaiTienDo.HOAN_THANH)) {
                soLuong++;
            }
        }
        return soLuong;
    }

    /** Làm tròn xuống: còn hạng mục chưa xong thì chưa đủ 100. Dùng cho bàn giao. */
    public static int phanTramHoanTat(PhieuTiepNhanVaSuaChua p) {
        return p.getTongSoHangMuc() == 0 ? 0 : p.getSoHangMucHoanThanh() * 100 / p.getTongSoHangMuc();
    }

    /** Đọc lại giai đoạn trước khi sửa từ hạng mục, kể cả phiếu ghi Đang sửa theo luồng cũ. */
    public static TrangThaiPhieu giaiDoanHienThi(PhieuTiepNhanVaSuaChua p) {
        TrangThaiPhieu trangThai = p.getTrangThai();
        if (trangThai == TrangThaiPhieu.DANG_SUA || trangThai == TrangThaiPhieu.CHO_KIEM_TRA) {
            TrangThaiPhieu tinhLai = trangThaiTheoTienDo(p, false);
            if (tinhLai == TrangThaiPhieu.CHO_KIEM_TRA || tinhLai == TrangThaiPhieu.DANG_SUA) {
                return tinhLai;
            }
        }
        return trangThai;
    }

    public static String trangThaiHienThiKTV(PhieuTiepNhanVaSuaChua p) {
        TrangThaiPhieu trangThai = giaiDoanHienThi(p);
        if (trangThai == null || trangThai == TrangThaiPhieu.CHO_KIEM_TRA) {
            ChiTietSuaChua_DichVu kiemTra = dongKiemTra(p);
            return kiemTra == null || kiemTra.getTrangThaiTienDo() == TrangThaiTienDo.HOAN_THANH
                    ? "Chờ sửa" : nhanKiemTra(kiemTra.getTrangThaiTienDo());
        }
        return trangThai.getText();
    }

    /** Bước của thanh tiến trình: 4 Thanh toán khi đã có hóa đơn, 3 Xuất kho khi đã yêu cầu phụ tùng, còn lại 2 Chỉ định. */
    public static int buocTienTrinh(boolean coHoaDonHopLe, boolean coYeuCauXuatKho) {
        return coHoaDonHopLe ? 4 : coYeuCauXuatKho ? 3 : 2;
    }

    /** Xe chỉ được bàn giao khi xong mọi hạng mục và hóa đơn đã trả hoặc được ghi nợ. */
    public static boolean duDieuKienBanGiao(PhieuTiepNhanVaSuaChua p) {
        return phanTramHoanTat(p) == 100 && (p.isChiKiemTra() || p.getHoaDon() != null
                && NghiepVuHoaDon.daThanhToanHopLe(p.getHoaDon(), p.getXe().getKhachHang()));
    }

    public static String trangThaiHoaDonHienThi(PhieuTiepNhanVaSuaChua p) {
        return p.isChiKiemTra() ? "Không thu phí"
                : (p.getHoaDon() == null ? "Chưa lập hóa đơn" : p.getHoaDon().getTrangThaiThanhToan().getText());
    }

    public static String nhanHoaDonBanGiao(PhieuTiepNhanVaSuaChua p) {
        return p.getHoaDon() != null && NghiepVuHoaDon.laCongNoHopLe(p.getHoaDon(), p.getXe().getKhachHang())
                ? "Công nợ hợp lệ" : trangThaiHoaDonHienThi(p);
    }

    public static String lyDoChuaDuDieuKienBanGiao(PhieuTiepNhanVaSuaChua p) {
        if (p.getTrangThai() == TrangThaiPhieu.CHO_BAO_GIA || p.getTrangThai() == TrangThaiPhieu.CHO_KHACH_XAC_NHAN) {
            return p.getTrangThai().getText();
        }
        int tienDo = phanTramHoanTat(p);
        if (tienDo < 100) {
            return tienDo == 0
                    ? "Chưa có hạng mục sửa chữa hoàn tất."
                    : "Còn " + (100 - tienDo) + "% hạng mục sửa chữa chưa hoàn tất.";
        }
        HoaDon hoaDon = p.getHoaDon();
        if (hoaDon == null) {
            return "Phiếu chưa có hóa đơn.";
        }
        if (hoaDon.getTrangThaiThanhToan() == TrangThaiHoaDon.DA_HUY) {
            return "Hóa đơn đã bị hủy.";
        }
        if (hoaDon.getTrangThaiThanhToan() == TrangThaiHoaDon.CONG_NO && !NghiepVuHoaDon.laCongNoHopLe(hoaDon, p.getXe().getKhachHang())) {
            return "Khách hàng không được phép ghi nợ.";
        }
        return "Hóa đơn chưa được thanh toán hoặc ghi nhận công nợ hợp lệ.";
    }

    /** Chọn kỹ thuật viên cho từng dịch vụ theo kỹ năng, ca và việc đang chờ của mỗi người. */
    public static PhanCongTuDong.KetQua chonKyThuatVien(LocalDateTime hienTai, List<DichVu> dichVu) throws SQLException {
        if (dichVu.isEmpty()) {
            return new PhanCongTuDong.KetQua();
        }
        PhanCong_Dao dao = new PhanCong_Dao();
        return new PhanCongTuDong(dao.docUngVien(dichVu), dao.docHangDoi()).chon(hienTai, dichVu);
    }

    /**
     * Lưu một lần tiếp nhận: tự phân công kỹ thuật viên, người phụ trách và giờ dự kiến (khi lễ tân không tự chọn),
     * rồi giao DAO lưu trong một transaction. Trả về kết quả phân công để báo lại cho lễ tân.
     * Lễ tân chưa chọn dịch vụ thì phiếu nhận dịch vụ "Kiểm tra tổng quát" để KTV kiểm tra trước.
     */
    public static PhanCongTuDong.KetQua tiepNhan(KhachHang khachMoi, Xe xeMoi, PhieuTiepNhanVaSuaChua phieu,
            List<DichVu> dichVu) throws SQLException {
        if (dichVu.isEmpty()) {
            DichVu kiemTra = new DichVu_Dao().findById(DichVu.MA_KIEM_TRA_TONG_QUAT);
            if (kiemTra == null) {
                throw new IllegalArgumentException("Danh mục chưa có dịch vụ Kiểm tra tổng quát (" + DichVu.MA_KIEM_TRA_TONG_QUAT
                        + "). Vui lòng chọn ít nhất một hạng mục dịch vụ.");
            }
            dichVu = Collections.singletonList(kiemTra);
        }
        phieu.setCanBaoGia(true);
        phieu.setTrangThai(dichVu.stream().anyMatch(d -> DichVu.MA_KIEM_TRA_TONG_QUAT.equals(d.getMaDichVu()))
                ? TrangThaiPhieu.CHO_KIEM_TRA : TrangThaiPhieu.CHO_BAO_GIA);
        LocalDateTime hienTai = phieu.getThoiGianTiepNhan() != null ? phieu.getThoiGianTiepNhan() : LocalDateTime.now();
        PhanCongTuDong.KetQua phanCong = chonKyThuatVien(hienTai, dichVu);
        LocalDateTime duKienGoc = phieu.getThoiGianDuKien();
        NhanVien phuTrachGoc = phieu.getNhanVienPhuTrach();
        if (duKienGoc == null) {
            phieu.setThoiGianDuKien(phanCong.getDuKien());
        }
        if (phanCong.getPhuTrach() != null) {
            phieu.setNhanVienPhuTrach(phanCong.getPhuTrach());
        }
        try {
            new PhieuTiepNhanVaSuaChua_Dao().taoTiepNhan(khachMoi, xeMoi, phieu, dichVu, phanCong);
        } catch (SQLException | RuntimeException ex) {
            // Lưu lỗi thì trả phiếu về như trước để lễ tân sửa và lưu lại.
            phieu.setThoiGianDuKien(duKienGoc);
            phieu.setNhanVienPhuTrach(phuTrachGoc);
            throw ex;
        }
        return phanCong;
    }

    /** Kỹ thuật viên chỉ đổi hạng mục của mình hoặc chưa giao ai; mã rỗng (chủ cửa hàng) đổi được mọi hạng mục. */
    public static boolean duocDoiHangMuc(ChiTietSuaChua_DichVu ct, String maKyThuatVien) {
        return maKyThuatVien.isEmpty() || ct.getKyThuatVien() == null
                || maKyThuatVien.equals(ct.getKyThuatVien().getMaNV());
    }

    /**
     * Cập nhật tiến độ một hạng mục và trạng thái phiếu theo tiến độ mới.
     * false khi phiếu đã có hóa đơn hoặc đã hủy (màn hình có thể đang hiện dữ liệu cũ).
     */
    public static boolean capNhatHangMuc(String maPhieu, String maDichVu, TrangThaiTienDo moi, String tenDangNhap)
            throws SQLException {
        return capNhatHangMuc(maPhieu, maDichVu, moi, null, "", tenDangNhap);
    }

    public static boolean capNhatHangMuc(String maPhieu, String maDichVu, TrangThaiTienDo moi,
            TrangThaiTienDo cu, String maKtv, String tenDangNhap) throws SQLException {
        if (DichVu.MA_KIEM_TRA_TONG_QUAT.equalsIgnoreCase(maDichVu)) {
            throw new IllegalArgumentException("Dùng thao tác ở mục Kiểm tra xe để cập nhật bước này.");
        }
        return capNhatTienDo(maPhieu, maDichVu, moi, cu, maKtv, tenDangNhap, null);
    }

    public static boolean capNhatKiemTra(String maPhieu, TrangThaiTienDo cu, String maKtv, String tenDangNhap)
            throws SQLException {
        return capNhatKiemTra(maPhieu, cu, maKtv, tenDangNhap, null);
    }

    public static boolean capNhatKiemTra(String maPhieu, TrangThaiTienDo cu, String maKtv, String tenDangNhap,
            String ketQuaKiemTra) throws SQLException {
        if (ketQuaKiemTra != null && ketQuaKiemTra.length() > 500) {
            throw new IllegalArgumentException("Kết quả kiểm tra tối đa 500 ký tự.");
        }
        if (cu != TrangThaiTienDo.CHO_SUA && cu != TrangThaiTienDo.DANG_SUA) {
            throw new IllegalArgumentException("Bước kiểm tra đã hoàn tất.");
        }
        TrangThaiTienDo moi = cu == TrangThaiTienDo.CHO_SUA ? TrangThaiTienDo.DANG_SUA : TrangThaiTienDo.HOAN_THANH;
        return capNhatTienDo(maPhieu, DichVu.MA_KIEM_TRA_TONG_QUAT, moi, cu, maKtv, tenDangNhap, ketQuaKiemTra);
    }

    private static boolean capNhatTienDo(String maPhieu, String maDichVu, TrangThaiTienDo moi,
            TrangThaiTienDo cu, String maKtv, String tenDangNhap, String ketQuaKiemTra) throws SQLException {
        return new TienDoSuaChua_Dao().capNhatTienDoHangMuc(maPhieu, maDichVu, moi, cu, (phieu, conChoPhuTung) -> {
            boolean laKiemTra = DichVu.MA_KIEM_TRA_TONG_QUAT.equalsIgnoreCase(maDichVu);
            ChiTietSuaChua_DichVu dong = phieu.getDanhSachDichVu().stream()
                    .filter(d -> maDichVu.equalsIgnoreCase(d.getDichVu().getMaDichVu())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Hạng mục không còn trên phiếu."));
            if (laKiemTra && phieu.isCanBaoGia() && dong.getKyThuatVien() == null) {
                throw new IllegalArgumentException("Hãy phân công KTV kiểm tra xe trước khi bắt đầu.");
            }
            if (!duocDoiHangMuc(dong, maKtv)) {
                throw new IllegalArgumentException("Hạng mục đã được giao cho kỹ thuật viên khác.");
            }
            if (!laKiemTra && dangChoKiemTra(phieu) && moi != TrangThaiTienDo.CHO_SUA) {
                throw new IllegalArgumentException("Hoàn thành kiểm tra tổng quát trước khi sửa hạng mục khác.");
            }
            return trangThaiTheoTienDo(phieu, conChoPhuTung);
        }, tenDangNhap, ketQuaKiemTra);
    }

    /**
     * Kỹ thuật viên kiểm tra xe thêm hạng mục cần sửa: tự phân công theo kỹ năng, ca và số việc như lúc tiếp nhận,
     * và lùi giờ dự kiến nếu việc mới xong muộn hơn. Chỉ người được giao bước kiểm tra (mã rỗng: chủ cửa hàng)
     * và chỉ khi bước kiểm tra chưa xong.
     */
    public static PhanCongTuDong.KetQua themHangMucSauKiemTra(PhieuTiepNhanVaSuaChua p, List<DichVu> dichVu,
            String maKyThuatVien, String tenDangNhap) throws SQLException {
        ChiTietSuaChua_DichVu kiemTra = dongKiemTra(p);
        if (kiemTra == null || kiemTra.getTrangThaiTienDo() != TrangThaiTienDo.DANG_SUA) {
            throw new IllegalArgumentException("Chỉ thêm hạng mục trong lúc đang kiểm tra xe.");
        }
        if (!duocDoiHangMuc(kiemTra, maKyThuatVien)) {
            throw new IllegalArgumentException("Chỉ kỹ thuật viên kiểm tra xe (" + kiemTra.getKyThuatVien().getHoTen()
                    + ") mới thêm được hạng mục.");
        }
        List<DichVu> moi = new ArrayList<>();
        for (DichVu dv : dichVu) {
            boolean daCo = DichVu.MA_KIEM_TRA_TONG_QUAT.equals(dv.getMaDichVu()) || moi.contains(dv);
            for (ChiTietSuaChua_DichVu d : p.getDanhSachDichVu()) {
                daCo |= d.getDichVu().equals(dv);
            }
            if (!daCo) {
                moi.add(dv);
            }
        }
        if (moi.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn hạng mục chưa có trong phiếu.");
        }
        PhanCongTuDong.KetQua phanCong = chonKyThuatVien(LocalDateTime.now(), moi);
        List<ChiTietSuaChua_DichVu> dong = new ArrayList<>();
        for (DichVu dv : moi) {
            dong.add(new ChiTietSuaChua_DichVu(p, dv, phanCong.getPhanCong().get(dv), TrangThaiTienDo.CHO_SUA, dv.getTienCong()));
        }
        if (!new ChiTietSuaChua_DichVu_Dao().themSauKiemTra(p.getMaPhieuTNSC(), dong, phanCong.getDuKien(), maKyThuatVien, tenDangNhap)) {
            throw new IllegalArgumentException("Không thêm được hạng mục. Kiểm tra lại tiến độ, phân công và trạng thái phiếu.");
        }
        return phanCong;
    }
}
