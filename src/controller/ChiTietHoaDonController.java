package controller;

import com.itextpdf.text.DocumentException;
import dao.BaoGiaSuaChua_Dao;
import dao.HoaDon_Dao;
import dao.KhuyenMai_Dao;
import entity.BaoGiaSuaChua;
import dao.Thue_Dao;
import entity.ChiTietSuaChua_DichVu;
import entity.ChiTietSuaChua_PhuTung;
import entity.HinhThucThanhToan;
import entity.HoaDon;
import entity.KhachHang;
import entity.KhuyenMai;
import util.PhienDangNhap;
import entity.PhieuTiepNhanVaSuaChua;
import entity.Thue;
import entity.TrangThaiHoaDon;
import entity.TrangThaiPhieu;
import entity.Xe;
import gui.ChiTietHoaDon;
import util.FormatUtil;
import util.InHoaDonSapoG8;
import util.PdfExporter;
import util.VietQRUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

/** Điều phối trang hóa đơn. Có maHD là xem hóa đơn; không có là lập hóa đơn cho maPhieu. */
public class ChiTietHoaDonController {
    private static final String THUE_MAC_DINH = "VAT08";
    private static final int CO_QR = 170;

    private final ChiTietHoaDon view;
    private final String maHD;
    private final String maPhieu;
    private final DieuHuongHoaDon dieuHuong;
    private final HoaDon_Dao dao = new HoaDon_Dao();
    private final NumberFormat dinhDangTien = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));

    private HoaDon hoaDon;
    private BaoGiaSuaChua baoGia;
    private double tongTienCong;
    private double tongTienPhuTung;
    private double tongHienTai;
    private String maQr;
    private int phienBanQr;
    private boolean daGuiBanInSapo;

    public ChiTietHoaDonController(ChiTietHoaDon view, String maHD, String maPhieu, DieuHuongHoaDon dieuHuong) {
        this.view = view;
        this.maHD = maHD;
        this.maPhieu = maPhieu;
        this.dieuHuong = dieuHuong;
        view.setTieuDe(maHD != null ? "Chi tiết hóa đơn — " + maHD : "Lập hóa đơn — " + maPhieu);
        view.setHienThi(false, false, false, false, false, false);
        view.getBtnQuayLai().addActionListener(e -> dieuHuong.moDanhSachHoaDon());
        taiDuLieu();
    }

    /** Tiền khách đưa: số nguyên, cho phép dấu chấm ngăn cách hàng nghìn. */
    public static double docTien(String chuoi) {
        try {
            return FormatUtil.parseCurrency(chuoi);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Tiền khách đưa phải là số, ví dụ 1.500.000.");
        }
    }

    private static final class DuLieu {
        HoaDon hoaDon;
        BaoGiaSuaChua baoGia;
        /** Khuyến mãi đầy đủ (có tên) của báo giá đã chốt; null khi báo giá không có khuyến mãi. */
        KhuyenMai khuyenMaiBaoGia;
        PhieuTiepNhanVaSuaChua phieu;
        List<ChiTietSuaChua_DichVu> dichVu;
        List<ChiTietSuaChua_PhuTung> phuTung;
        List<KhuyenMai> khuyenMai = new ArrayList<>();
        List<Thue> thue = new ArrayList<>();
        String maDuDoan;
        String loi;
    }

    private void taiDuLieu() {
        new SwingWorker<DuLieu, Void>() {
            @Override
            protected DuLieu doInBackground() throws Exception {
                DuLieu d = new DuLieu();
                String ma = maPhieu;
                if (maHD != null) {
                    d.hoaDon = dao.findById(maHD);
                    if (d.hoaDon == null) {
                        d.loi = "Hóa đơn " + maHD + " không còn tồn tại.";
                        return d;
                    }
                    ma = d.hoaDon.getPhieu().getMaPhieuTNSC();
                }
                d.phieu = dao.findThongTinPhieu(ma);
                if (d.phieu == null) {
                    d.loi = "Phiếu " + ma + " không còn tồn tại.";
                    return d;
                }
                if (maHD == null) {
                    if (d.phieu.getTrangThai() != TrangThaiPhieu.HOAN_THANH || d.phieu.isChiKiemTra()
                            || NghiepVuPhieu.choKhachChot(d.phieu) || dao.coHoaDonHieuLuc(ma)) {
                        d.loi = "Phiếu " + ma + " chưa hoàn thành hoặc đã có hóa đơn.";
                        return d;
                    }
                    d.baoGia = new BaoGiaSuaChua_Dao().timDaChot(ma);
                    if (d.baoGia == null) {
                        d.khuyenMai = dao.findKhuyenMaiHopLe();
                        d.thue = new Thue_Dao().findAll();
                    } else if (d.baoGia.maKM() != null) {
                        d.khuyenMaiBaoGia = new KhuyenMai_Dao().findById(d.baoGia.maKM());
                    }
                    d.maDuDoan = dao.duDoanMaHD();
                }
                d.dichVu = dao.findDichVu(ma);
                d.phuTung = dao.findPhuTung(ma);
                return d;
            }

            @Override
            protected void done() {
                try {
                    DuLieu d = get();
                    if (d.loi != null) {
                        JOptionPane.showMessageDialog(view, d.loi, "Hóa đơn", JOptionPane.WARNING_MESSAGE);
                        dieuHuong.moDanhSachHoaDon();
                        return;
                    }
                    hienDuLieu(d);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(view, "Không thể tải dữ liệu hóa đơn.\n" + ex.getMessage(),
                            "Lỗi dữ liệu", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void hienDuLieu(DuLieu d) {
        hoaDon = d.hoaDon;
        baoGia = d.baoGia;
        Xe xe = d.phieu.getXe();
        KhachHang kh = xe.getKhachHang();
        view.setThongTin(
                new String[] {kh.getHoTen() + " (" + kh.getMaKH() + " — " + kh.getLoaiKhachHang() + ")",
                    "SĐT: " + kh.getSoDienThoai(), "Địa chỉ: " + rong(kh.getDiaChi()), "Email: " + rong(kh.getEmail())},
                new String[] {"Biển số: " + xe.getBienSo(), FormatUtil.moTaXeDayDu(xe), "VIN: " + rong(xe.getSoVIN()),
                    "Mã phiếu: " + d.phieu.getMaPhieuTNSC()},
                new String[] {
                    "Ngày lập: " + (hoaDon == null || hoaDon.getNgayLap() == null ? "—"
                            : hoaDon.getNgayLap().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))),
                    "Hình thức: " + (hoaDon == null ? "—" : hoaDon.getHinhThucThanhToan()),
                    "Mã khuyến mãi: " + (hoaDon == null ? "—" : rong(hoaDon.getKhuyenMai() == null ? null : hoaDon.getKhuyenMai().getMaKM()))},
                hoaDon == null ? null : hoaDon.getTrangThaiThanhToan().getText());
        view.setChiTiet(dongDichVu(d.dichVu), dongPhuTung(d.phuTung));
        if (hoaDon == null) {
            hienCheDoLap(d);
        } else {
            view.getBtnInSapo().setVisible(true);
            view.getBtnInSapo().addActionListener(e -> inSapo(d));
            hienCheDoXem();
        }
    }

    private void inSapo(DuLieu d) {
        JButton nutIn = view.getBtnInSapo();
        if (daGuiBanInSapo) {
            daGuiBanInSapo = false;
            nutIn.setText("In SAPO G8");
            view.hienTrangThaiIn(null);
            return;
        }
        nutIn.setEnabled(false);
        view.hienTrangThaiIn("Đang gửi một bản đến SAPO G8…");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws IOException {
                InHoaDonSapoG8.in(d.hoaDon, d.phieu, d.dichVu, d.phuTung);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    daGuiBanInSapo = true;
                    nutIn.setText("Đã lấy bản in");
                    view.hienTrangThaiIn("Đã gửi 1 bản. Lấy giấy rồi bấm xác nhận nếu muốn in lại.");
                } catch (ExecutionException ex) {
                    view.hienTrangThaiIn("Kiểm tra hàng đợi và khe ra giấy trước khi thử lại.");
                    JOptionPane.showMessageDialog(view, ex.getCause().getMessage(),
                            "Lỗi in SAPO G8", JOptionPane.ERROR_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    view.hienTrangThaiIn("Chưa xác nhận được lệnh in. Kiểm tra hàng đợi trước khi thử lại.");
                } finally {
                    Timer doi = new Timer(1200, e -> nutIn.setEnabled(true));
                    doi.setRepeats(false);
                    doi.start();
                }
            }
        }.execute();
    }

    private static String rong(String s) {
        return s == null || s.trim().isEmpty() ? "—" : s;
    }

    private List<Object[]> dongDichVu(List<ChiTietSuaChua_DichVu> nguon) {
        List<Object[]> dong = new ArrayList<>();
        for (ChiTietSuaChua_DichVu d : nguon) {
            tongTienCong += d.getTienCongThucTe();
            dong.add(new Object[] {d.getDichVu().getTenDichVu(), d.getDichVu().getMaDichVu(), d.getThoHienThi(),
                d.getTrangThaiTienDo().getText(), tien(d.getTienCongThucTe())});
        }
        return dong;
    }

    private List<Object[]> dongPhuTung(List<ChiTietSuaChua_PhuTung> nguon) {
        List<Object[]> dong = new ArrayList<>();
        for (ChiTietSuaChua_PhuTung d : nguon) {
            double thanhTien = NghiepVuHoaDon.thanhTien(d);
            tongTienPhuTung += thanhTien;
            dong.add(new Object[] {d.getPhuTung().getTenPhuTung(), d.getPhuTung().getMaSKU(), d.getSoLuongSuDung(),
                tien(d.getGiaBanThucTe()), tien(thanhTien)});
        }
        return dong;
    }

    private String tien(Object soTien) {
        return dinhDangTien.format(soTien) + "đ";
    }

    private void hienCheDoLap(DuLieu d) {
        maQr = d.maDuDoan;
        view.getBtnIn().setEnabled(false);
        view.getCboKhuyenMai().addItem(null);
        for (KhuyenMai km : d.khuyenMai) {
            view.getCboKhuyenMai().addItem(km);
        }
        for (Thue t : d.thue) {
            view.getCboThue().addItem(t);
            if (THUE_MAC_DINH.equals(t.getMaThue())) {
                view.getCboThue().setSelectedItem(t);
            }
        }
        view.getCboHinhThuc().addItem(HinhThucThanhToan.TIEN_MAT);
        view.getCboHinhThuc().addItem(HinhThucThanhToan.CHUYEN_KHOAN);
        if (NghiepVuHoaDon.duocThanhToanBang(d.phieu.getXe().getKhachHang(), HinhThucThanhToan.CONG_NO)) {
            view.getCboHinhThuc().addItem(HinhThucThanhToan.CONG_NO);
        }
        // Mặc định chọn khuyến mãi giảm nhiều nhất; nhân viên vẫn đổi hoặc bỏ chọn được.
        if (baoGia == null) {
            view.getCboKhuyenMai().setSelectedItem(NghiepVuHoaDon.khuyenMaiTotNhat(d.khuyenMai, tongTienCong, tongTienPhuTung));
        } else {
            view.getCboThue().addItem(baoGia.thue());
            if (baoGia.maKM() != null) {
                // Lấy khuyến mãi đầy đủ để ô hiện cả tên; chỉ còn mã khi khuyến mãi đã bị xóa khỏi danh mục.
                KhuyenMai km = d.khuyenMaiBaoGia != null ? d.khuyenMaiBaoGia : new KhuyenMai(baoGia.maKM());
                view.getCboKhuyenMai().addItem(km);
                view.getCboKhuyenMai().setSelectedItem(km);
            }
            view.getCboKhuyenMai().setEnabled(false);
            view.getCboThue().setEnabled(false);
        }
        view.getCboKhuyenMai().addActionListener(e -> tinhLaiXemTruoc());
        view.getCboThue().addActionListener(e -> tinhLaiXemTruoc());
        ganSuKienThanhToan();
        view.getBtnXacNhan().addActionListener(e -> luuHoaDon());
        view.getBtnGhiCongNo().addActionListener(e -> luuHoaDon());
        tinhLaiXemTruoc();
    }

    private void hienCheDoXem() {
        tongHienTai = hoaDon.getTongThanhToan();
        maQr = hoaDon.getMaHD();
        view.getBtnIn().addActionListener(e -> NghiepVuHoaDon.inHoaDon(view, hoaDon.getMaHD()));
        hienTongHop(hoaDon.getTongTienCong(), hoaDon.getTongTienPhuTung(), hoaDon.getTongTienGiam(),
                hoaDon.getThue() == null ? 0 : hoaDon.getThue().getThueSuat(), hoaDon.getTongTienVAT(), hoaDon.getTongThanhToan());

        TrangThaiHoaDon trangThai = hoaDon.getTrangThaiThanhToan();
        if (trangThai == TrangThaiHoaDon.CONG_NO) {
            view.getCboHinhThuc().addItem(HinhThucThanhToan.TIEN_MAT);
            view.getCboHinhThuc().addItem(HinhThucThanhToan.CHUYEN_KHOAN);
            ganSuKienThanhToan();
            view.getBtnXacNhan().addActionListener(e -> thuCongNo());
            view.getBtnHuy().addActionListener(e -> huyHoaDon());
            capNhatTheoHinhThuc();
            return;
        }
        // Đã thanh toán hoặc đã hủy: chỉ xem; đã thanh toán vẫn được hủy khi xe chưa bàn giao.
        boolean daHuy = trangThai == TrangThaiHoaDon.DA_HUY;
        view.getCboHinhThuc().addItem(hoaDon.getHinhThucThanhToan());
        view.getCboHinhThuc().setEnabled(false);
        view.hienChuQr("VietQR\n" + tien(tongHienTai));
        view.getTxtLyDoHuy().setText(daHuy ? hoaDon.getLyDoHuy() : "");
        view.getTxtLyDoHuy().setEditable(!daHuy);
        view.setHienThi(false, false, true, false, !daHuy, false);
        if (!daHuy) {
            view.getBtnHuy().addActionListener(e -> huyHoaDon());
        }
    }

    private void ganSuKienThanhToan() {
        view.getCboHinhThuc().addActionListener(e -> capNhatTheoHinhThuc());
        view.getTxtTienKhachDua().getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { capNhatTienThua(); }
            @Override public void removeUpdate(DocumentEvent e) { capNhatTienThua(); }
            @Override public void changedUpdate(DocumentEvent e) { capNhatTienThua(); }
        });
    }

    /** Chỉ để xem trước; số tiền thật được tính lại khi lưu. */
    private void tinhLaiXemTruoc() {
        Thue thue = (Thue) view.getCboThue().getSelectedItem();
        PhieuTiepNhanVaSuaChua phieu = new PhieuTiepNhanVaSuaChua(maPhieu);
        HinhThucThanhToan hinhThuc = (HinhThucThanhToan) view.getCboHinhThuc().getSelectedItem();
        HoaDon xemTruoc = baoGia == null
                ? NghiepVuHoaDon.tinhHoaDon(phieu, (KhuyenMai) view.getCboKhuyenMai().getSelectedItem(), thue,
                        hinhThuc, tongTienCong, tongTienPhuTung)
                : NghiepVuHoaDon.tuBaoGia(phieu, baoGia, hinhThuc);
        tongHienTai = xemTruoc.getTongThanhToan();
        hienTongHop(xemTruoc.getTongTienCong(), xemTruoc.getTongTienPhuTung(), xemTruoc.getTongTienGiam(),
                thue == null ? 0 : thue.getThueSuat(), xemTruoc.getTongTienVAT(), tongHienTai);
        capNhatTheoHinhThuc();
    }

    private void hienTongHop(double cong, double phuTung, double giam, double thueSuat, double vat, double tong) {
        view.setTongHop(tien(cong), tien(phuTung), tien(cong + phuTung), "− " + tien(giam),
                "VAT (" + dinhDangTien.format(thueSuat) + "%)", tien(vat), tien(tong));
    }

    private void capNhatTheoHinhThuc() {
        HinhThucThanhToan hinhThuc = (HinhThucThanhToan) view.getCboHinhThuc().getSelectedItem();
        boolean ghiNo = hinhThuc == HinhThucThanhToan.CONG_NO;
        boolean dangLap = hoaDon == null;
        view.setHienThi(dangLap, hinhThuc == HinhThucThanhToan.TIEN_MAT, !dangLap, ghiNo, !dangLap, !ghiNo);
        capNhatTienThua();
        if (hinhThuc == HinhThucThanhToan.CHUYEN_KHOAN) {
            taiQr();
        } else {
            phienBanQr++;
            view.hienChuQr("VietQR\n" + tien(tongHienTai));
        }
    }

    private void capNhatTienThua() {
        try {
            double thua = docTien(view.getTxtTienKhachDua().getText()) - tongHienTai;
            view.setTienThua(thua >= 0 ? "Tiền thừa trả lại: " + tien(thua) : "Còn thiếu: " + tien(-thua));
        } catch (IllegalArgumentException ex) {
            view.setTienThua(null);
        }
    }

    private void taiQr() {
        int phienBan = ++phienBanQr;
        double soTien = tongHienTai;
        view.hienChuQr("Đang tải mã QR...");
        new SwingWorker<Image, Void>() {
            @Override
            protected Image doInBackground() throws Exception {
                BufferedImage anh = VietQRUtil.taiAnh(VietQRUtil.taoUrl(soTien, maQr));
                int cao = anh.getHeight() * CO_QR / anh.getWidth();
                return anh.getScaledInstance(CO_QR, cao, Image.SCALE_SMOOTH);
            }

            @Override
            protected void done() {
                if (phienBan != phienBanQr) {
                    return;
                }
                try {
                    view.hienQr(get());
                } catch (Exception ex) {
                    // Không có mạng vẫn thu được tiền: hiện thông tin để khách chuyển tay.
                    view.hienChuQr("Không tải được mã QR.\nSTK: " + VietQRUtil.SO_TAI_KHOAN + "\nBIN: " + VietQRUtil.MA_BIN
                            + "\n" + VietQRUtil.TEN_TAI_KHOAN + "\nSố tiền: " + tien(soTien) + "\nNội dung: " + maQr);
                }
            }
        }.execute();
    }

    /** Đọc tiền khách đưa khi trả tiền mặt; trả về null và báo lỗi nếu không hợp lệ. */
    private Double docTienKhachDua() {
        try {
            double dua = docTien(view.getTxtTienKhachDua().getText());
            if (dua < tongHienTai) {
                view.hienLoi("Tiền khách đưa phải từ " + tien(tongHienTai) + " trở lên.");
                return null;
            }
            return dua;
        } catch (IllegalArgumentException ex) {
            view.hienLoi(ex.getMessage());
            return null;
        }
    }

    private void luuHoaDon() {
        HinhThucThanhToan hinhThuc = (HinhThucThanhToan) view.getCboHinhThuc().getSelectedItem();
        Thue thue = (Thue) view.getCboThue().getSelectedItem();
        if (thue == null) {
            view.hienLoi("Vui lòng chọn loại thuế.");
            return;
        }
        Double dua = null;
        if (hinhThuc == HinhThucThanhToan.TIEN_MAT) {
            dua = docTienKhachDua();
            if (dua == null) {
                return;
            }
        }
        KhuyenMai km = (KhuyenMai) view.getCboKhuyenMai().getSelectedItem();
        try {
            String ma = NghiepVuHoaDon.lapHoaDon(maPhieu, km == null ? null : km.getMaKM(), thue.getMaThue(), hinhThuc, dua,
                    PhienDangNhap.getHienTai().getMaNV());
            JOptionPane.showMessageDialog(view, "Đã lập hóa đơn " + ma + ".");
            dieuHuong.moChiTietHoaDon(ma);
        } catch (IllegalArgumentException | SQLException ex) {
            view.hienLoi(null);
            JOptionPane.showMessageDialog(view, ex.getMessage(), "Không thể lập hóa đơn", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void thuCongNo() {
        HinhThucThanhToan hinhThuc = (HinhThucThanhToan) view.getCboHinhThuc().getSelectedItem();
        Double dua = null;
        if (hinhThuc == HinhThucThanhToan.TIEN_MAT) {
            dua = docTienKhachDua();
            if (dua == null) {
                return;
            }
        }
        try {
            NghiepVuHoaDon.thuCongNo(hoaDon.getMaHD(), hinhThuc, dua, PhienDangNhap.getHienTai().getTenDangNhap());
            dieuHuong.moChiTietHoaDon(hoaDon.getMaHD());
        } catch (IllegalArgumentException | SQLException ex) {
            JOptionPane.showMessageDialog(view, ex.getMessage(), "Không thể thanh toán", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void huyHoaDon() {
        String lyDo = view.getTxtLyDoHuy().getText();
        if (lyDo.trim().isEmpty()) {
            view.hienLoi("Vui lòng nhập lý do hủy.");
            return;
        }
        int chon = JOptionPane.showConfirmDialog(view, "Hủy hóa đơn " + hoaDon.getMaHD() + "? Phụ tùng không được hoàn lại kho.",
                "Xác nhận hủy hóa đơn", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (chon != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            NghiepVuHoaDon.huyHoaDon(hoaDon.getMaHD(), lyDo, PhienDangNhap.getHienTai().getTenDangNhap());
            dieuHuong.moChiTietHoaDon(hoaDon.getMaHD());
        } catch (IllegalArgumentException | SQLException ex) {
            JOptionPane.showMessageDialog(view, ex.getMessage(), "Không thể hủy hóa đơn", JOptionPane.WARNING_MESSAGE);
        }
    }

}
