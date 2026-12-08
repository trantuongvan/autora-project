package controller;

import dao.BaoGiaSuaChua_Dao;
import dao.HoaDon_Dao;
import dao.PhuTung_Dao;
import entity.BaoGiaSuaChua;
import entity.HinhThucThanhToan;
import entity.HoaDon;
import entity.KhuyenMai;
import entity.PhieuTiepNhanVaSuaChua;
import entity.PhuTung;
import entity.Thue;
import entity.VaiTro;
import gui.BaoGiaSuaChuaDialog;
import gui.ChiTietPhieuSuaChua;
import util.PhienDangNhap;

import javax.swing.*;
import java.awt.Component;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class BaoGiaSuaChuaController {
    private final BaoGiaSuaChua_Dao dao = new BaoGiaSuaChua_Dao();

    void moBaoGia(ChiTietPhieuSuaChua view, PhieuTiepNhanVaSuaChua phieu, boolean tuChonKhuyenMai) throws SQLException {
        PhienDangNhap nguoiDung = PhienDangNhap.getHienTai();
        if (nguoiDung.getVaiTro() != VaiTro.LE_TAN && nguoiDung.getVaiTro() != VaiTro.CHU_CUA_HANG) {
            throw new IllegalArgumentException("Chỉ lễ tân hoặc chủ cửa hàng được trình và xác nhận báo giá.");
        }
        String ma = phieu.getMaPhieuTNSC();
        String thongTin = ma + "   •   " + phieu.getXe().getBienSo() + "   •   " + phieu.getXe().getKhachHang().getHoTen();
        String ghiChu = view.getTxtGhiChuXacNhan().getText().trim();
        BaoGiaSuaChua ban = dao.timMoiNhat(ma);
        if (ban != null && ban.trangThai() == BaoGiaSuaChua.TrangThai.CHO_XAC_NHAN) {
            xacNhan(view, thongTin, ma, ban, nguoiDung, ghiChu);
            return;
        }
        if (phieu.isDaChotBaoGia() || phieu.isChiKiemTra() || phieu.getTrangThai() == entity.TrangThaiPhieu.DA_HUY) {
            if (ban != null) {
                JOptionPane.showMessageDialog(view, panelBanTrinh(thongTin, ban), "Phiếu báo giá", JOptionPane.PLAIN_MESSAGE);
            }
            return;
        }
        Thue thue = (Thue) view.getCboThueBaoGia().getSelectedItem();
        if (thue == null) {
            throw new IllegalArgumentException("Chọn loại thuế trên màn hình trước khi trình báo giá.");
        }
        List<BaoGiaSuaChua.Dong> dong = dao.docNhap(ma);
        KhuyenMai km = tuChonKhuyenMai ? (KhuyenMai) view.getCboKhuyenMaiBaoGia().getSelectedItem()
                : khuyenMaiTotNhat(new HoaDon_Dao().findKhuyenMaiHopLe(), dong);
        HoaDon tien = tinhTien(phieu, dong, km, thue);
        BaoGiaSuaChuaDialog panel = new BaoGiaSuaChuaDialog(thongTin + "   •   Bản xem trước", dong);
        panel.hienTong(tien.getTongTienCong(), tien.getTongTienPhuTung(), tien.getTongTienGiam(),
                tien.getTongTienVAT(), tien.getTongThanhToan());
        Object[] luaChon = {"Trình khách", "Đóng"};
        if (JOptionPane.showOptionDialog(view, panel, "Phiếu báo giá", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, luaChon, luaChon[1]) == 0) {
            dao.trinhKhach(ma, dong, nguoiDung.getMaNV(), nguoiDung.getTenDangNhap(),
                    ds -> tinhTien(phieu, ds, km, thue));
        }
    }

    private static HoaDon tinhTien(PhieuTiepNhanVaSuaChua phieu, List<BaoGiaSuaChua.Dong> dong, KhuyenMai km, Thue thue) {
        return NghiepVuHoaDon.tinhHoaDon(phieu, km, thue, HinhThucThanhToan.TIEN_MAT, tienCong(dong), tienPhuTung(dong));
    }

    static KhuyenMai khuyenMaiTotNhat(List<KhuyenMai> hopLe, List<BaoGiaSuaChua.Dong> dong) {
        return NghiepVuHoaDon.khuyenMaiTotNhat(hopLe, tienCong(dong), tienPhuTung(dong));
    }

    private static double tienCong(List<BaoGiaSuaChua.Dong> dong) {
        return dong.stream().filter(d -> !d.phuTung()).mapToDouble(BaoGiaSuaChua.Dong::donGia).sum();
    }

    private static double tienPhuTung(List<BaoGiaSuaChua.Dong> dong) {
        return dong.stream().filter(BaoGiaSuaChua.Dong::phuTung).mapToDouble(d -> d.soLuong() * d.donGia()).sum();
    }

    private void xacNhan(Component cha, String thongTin, String maPhieu, BaoGiaSuaChua ban, PhienDangNhap nguoiDung,
            String ghiChu) throws SQLException {
        Object[] luaChon = {"Khách đồng ý", "Khách từ chối toàn bộ"};
        int chon = JOptionPane.showOptionDialog(cha, panelBanTrinh(thongTin, ban), "Phiếu báo giá",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, luaChon, null);
        if (chon == 0 || chon == 1) {
            dao.ghiNhanPhanHoi(maPhieu, ban.phienBan(), chon == 0, nguoiDung.getMaNV(),
                    nguoiDung.getTenDangNhap(), ghiChu);
            if (chon == 0 && ban.dong().stream().anyMatch(BaoGiaSuaChua.Dong::phuTung)) {
                JOptionPane.showMessageDialog(cha, "Đã chốt báo giá và chuyển yêu cầu phụ tùng sang kho.",
                        "Phiếu báo giá", JOptionPane.INFORMATION_MESSAGE);
            }
        }
    }

    private static BaoGiaSuaChuaDialog panelBanTrinh(String thongTin, BaoGiaSuaChua ban) {
        String nhan = thongTin + "   •   Bản " + ban.phienBan() + "   •   " + ban.trangThai();
        if (ban.ngayXacNhan() != null) {
            nhan += "   •   " + ban.maNVXacNhan() + " — " + ban.ngayXacNhan().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        }
        BaoGiaSuaChuaDialog panel = new BaoGiaSuaChuaDialog(nhan, ban.dong());
        if (ban.ghiChuXacNhan() != null && !ban.ghiChuXacNhan().isBlank()) {
            panel.hienGhiChu(ban.ghiChuXacNhan());
        }
        panel.hienTong(ban.tienCong(), ban.tienPhuTung(), ban.tienGiam(), ban.tienVAT(), ban.tongTien());
        return panel;
    }


    List<BaoGiaSuaChua.Dong> docPhuTungDuKien(String maPhieu) throws SQLException {
        return dao.docNhap(maPhieu).stream().filter(BaoGiaSuaChua.Dong::phuTung).toList();
    }

    /** Nội dung xác nhận sau khi lưu, hoặc null nếu người dùng đóng hộp thoại. */
    String deXuatPhuTung(Component cha, String maPhieu) throws SQLException {
        PhienDangNhap nd = PhienDangNhap.getHienTai();
        if (nd.getVaiTro() != VaiTro.CHU_CUA_HANG && nd.getVaiTro() != VaiTro.KY_THUAT_VIEN) {
            throw new IllegalArgumentException("Chỉ chủ cửa hàng hoặc kỹ thuật viên được đề xuất phụ tùng.");
        }
        List<PhuTung> ds = new PhuTung_Dao().findAll();
        JComboBox<PhuTung> chon = new JComboBox<>(ds.toArray(PhuTung[]::new));
        JLabel dangCo = new JLabel();
        JSpinner soLuong = new JSpinner(new SpinnerNumberModel(1, 0, Integer.MAX_VALUE, 1));
        List<BaoGiaSuaChua.Dong> nhap = docPhuTungDuKien(maPhieu);
        Runnable hienSL = () -> {
            PhuTung pt = (PhuTung) chon.getSelectedItem();
            int sl = pt == null ? 0 : nhap.stream().filter(d -> d.ma().equals(pt.getMaSKU()))
                    .mapToInt(BaoGiaSuaChua.Dong::soLuong).findFirst().orElse(0);
            dangCo.setText("Đang đề xuất " + sl + "   •   Nhập 0 để bỏ phụ tùng");
            soLuong.setValue(Math.max(1, sl));
        };
        chon.addActionListener(e -> hienSL.run());
        hienSL.run();
        Object[] form = {"Phụ tùng", chon, dangCo, "Số lượng dự kiến", soLuong};
        if (JOptionPane.showConfirmDialog(cha, form, "Phụ tùng dự kiến", JOptionPane.OK_CANCEL_OPTION)
                != JOptionPane.OK_OPTION || chon.getSelectedItem() == null) {
            return null;
        }
        try {
            soLuong.commitEdit();
        } catch (java.text.ParseException ex) {
            throw new IllegalArgumentException("Số lượng phụ tùng không hợp lệ.");
        }
        PhuTung phuTung = (PhuTung) chon.getSelectedItem();
        int sl = (Integer) soLuong.getValue();
        dao.luuPhuTungDuKien(maPhieu, phuTung.getMaSKU(), sl, nd.getMaNV(), nd.getTenDangNhap());
        return sl == 0 ? "Đã bỏ " + phuTung.getMaSKU() + " khỏi đề xuất."
                : "Đã lưu đề xuất " + phuTung.getMaSKU() + " × " + sl + ".";
    }
}
