package controller;

import dao.BaoGiaSuaChua_Dao;
import dao.HoaDon_Dao;
import dao.PhuTung_Dao;
import dao.Thue_Dao;
import entity.BaoGiaSuaChua;
import entity.HinhThucThanhToan;
import entity.HoaDon;
import entity.KhuyenMai;
import entity.PhieuTiepNhanVaSuaChua;
import entity.PhuTung;
import entity.Thue;
import entity.VaiTro;
import gui.BaoGiaSuaChuaDialog;
import util.PhienDangNhap;

import javax.swing.*;
import java.awt.Component;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class BaoGiaSuaChuaController {
    private final BaoGiaSuaChua_Dao dao = new BaoGiaSuaChua_Dao();

    void moBaoGia(Component cha, PhieuTiepNhanVaSuaChua phieu) throws SQLException {
        PhienDangNhap nguoiDung = PhienDangNhap.getHienTai();
        if (nguoiDung.getVaiTro() != VaiTro.LE_TAN && nguoiDung.getVaiTro() != VaiTro.CHU_CUA_HANG) {
            throw new IllegalArgumentException("Chỉ lễ tân hoặc chủ cửa hàng được trình và xác nhận báo giá.");
        }
        String ma = phieu.getMaPhieuTNSC();
        String thongTin = ma + "   •   " + phieu.getXe().getBienSo() + "   •   " + phieu.getXe().getKhachHang().getHoTen();
        BaoGiaSuaChua ban = dao.timMoiNhat(ma);
        if (ban != null && ban.trangThai() == BaoGiaSuaChua.TrangThai.CHO_XAC_NHAN
                && phieu.getTrangThai() != entity.TrangThaiPhieu.DA_HUY) {
            xemBanTrinh(cha, thongTin, ma, ban, nguoiDung);
        } else if (ban != null && (phieu.isDaChotBaoGia() || phieu.isChiKiemTra()
                || phieu.getTrangThai() == entity.TrangThaiPhieu.DA_HUY)) {
            JOptionPane.showMessageDialog(cha, panelBanTrinh(thongTin, ban), "Báo giá", JOptionPane.PLAIN_MESSAGE);
        } else {
            moBanNhap(cha, thongTin, phieu, nguoiDung);
        }
    }

    private void moBanNhap(Component cha, String thongTin, PhieuTiepNhanVaSuaChua phieu, PhienDangNhap nguoiDung)
            throws SQLException {
        String ma = phieu.getMaPhieuTNSC();
        List<BaoGiaSuaChua.Dong> dong = dao.docNhap(ma);
        BaoGiaSuaChuaDialog panel = new BaoGiaSuaChuaDialog(thongTin + "   •   Bản nháp", dong);
        List<Thue> danhSachThue = new Thue_Dao().findAll();
        if (danhSachThue.isEmpty()) {
            throw new IllegalArgumentException("Danh mục chưa có loại thuế cho báo giá.");
        }
        JComboBox<Thue> thue = new JComboBox<>(danhSachThue.toArray(Thue[]::new));
        for (Thue t : danhSachThue) {
            if ("VAT08".equals(t.getMaThue())) {
                thue.setSelectedItem(t);
            }
        }
        JComboBox<KhuyenMai> km = new JComboBox<>();
        km.addItem(null);
        new HoaDon_Dao().findKhuyenMaiHopLe().forEach(km::addItem);
        panel.themTuyChon("Thuế", thue);
        panel.themTuyChon("Khuyến mãi (có thể để trống)", km);
        double cong = dong.stream().filter(d -> !d.phuTung()).mapToDouble(BaoGiaSuaChua.Dong::donGia).sum();
        double phuTung = dong.stream().filter(BaoGiaSuaChua.Dong::phuTung).mapToDouble(d -> d.soLuong() * d.donGia()).sum();
        Runnable hienTien = () -> {
            HoaDon tien = NghiepVuHoaDon.tinhHoaDon(phieu, (KhuyenMai) km.getSelectedItem(),
                    (Thue) thue.getSelectedItem(), HinhThucThanhToan.TIEN_MAT, cong, phuTung);
            panel.hienTong(tien.getTongTienCong(), tien.getTongTienPhuTung(), tien.getTongTienGiam(),
                    tien.getTongTienVAT(), tien.getTongThanhToan());
        };
        thue.addActionListener(e -> hienTien.run());
        km.addActionListener(e -> hienTien.run());
        hienTien.run();
        Object[] luaChon = {"Trình khách", "Đóng"};
        int chon = JOptionPane.showOptionDialog(cha, panel, "Báo giá sửa chữa", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, luaChon, luaChon[0]);
        if (chon == 0) {
            KhuyenMai kmChon = (KhuyenMai) km.getSelectedItem();
            Thue thueChon = (Thue) thue.getSelectedItem();
            dao.trinhKhach(ma, dong, nguoiDung.getMaNV(), nguoiDung.getTenDangNhap(),
                    ds -> NghiepVuHoaDon.tinhHoaDon(phieu, kmChon, thueChon, HinhThucThanhToan.TIEN_MAT, cong, phuTung));
        }
    }

    private void xemBanTrinh(Component cha, String thongTin, String maPhieu, BaoGiaSuaChua ban, PhienDangNhap nguoiDung)
            throws SQLException {
        BaoGiaSuaChuaDialog panel = panelBanTrinh(thongTin, ban);
        JTextField ghiChu = new JTextField(28);
        panel.themTuyChon("Ghi chú xác nhận", ghiChu);
        Object[] luaChon = {"Khách đồng ý", "Khách từ chối toàn bộ", "Lập bản mới", "Đóng"};
        int chon = JOptionPane.showOptionDialog(cha, panel, "Báo giá đã trình khách", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, luaChon, luaChon[3]);
        if (chon == 2) {
            dao.moLaiBaoGia(maPhieu, ban.phienBan(), nguoiDung.getTenDangNhap());
            return;
        }
        if (chon != 0 && chon != 1) {
            return;
        }
        String loiNhac = chon == 0 ? "Khóa dịch vụ, thợ và giá của bản này để KTV bắt đầu sửa?"
                : "Ghi nhận khách từ chối toàn bộ dịch vụ sửa trong bản này?";
        if (JOptionPane.showConfirmDialog(cha, loiNhac, "Xác nhận phản hồi của khách",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            dao.ghiNhanPhanHoi(maPhieu, ban.phienBan(), chon == 0, nguoiDung.getMaNV(),
                    nguoiDung.getTenDangNhap(), ghiChu.getText().trim());
        }
    }

    private static BaoGiaSuaChuaDialog panelBanTrinh(String thongTin, BaoGiaSuaChua ban) {
        String nhan = thongTin + "   •   Bản " + ban.phienBan() + "   •   " + ban.trangThai();
        if (ban.ngayXacNhan() != null) {
            nhan += "   •   " + ban.maNVXacNhan() + " — " + ban.ngayXacNhan().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        }
        BaoGiaSuaChuaDialog panel = new BaoGiaSuaChuaDialog(nhan, ban.dong());
        if (ban.ghiChuXacNhan() != null && !ban.ghiChuXacNhan().isBlank()) {
            JTextField ghiChu = new JTextField(ban.ghiChuXacNhan(), 42);
            ghiChu.setEditable(false);
            panel.themTuyChon("Ghi chú xác nhận", ghiChu);
        }
        panel.hienTong(ban.tienCong(), ban.tienPhuTung(), ban.tienGiam(), ban.tienVAT(), ban.tongTien());
        return panel;
    }

    void suaPhuTung(Component cha, String maPhieu, boolean kyThuatVien) throws SQLException {
        List<PhuTung> ds = new PhuTung_Dao().findAll();
        JComboBox<PhuTung> chon = new JComboBox<>(ds.toArray(PhuTung[]::new));
        JLabel dangCo = new JLabel();
        JSpinner soLuong = new JSpinner(new SpinnerNumberModel(1, 0, Integer.MAX_VALUE, 1));
        List<BaoGiaSuaChua.Dong> nhap = dao.docNhap(maPhieu);
        Runnable hienSL = () -> {
            PhuTung pt = (PhuTung) chon.getSelectedItem();
            int sl = pt == null ? 0 : nhap.stream().filter(d -> d.phuTung() && d.ma().equals(pt.getMaSKU()))
                    .mapToInt(BaoGiaSuaChua.Dong::soLuong).findFirst().orElse(0);
            dangCo.setText("Đang đề xuất " + sl + "   •   Nhập 0 để bỏ phụ tùng");
            soLuong.setValue(Math.max(1, sl));
        };
        chon.addActionListener(e -> hienSL.run());
        hienSL.run();
        Object[] form = {"Phụ tùng", chon, dangCo, "Số lượng dự kiến", soLuong};
        if (JOptionPane.showConfirmDialog(cha, form, "Phụ tùng dự kiến", JOptionPane.OK_CANCEL_OPTION)
                != JOptionPane.OK_OPTION || chon.getSelectedItem() == null) {
            return;
        }
        try {
            soLuong.commitEdit();
        } catch (java.text.ParseException ex) {
            throw new IllegalArgumentException("Số lượng phụ tùng không hợp lệ.");
        }
        PhienDangNhap nd = PhienDangNhap.getHienTai();
        dao.luuPhuTungDuKien(maPhieu, ((PhuTung) chon.getSelectedItem()).getMaSKU(), (Integer) soLuong.getValue(),
                kyThuatVien ? nd.getMaNV() : null, nd.getTenDangNhap());
    }
}
