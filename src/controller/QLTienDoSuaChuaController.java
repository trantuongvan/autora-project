package controller;

import dao.PhieuTiepNhanVaSuaChua_Dao;
import dao.PhieuYeuCauXuatKho_Dao;
import dao.PhuTung_Dao;
import dao.TienDoSuaChua_Dao;
import entity.*;
import gui.QLTienDoSuaChua;
import gui.TrangChuKyThuatVien;
import util.FormatUtil;
import util.PhienDangNhap;
import util.UIComponents;
import util.UIConstants;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class QLTienDoSuaChuaController {

    private final QLTienDoSuaChua view;
    private final TienDoSuaChua_Dao tienDoDao;
    private final PhieuTiepNhanVaSuaChua_Dao phieuDao;
    private final PhuTung_Dao phuTungDao;
    private final PhieuYeuCauXuatKho_Dao yeuCauDao;
    private final BaoGiaSuaChuaController baoGiaController = new BaoGiaSuaChuaController();

    private NhanVien kyThuatVienHienTai;
    private String tabTrangThaiDangChon = "Chưa xong";
    private List<PhieuTiepNhanVaSuaChua> danhSachPhieu = new ArrayList<>();
    private final List<ChiTietSuaChua_DichVu> hangMucSuaHienThi = new ArrayList<>();
    private PhieuTiepNhanVaSuaChua phieuDangChon;
    private boolean daTai;

    private final List<ChiTietYeuCauXuatKho> danhSachPhuTungYeuCau = new ArrayList<>();
    private final List<JTextField> danhSachOInputSoLuong = new ArrayList<>();

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DecimalFormat KM_FMT = new DecimalFormat("#,###");

    public QLTienDoSuaChuaController(QLTienDoSuaChua view) {
        this.view = view;
        this.tienDoDao = new TienDoSuaChua_Dao();
        this.phieuDao = new PhieuTiepNhanVaSuaChua_Dao();
        this.phuTungDao = new PhuTung_Dao();
        this.yeuCauDao = new PhieuYeuCauXuatKho_Dao();

        initKyThuatVien();
        initController();
        UIComponents.boLocMacDinhKhiTim(view.getTxtTimPhieu(), () -> view.getBtnLocTrangThai()[1].doClick());
        UIComponents.tuTaiLai(this::taiLai, view.getTxtTimPhieu());
        UIComponents.tuTaiLai(this::taiLai, view.getBtnLocTrangThai());
        loadDanhSachPhieu(null);
    }

    private void initKyThuatVien() {
        try {
            kyThuatVienHienTai = new dao.NhanVien_Dao().findById(util.PhienDangNhap.getHienTai().getMaNV());
            if (kyThuatVienHienTai != null) {
                view.capNhatThongTinKTVHeader(kyThuatVienHienTai.getHoTen());
                view.setCaLamViec(kyThuatVienHienTai.getCaLamViec());
            }
        } catch (SQLException ex) {
            util.UIComponents.baoLoiCsdl(view, ex);
        }
    }

    private void initController() {
        view.getBtnMenuTrangChu().addActionListener(e -> dieuHuongVeTrangChu());
        view.getBtnMenuTienDo().addActionListener(e -> {
            view.hienThiManHinh(QLTienDoSuaChua.CARD_TIEN_DO);
            taiLai(phieuDangChon != null ? phieuDangChon.getMaPhieuTNSC() : null);
        });

        view.getBtnDangXuat().addActionListener(e -> {
            int cf = JOptionPane.showConfirmDialog(view, "Bạn có chắc chắn muốn đăng xuất?",
                    "Xác nhận đăng xuất", JOptionPane.YES_NO_OPTION);
            if (cf == JOptionPane.YES_OPTION) {
                Window w = SwingUtilities.getWindowAncestor(view);
                if (w != null) w.dispose();
            }
        });

        // 1. Tìm kiếm phiếu sửa chữa
        view.getBtnTaiDuLieu().addActionListener(e ->
                loadDanhSachPhieu(phieuDangChon != null ? phieuDangChon.getMaPhieuTNSC() : null, true));
        view.getTxtTimPhieu().addActionListener(e -> loadDanhSachPhieu(phieuDangChon != null ? phieuDangChon.getMaPhieuTNSC() : null));

        // 2. Các nút pill lọc trạng thái
        JButton[] pills = view.getBtnLocTrangThai();
        String[] tenTabs = view.getCacTabLoc();
        for (int i = 0; i < pills.length; i++) {
            final int idx = i;
            pills[i].addActionListener(e -> {
                tabTrangThaiDangChon = tenTabs[idx];
                for (int j = 0; j < pills.length; j++) {
                    view.capNhatStyleNutPill(pills[j], j == idx);
                }
            });
        }

        // 4. Click đúp vào dòng hạng mục dịch vụ để đổi nhanh trạng thái hạng mục
        view.getTblHangMuc().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && phieuDangChon != null) {
                    capNhatHangMucDangChon();
                }
            }
        });


        // Thao tác kiểm tra xe và cập nhật tiến độ từng hạng mục.
        view.getBtnCapNhatHangMuc().addActionListener(e -> capNhatHangMucDangChon());
        view.getTblHangMuc().getSelectionModel().addListSelectionListener(e ->
                view.getBtnCapNhatHangMuc().setEnabled(view.getBtnCapNhatHangMuc().isVisible()
                        && view.getTblHangMuc().getSelectedRow() >= 0));
        view.getBtnKiemTra().addActionListener(e -> capNhatBuocKiemTra());
        view.getBtnThemHangMuc().addActionListener(e -> themHangMucSauKiemTra());

        // 6. Nút "Yêu cầu phụ tùng" -> Chuyển sang màn hình Lập phiếu yêu cầu phụ tùng
        view.getBtnMoYeuCauPhuTung().addActionListener(e -> moManHinhLapPhieuYeuCau());

        // 7. Nút "← Quay lại" từ màn hình Lập phiếu yêu cầu phụ tùng về Quản lý tiến độ
        view.getBtnQuayLai().addActionListener(e -> {
            view.hienThiManHinh(QLTienDoSuaChua.CARD_TIEN_DO);
            taiLai(phieuDangChon != null ? phieuDangChon.getMaPhieuTNSC() : null);
        });

        // 8. Nút "+ Thêm phụ tùng" & nhấn Enter trên ô tìm kiếm phụ tùng
        view.getBtnThemPhuTung().addActionListener(e -> moPopupChonPhuTung(view.getTxtTimPhuTung().getText()));
        view.getTxtTimPhuTung().addActionListener(e -> moPopupChonPhuTung(view.getTxtTimPhuTung().getText()));

        // 9. Nút "Gửi yêu cầu"
        view.getBtnGuiYeuCau().addActionListener(e -> xuLyGuiYeuCauPhuTung());
    }

    private void dieuHuongVeTrangChu() {
        Window w0 = SwingUtilities.getWindowAncestor(view);
        if (w0 instanceof gui.GiaoDienChinh) {
            ((gui.GiaoDienChinh) w0).moCard("TRANG_CHU_KTV");
            return;
        }
        Container parent = view.getParent();
        if (parent != null && parent.getLayout() instanceof CardLayout) {
            ((CardLayout) parent.getLayout()).show(parent, "TRANG_CHU_KTV");
            return;
        }
        Window w = SwingUtilities.getWindowAncestor(view);
        if (w instanceof JFrame) {
            JFrame frame = (JFrame) w;
            frame.setContentPane(TrangChuKyThuatVien.createPanel());
            frame.revalidate();
            frame.repaint();
        }
    }


    /** Tải lại và giữ phiếu đang chọn nếu phiếu còn trong danh sách. */
    public void taiLai() {
        taiLai(phieuDangChon != null ? phieuDangChon.getMaPhieuTNSC() : null);
    }

    /** Sau khi dữ liệu đổi: chỉ làm mới khi danh sách đã được tải. */
    private void taiLai(String maPhieuCanChon) {
        if (daTai) {
            loadDanhSachPhieu(maPhieuCanChon);
        }
    }

    public void loadDanhSachPhieu(String maPhieuCanChon) {
        loadDanhSachPhieu(maPhieuCanChon, false);
    }

    private void loadDanhSachPhieu(String maPhieuCanChon, boolean giuPhieuSauKhiLuu) {
        daTai = true;
        try {
            String kw = view.getTxtTimPhieu().getText();
            danhSachPhieu = NghiepVuPhieu.timPhieuDuocGiao(util.PhienDangNhap.maKyThuatVienDeLoc(), kw, tabTrangThaiDangChon);

            PhieuTiepNhanVaSuaChua chon = null;
            if (maPhieuCanChon != null) {
                for (PhieuTiepNhanVaSuaChua p : danhSachPhieu) {
                    if (p.getMaPhieuTNSC().equalsIgnoreCase(maPhieuCanChon)) {
                        chon = p;
                        break;
                    }
                }
            }
            if (chon == null && giuPhieuSauKhiLuu && !"Tất cả".equals(tabTrangThaiDangChon)) {
                chonTabTatCa();
                loadDanhSachPhieu(maPhieuCanChon);
                return;
            }
            if (chon == null && !danhSachPhieu.isEmpty()) {
                chon = danhSachPhieu.get(0);
            }
            phieuDangChon = chon;
            veDanhSachThePhieu();
            hienThiChiTietPhieu(phieuDangChon);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(view, "Lỗi tải danh sách phiếu sửa chữa: " + ex.getMessage(),
                    "Lỗi CSDL", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void veDanhSachThePhieu() {
        JPanel container = view.getPnlDanhSachPhieu();
        container.removeAll();

        if (danhSachPhieu.isEmpty()) {
            JLabel lblTrong = UIComponents.label("Không có phiếu sửa chữa phù hợp.", UIConstants.FONT_BODY, UIConstants.TEXT_MUTED);
            lblTrong.setBorder(new EmptyBorder(20, 12, 20, 12));
            container.add(lblTrong);
        } else {
            for (PhieuTiepNhanVaSuaChua p : danhSachPhieu) {
                boolean isSelected = phieuDangChon != null && p.getMaPhieuTNSC().equals(phieuDangChon.getMaPhieuTNSC());
                JPanel cardItem = view.taoThePhieuItem(p, NghiepVuPhieu.trangThaiHienThiKTV(p), isSelected);
                cardItem.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        phieuDangChon = p;
                        view.getPnlHopLoiTrangThai().setVisible(false);
                        veDanhSachThePhieu();
                        hienThiChiTietPhieu(p);
                    }
                });
                container.add(cardItem);
                container.add(Box.createVerticalStrut(10));
            }
        }
        container.revalidate();
        container.repaint();
    }

    private void hienThiChiTietPhieu(PhieuTiepNhanVaSuaChua p) {
        hangMucSuaHienThi.clear();
        view.getModelHangMuc().setRowCount(0);
        view.getBtnCapNhatHangMuc().setVisible(false);
        view.getPnlHopLoiTrangThai().setVisible(false);
        view.anPhuTungDeXuat();

        if (p == null) {
            view.getLblMaPhieuChiTiet().setText("Chưa chọn phiếu");
            view.getBadgeTrangThaiPhieu().set("Trống", UIConstants.TEXT_MUTED);
            view.getThanhTienDo().setPercent(0);
            view.hienTienDoSua("");
            view.getLblValBienSo().setText("---");
            view.getLblValXe().setText("---");
            view.getLblValKhachHang().setText("---");
            view.getLblValTiepNhan().setText("---");
            view.getLblValDuKien().setText("---");
            view.getLblValSoKm().setText("---");
            view.getLblValNhienLieu().setText("---");
            view.getLblValYeuCau().setText("---");
            view.getBtnMoYeuCauPhuTung().setEnabled(false);
            view.hienBuocKiemTra(null, "", "", false, false);
            view.hienHangMucSua(false);
            return;
        }

        view.getLblMaPhieuChiTiet().setText(p.getMaPhieuTNSC());

        String tt = NghiepVuPhieu.trangThaiHienThiKTV(p);
        int pct = NghiepVuPhieu.phanTramTienDo(p);
        String badgeText = NghiepVuPhieu.giaiDoanHienThi(p) == TrangThaiPhieu.DANG_SUA ? (tt + " • " + pct + "%") : tt;
        view.getBadgeTrangThaiPhieu().set(badgeText, view.mauTrangThai(tt));
        view.getThanhTienDo().setPercent(pct);
        int tongSua = NghiepVuPhieu.soHangMucSua(p, false);
        boolean choKho = p.isDaChotBaoGia() && p.getTrangThai() == TrangThaiPhieu.CHO_PHU_TUNG;
        view.hienTienDoSua(choKho ? "Chờ thủ kho xuất đủ phụ tùng đã chốt"
                : (tongSua == 0 ? "Chưa có hạng mục sửa chữa"
                        : NghiepVuPhieu.soHangMucSua(p, true) + "/" + tongSua + " hạng mục sửa đã hoàn thành"));

        view.getLblValBienSo().setText(p.getXe().getBienSo());
        view.getLblValXe().setText(p.getThongTinXeNgan());
        view.getLblValKhachHang().setText(p.getXe().getKhachHang().getHoTen());
        view.getLblValTiepNhan().setText(p.getThoiGianTiepNhan() != null ? p.getThoiGianTiepNhan().format(DT_FMT) : "---");
        view.getLblValDuKien().setText(p.getThoiGianDuKien() != null ? p.getThoiGianDuKien().format(DT_FMT) : "---");
        view.getLblValSoKm().setText(KM_FMT.format(p.getSoKm()) + " km");
        view.getLblValNhienLieu().setText(Math.round(p.getMucNhienLieu()) + "%");
        view.getLblValYeuCau().setText(p.getYeuCauBanDau().isEmpty() ? "Kiểm tra tổng quát" : p.getYeuCauBanDau());

        ChiTietSuaChua_DichVu kiemTra = NghiepVuPhieu.dongKiemTra(p);
        String maKtv = PhienDangNhap.maKyThuatVienDeLoc();
        for (ChiTietSuaChua_DichVu ct : p.getDanhSachDichVu()) {
            if (ct == kiemTra) {
                continue;
            }
            hangMucSuaHienThi.add(ct);
            view.getModelHangMuc().addRow(new Object[]{
                    ct.getDichVu().getTenDichVu(),
                    tenKtvDuocGiao(ct.getKyThuatVien(), maKtv),
                    ct.getTrangThaiTienDo(),
                    ct.getTrangThaiTienDo()
            });
        }

        view.hienHangMucSua(!hangMucSuaHienThi.isEmpty());

        boolean daThanhToan = true;
        try {
            daThanhToan = tienDoDao.isPhieuDaThanhToan(p.getMaPhieuTNSC());
        } catch (SQLException ex) {
            util.UIComponents.baoLoiCsdl(view, ex);
        }
        boolean choChot = NghiepVuPhieu.choKhachChot(p);
        boolean deXuat = choChot && duocDeXuatPhuTung(p, kiemTra);
        view.getBtnMoYeuCauPhuTung().setText(choChot ? "Đề xuất phụ tùng"
                : (p.isCanBaoGia() ? "Xem yêu cầu xuất kho" : "Yêu cầu phụ tùng"));
        view.getBtnMoYeuCauPhuTung().setEnabled(!daThanhToan
                && (deXuat || p.isDaChotBaoGia() || !p.isCanBaoGia() && p.getTrangThai() != TrangThaiPhieu.HOAN_THANH));
        if (choChot && p.getTrangThai() != TrangThaiPhieu.DA_HUY) {
            taiPhuTungDeXuat(p.getMaPhieuTNSC());
        }
        hienBuocKiemTra(p, kiemTra, daThanhToan);
        view.getBtnCapNhatHangMuc().setVisible(!daThanhToan && !hangMucSuaHienThi.isEmpty()
                && !choChot && !choKho && !NghiepVuPhieu.dangChoKiemTra(p));
        view.getBtnCapNhatHangMuc().setEnabled(false);
    }

    private void taiPhuTungDeXuat(String maPhieu) {
        try {
            view.hienPhuTungDeXuat(baoGiaController.docPhuTungDuKien(maPhieu), null);
        } catch (SQLException ex) {
            view.hienPhuTungDeXuat(List.of(), "Không tải được phụ tùng đề xuất. Hãy làm mới phiếu.");
        }
    }

    private boolean duocDeXuatPhuTung(PhieuTiepNhanVaSuaChua phieu, ChiTietSuaChua_DichVu kiemTra) {
        if (PhienDangNhap.getHienTai().getVaiTro() == VaiTro.CHU_CUA_HANG) {
            return phieu.getTrangThai() != TrangThaiPhieu.DA_HUY;
        }
        String maKtv = PhienDangNhap.maKyThuatVienDeLoc();
        if (maKtv.isEmpty()) {
            return false;
        }
        if (kiemTra != null) {
            return kiemTra.getTrangThaiTienDo() == TrangThaiTienDo.DANG_SUA
                    && kiemTra.getKyThuatVien() != null && maKtv.equals(kiemTra.getKyThuatVien().getMaNV());
        }
        return phieu.getTrangThai() == TrangThaiPhieu.CHO_BAO_GIA && phieu.getDanhSachDichVu().stream()
                .anyMatch(d -> d.getKyThuatVien() != null && maKtv.equals(d.getKyThuatVien().getMaNV()));
    }

    private void hienBuocKiemTra(PhieuTiepNhanVaSuaChua p, ChiTietSuaChua_DichVu kiemTra, boolean khoa) {
        if (kiemTra == null) {
            view.hienBuocKiemTra(null, "", "", false, false);
            return;
        }
        TrangThaiTienDo tienDo = kiemTra.getTrangThaiTienDo();
        boolean duocSua = (!p.isCanBaoGia() || kiemTra.getKyThuatVien() != null)
                && NghiepVuPhieu.duocDoiHangMuc(kiemTra, PhienDangNhap.maKyThuatVienDeLoc());
        boolean dangKiemTra = tienDo == TrangThaiTienDo.DANG_SUA;
        String huongDan;
        if (tienDo == TrangThaiTienDo.HOAN_THANH) {
            huongDan = "Kỹ thuật viên đã hoàn tất kiểm tra xe.";
        } else if (khoa) {
            huongDan = "Phiếu đang ở chế độ chỉ xem.";
        } else if (!duocSua) {
            huongDan = kiemTra.getKyThuatVien() == null ? "Chờ lễ tân phân công KTV kiểm tra."
                    : "Chỉ kỹ thuật viên được giao kiểm tra xe mới cập nhật được bước này.";
        } else if (dangKiemTra) {
            huongDan = "Thêm các hạng mục cần sửa trước khi kết thúc kiểm tra.";
        } else {
            huongDan = "Bấm Bắt đầu kiểm tra để ghi nhận các hạng mục cần sửa.";
        }
        String nguoiKiemTra = tenKtvDuocGiao(kiemTra.getKyThuatVien(), PhienDangNhap.maKyThuatVienDeLoc());
        view.hienBuocKiemTra(NghiepVuPhieu.nhanKiemTra(tienDo), nguoiKiemTra, huongDan,
                !khoa && duocSua && NghiepVuPhieu.dangChoKiemTra(p), dangKiemTra);
    }

    private void capNhatBuocKiemTra() {
        if (phieuDangChon == null) return;
        PhieuTiepNhanVaSuaChua phieuKiemTra = phieuDangChon;
        ChiTietSuaChua_DichVu kiemTra = NghiepVuPhieu.dongKiemTra(phieuKiemTra);
        if (kiemTra == null) return;
        TrangThaiTienDo cu = kiemTra.getTrangThaiTienDo();
        if (cu == TrangThaiTienDo.DANG_SUA && hangMucSuaHienThi.isEmpty()
                && JOptionPane.showConfirmDialog(view, "Xác nhận xe không cần sửa sau khi kiểm tra?",
                        "Kết thúc kiểm tra", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        String ketQua = null;
        if (cu == TrangThaiTienDo.DANG_SUA && phieuKiemTra.isCanBaoGia()) {
            ketQua = JOptionPane.showInputDialog(view, "Kết quả kiểm tra gửi lễ tân (có thể để trống):",
                    "Kết thúc kiểm tra", JOptionPane.PLAIN_MESSAGE);
            if (ketQua == null) {
                return;
            }
            ketQua = ketQua.trim();
        }
        String ma = phieuKiemTra.getMaPhieuTNSC();
        try {
            boolean daLuu = NghiepVuPhieu.capNhatKiemTra(ma, cu, PhienDangNhap.maKyThuatVienDeLoc(),
                    PhienDangNhap.getHienTai().getTenDangNhap(), ketQua);
            loadDanhSachPhieu(ma, daLuu);
            if (!daLuu) {
                hienLoiTrangThai("Bước kiểm tra vừa thay đổi hoặc phiếu đã khóa. Dữ liệu đã được tải lại.");
            }
        } catch (IllegalArgumentException ex) {
            hienLoiTrangThai(ex.getMessage());
        } catch (SQLException ex) {
            util.UIComponents.baoLoiCsdl(view, ex);
        }
    }

    private String tenKtvDuocGiao(NhanVien kyThuatVien, String maKtvHienTai) {
        if (kyThuatVien == null) {
            return "Chưa phân công";
        }
        return kyThuatVien.getHoTen() + (kyThuatVien.getMaNV().equals(maKtvHienTai) ? " (Bạn)" : "");
    }

    /** Chọn các dịch vụ cần sửa tìm thấy khi kiểm tra xe; hệ thống tự giao thợ như lúc tiếp nhận. */
    private void themHangMucSauKiemTra() {
        if (phieuDangChon == null) return;
        PhieuTiepNhanVaSuaChua phieuKiemTra = phieuDangChon;
        try {
            DefaultListModel<DichVu> model = new DefaultListModel<>();
            for (DichVu dv : new dao.DichVu_Dao().findAll()) {
                boolean daCo = DichVu.MA_KIEM_TRA_TONG_QUAT.equals(dv.getMaDichVu());
                for (ChiTietSuaChua_DichVu d : phieuKiemTra.getDanhSachDichVu()) {
                    daCo |= d.getDichVu().equals(dv);
                }
                if (!daCo) {
                    model.addElement(dv);
                }
            }
            if (model.isEmpty()) {
                JOptionPane.showMessageDialog(view, "Phiếu đã có mọi dịch vụ trong danh mục.", "Thông báo",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            JList<DichVu> lst = new JList<>(model);
            lst.setFont(UIConstants.FONT_BODY);
            lst.setVisibleRowCount(Math.min(8, model.size()));
            JPanel noiDung = UIComponents.trong(new BorderLayout(0, 8));
            noiDung.add(new JLabel("Chọn việc cần sửa cho xe " + phieuKiemTra.getXe().getBienSo()
                    + " (giữ Ctrl để chọn nhiều):"), BorderLayout.NORTH);
            noiDung.add(new JScrollPane(lst), BorderLayout.CENTER);
            if (JOptionPane.showConfirmDialog(view, noiDung, "Thêm hạng mục sửa", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || lst.isSelectionEmpty()) {
                return;
            }
            String moTa = NghiepVuPhieu.themHangMucSauKiemTra(phieuKiemTra, lst.getSelectedValuesList(),
                    PhienDangNhap.maKyThuatVienDeLoc(), PhienDangNhap.getHienTai().getTenDangNhap()).moTa();
            JOptionPane.showMessageDialog(view, "Đã thêm hạng mục vào phiếu " + phieuKiemTra.getMaPhieuTNSC() + "."
                    + (moTa == null ? "" : "\n" + moTa)
                    + "\nBấm Kết thúc kiểm tra khi đã ghi nhận đủ hạng mục.",
                    "Thành công", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(view, ex.getMessage(), "Cảnh báo", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            util.UIComponents.baoLoiCsdl(view, ex);
        }
        taiLai(phieuKiemTra.getMaPhieuTNSC());
    }

    private void hienLoiTrangThai(String thongBao) {
        view.getLblThongBaoLoiTrangThai().setText(thongBao);
        view.getPnlHopLoiTrangThai().setVisible(true);
        view.revalidate();
    }

    private void capNhatHangMucDangChon() {
        int row = view.getTblHangMuc().getSelectedRow();
        if (row >= 0) {
            xuLyDoiTrangThaiHangMuc(hangMucSuaHienThi.get(view.getTblHangMuc().convertRowIndexToModel(row)));
        }
    }

    private void xuLyDoiTrangThaiHangMuc(ChiTietSuaChua_DichVu ct) {
        if (phieuDangChon.isDaChotBaoGia() && phieuDangChon.getTrangThai() == TrangThaiPhieu.CHO_PHU_TUNG) {
            hienLoiTrangThai("Chờ thủ kho xuất đủ phụ tùng đã chốt rồi mới cập nhật hạng mục sửa.");
            return;
        }
        if (NghiepVuPhieu.choKhachChot(phieuDangChon)) {
            hienLoiTrangThai("Chỉ bắt đầu sửa sau khi khách đã chốt báo giá.");
            return;
        }
        if (NghiepVuPhieu.dangChoKiemTra(phieuDangChon)) {
            hienLoiTrangThai("Kết thúc kiểm tra xe trước khi cập nhật hạng mục sửa.");
            return;
        }
        if (!NghiepVuPhieu.duocDoiHangMuc(ct, PhienDangNhap.maKyThuatVienDeLoc())) {
            JOptionPane.showMessageDialog(view, "Hạng mục này được giao cho " + ct.getKyThuatVien().getHoTen()
                    + ". Bạn chỉ cập nhật được hạng mục của mình.", "Cảnh báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            if (tienDoDao.isPhieuDaThanhToan(ct.getPhieu().getMaPhieuTNSC())) {
                JOptionPane.showMessageDialog(view, "Phiếu sửa chữa này đã thanh toán và bị khóa dữ liệu!",
                        "Cảnh báo", JOptionPane.WARNING_MESSAGE);
                return;
            }
            TrangThaiTienDo moi = (TrangThaiTienDo) JOptionPane.showInputDialog(
                    view,
                    "Chọn trạng thái tiến độ mới cho hạng mục:\n" + ct.getDichVu().getTenDichVu(),
                    "Cập nhật tiến độ hạng mục",
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    TrangThaiTienDo.values(),
                    ct.getTrangThaiTienDo()
            );
            if (moi != null && moi != ct.getTrangThaiTienDo()) {
                if (ct.getTrangThaiTienDo() == TrangThaiTienDo.CHO_SUA && moi == TrangThaiTienDo.HOAN_THANH) {
                    view.getLblThongBaoLoiTrangThai().setText(
                            "Trạng thái không hợp lệ: không thể chuyển từ 'Chờ sửa' sang 'Hoàn thành'. Vui lòng chọn lại."
                    );
                    view.getPnlHopLoiTrangThai().setVisible(true);
                    return;
                }
                String maPhieu = ct.getPhieu().getMaPhieuTNSC();
                boolean daLuu = NghiepVuPhieu.capNhatHangMuc(maPhieu, ct.getDichVu().getMaDichVu(), moi,
                        ct.getTrangThaiTienDo(), PhienDangNhap.maKyThuatVienDeLoc(), PhienDangNhap.getHienTai().getTenDangNhap());
                if (!daLuu) {
                    JOptionPane.showMessageDialog(view, "Hạng mục vừa thay đổi hoặc phiếu đã khóa. Dữ liệu sẽ được tải lại.",
                            "Cảnh báo", JOptionPane.WARNING_MESSAGE);
                }
                loadDanhSachPhieu(maPhieu, daLuu);
            }
        } catch (IllegalArgumentException ex) {
            hienLoiTrangThai(ex.getMessage());
        } catch (SQLException ex) {
            util.UIComponents.baoLoiCsdl(view, ex);
        }
    }

    private void chonTabTatCa() {
        tabTrangThaiDangChon = "Tất cả";
        JButton[] pills = view.getBtnLocTrangThai();
        for (int i = 0; i < pills.length; i++) {
            view.capNhatStyleNutPill(pills[i], "Tất cả".equals(pills[i].getText()));
        }
    }

    public void chonPhieuVaMoManHinh(String maPhieuTNSC, boolean moYeuCauPhuTung) {
        if (maPhieuTNSC != null) {
            chonTabTatCa();
            // Từ khóa cũ có thể làm phiếu cần mở không có trong danh sách.
            view.getTxtTimPhieu().setText("");
            loadDanhSachPhieu(maPhieuTNSC);
        }
        if (moYeuCauPhuTung && phieuDangChon != null
                && (maPhieuTNSC == null || maPhieuTNSC.equalsIgnoreCase(phieuDangChon.getMaPhieuTNSC()))) {
            moManHinhLapPhieuYeuCau();
        } else {
            view.hienThiManHinh(QLTienDoSuaChua.CARD_TIEN_DO);
        }
    }

    private void moManHinhLapPhieuYeuCau() {
        if (phieuDangChon == null) {
            JOptionPane.showMessageDialog(view, "Vui lòng chọn một phiếu sửa chữa trước khi lập yêu cầu phụ tùng!",
                    "Thông báo", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (NghiepVuPhieu.choKhachChot(phieuDangChon)) {
            String maPhieu = phieuDangChon.getMaPhieuTNSC();
            view.hienKetQuaDeXuat(null);
            view.getPnlHopLoiTrangThai().setVisible(false);
            try {
                String thongBao = baoGiaController.deXuatPhuTung(view, maPhieu);
                if (thongBao != null && phieuDangChon != null && maPhieu.equals(phieuDangChon.getMaPhieuTNSC())) {
                    view.hienKetQuaDeXuat(thongBao);
                    taiPhuTungDeXuat(maPhieu);
                }
            } catch (SQLException | IllegalArgumentException ex) {
                hienLoiTrangThai(ex.getMessage());
            }
            return;
        }
        try {
            String maPhieu = phieuDangChon.getMaPhieuTNSC();
            if (phieuDangChon.isCanBaoGia()) {
                xemYeuCauXuatKho(maPhieu);
                return;
            }
            view.getTxtMaYeuCau().setText(yeuCauDao.nextId());
        } catch (SQLException ex) {
            hienLoiTrangThai(ex.getMessage());
            return;
        }

        view.getTxtPhieuSuaChuaYC().setText(phieuDangChon.getMaPhieuTNSC());
        view.getTxtXeYC().setText(phieuDangChon.getThongTinXeDayDu());

        String tenKTV = kyThuatVienHienTai != null ? kyThuatVienHienTai.getHoTen() : util.PhienDangNhap.getHienTai().getHoTen();
        if (!phieuDangChon.getDanhSachDichVu().isEmpty()
                && phieuDangChon.getDanhSachDichVu().get(0).getKyThuatVien() != null) {
            tenKTV = phieuDangChon.getDanhSachDichVu().get(0).getKyThuatVien().getHoTen();
        }
        view.getTxtKyThuatVienYC().setText(tenKTV);
        view.getTxtNgayYeuCau().setText(LocalDateTime.now().format(DT_FMT));
        view.getBadgeTrangThaiYC().set("Chờ xuất", UIConstants.STATUS_WARNING);

        // Phiếu cũ chưa đi qua báo giá dùng màn hình yêu cầu thủ công.
        danhSachPhuTungYeuCau.clear();

        UIComponents.showError(view.getLblLoiSoLuongPT(), null);
        veDanhSachPhuTungYeuCau();
        view.hienThiManHinh(QLTienDoSuaChua.CARD_YEU_CAU_PT);
    }

    private void xemYeuCauXuatKho(String maPhieu) throws SQLException {
        yeuCauDao.khoiPhucYeuCauChuaTao(maPhieu);
        DefaultTableModel model = UIComponents.modelKhongSua("Mã yêu cầu", "Trạng thái", "Phụ tùng", "Lý do từ chối");
        for (var yc : yeuCauDao.tomTatTheoPhieuSuaChua(maPhieu)) {
            model.addRow(new Object[]{yc.ma(), yc.trangThai(), yc.phuTung(), yc.lyDoTuChoi()});
        }
        if (model.getRowCount() == 0) {
            JOptionPane.showMessageDialog(view, "Phiếu chưa có yêu cầu xuất kho.", "Yêu cầu xuất kho", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTable bang = new JTable(model);
        UIComponents.datDoRong(bang, 95, 105, 250, 180);
        JScrollPane cuon = new JScrollPane(bang);
        cuon.setPreferredSize(new Dimension(620, 160));
        JOptionPane.showMessageDialog(view, cuon, "Yêu cầu xuất kho — " + maPhieu, JOptionPane.PLAIN_MESSAGE);
    }

    private void veDanhSachPhuTungYeuCau() {
        JPanel container = view.getPnlDanhSachPhuTungChon();
        container.removeAll();
        danhSachOInputSoLuong.clear();

        if (danhSachPhuTungYeuCau.isEmpty()) {
            JLabel lblEmpty = UIComponents.label(
                    "Chưa có phụ tùng nào trong phiếu. Nhấn '+ Thêm phụ tùng' để chọn từ kho.",
                    UIConstants.FONT_BODY, UIConstants.TEXT_MUTED
            );
            lblEmpty.setBorder(new EmptyBorder(24, 16, 24, 16));
            container.add(lblEmpty);
        } else {
            for (int i = 0; i < danhSachPhuTungYeuCau.size(); i++) {
                final int index = i;
                ChiTietYeuCauXuatKho item = danhSachPhuTungYeuCau.get(i);
                container.add(taoDongPhuTungYeuCau(item, index));
            }
        }

        container.revalidate();
        container.repaint();
    }

    private JPanel taoDongPhuTungYeuCau(ChiTietYeuCauXuatKho item, int index) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setBackground(UIConstants.CARD_BG);
        row.setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, UIComponents.tint(UIConstants.BORDER_COLOR, 0.5f)),
                new EmptyBorder(10, 12, 10, 12)
        ));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        row.add(UIComponents.oBangTuDung(UIComponents.label(item.getPhuTung().getMaSKU(), UIConstants.FONT_FORM_LABEL.deriveFont(13.5f), UIConstants.TEXT_DARK)),
                UIComponents.cotBangTuDung(0, 0.20));
        row.add(UIComponents.oBangTuDung(UIComponents.label(item.getPhuTung().getTenPhuTung(), UIConstants.FONT_BODY.deriveFont(13.5f), UIConstants.TEXT_DARK)),
                UIComponents.cotBangTuDung(1, 0.42));
        row.add(UIComponents.oBangTuDung(UIComponents.label(item.getPhuTung().getHangSanXuat(), UIConstants.FONT_BODY.deriveFont(13.5f), UIConstants.TEXT_DARK)),
                UIComponents.cotBangTuDung(2, 0.20));

        JPanel pnlTon = UIComponents.trong(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel lblTon = UIComponents.label(String.valueOf(item.getPhuTung().getSoLuongTon()), UIConstants.FONT_FORM_LABEL.deriveFont(13.5f), UIConstants.TEXT_DARK);
        pnlTon.add(lblTon);
        if (NghiepVuKho.duoiNguongCanhBao(item.getPhuTung())) {
            pnlTon.add(new JLabel(new UIComponents.LineIcon(UIComponents.Loai.ALERT, UIConstants.STATUS_WARNING, 16)));
        }
        row.add(UIComponents.oBangTuDung(pnlTon), UIComponents.cotBangTuDung(3, 0.18));

        JPanel pnlStepper = UIComponents.trong(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton btnTru = taoNutStepper("−");
        JTextField txtSL = new JTextField(String.valueOf(item.getSoLuong()), 3);
        txtSL.setHorizontalAlignment(SwingConstants.CENTER);
        UIComponents.styleInput(txtSL);
        txtSL.setPreferredSize(new Dimension(48, 34));
        JButton btnCong = taoNutStepper("+");

        danhSachOInputSoLuong.add(txtSL);

        btnTru.addActionListener(e -> {
            int val = docSoLuong(txtSL.getText()) - 1;
            txtSL.setText(String.valueOf(val));
            kiemTraHopLeTatCaSoLuong();
        });

        btnCong.addActionListener(e -> {
            int val = docSoLuong(txtSL.getText()) + 1;
            txtSL.setText(String.valueOf(val));
            kiemTraHopLeTatCaSoLuong();
        });

        txtSL.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) {
                kiemTraHopLeTatCaSoLuong();
            }
            @Override public void removeUpdate(DocumentEvent e) {
                kiemTraHopLeTatCaSoLuong();
            }
            @Override public void changedUpdate(DocumentEvent e) {
                kiemTraHopLeTatCaSoLuong();
            }
        });

        pnlStepper.add(btnTru);
        pnlStepper.add(txtSL);
        pnlStepper.add(btnCong);
        row.add(UIComponents.oBangTuDung(pnlStepper, QLTienDoSuaChua.COT_SO_LUONG), UIComponents.cotBangTuDung(4, 0));

        JButton btnXoa = UIComponents.nutIcon(new UIComponents.LineIcon(UIComponents.Loai.TRASH, UIConstants.TEXT_MUTED, 17));
        btnXoa.addActionListener(e -> {
            danhSachPhuTungYeuCau.remove(index);
            veDanhSachPhuTungYeuCau();
            kiemTraHopLeTatCaSoLuong();
        });
        JPanel pnlXoa = UIComponents.trong(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pnlXoa.add(btnXoa);
        row.add(UIComponents.oBangTuDung(pnlXoa, QLTienDoSuaChua.COT_XOA), UIComponents.cotBangTuDung(5, 0));

        return row;
    }

    private JButton taoNutStepper(String kyHieu) {
        JButton b = UIComponents.nutPhu(kyHieu);
        b.setBorder(new EmptyBorder(4, 10, 4, 10));
        b.setPreferredSize(new Dimension(32, 34));
        return b;
    }

    private int docSoLuong(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private boolean kiemTraHopLeTatCaSoLuong() {
        String thongBaoLoi = null;
        for (int i = 0; i < danhSachPhuTungYeuCau.size() && i < danhSachOInputSoLuong.size(); i++) {
            JTextField txt = danhSachOInputSoLuong.get(i);
            ChiTietYeuCauXuatKho ct = danhSachPhuTungYeuCau.get(i);
            String raw = txt.getText().trim();

            boolean loiDong = false;
            try {
                int sl = Integer.parseInt(raw);
                if (sl <= 0) {
                    loiDong = true;
                    if (thongBaoLoi == null) thongBaoLoi = "Số lượng phải là số nguyên dương";
                } else if (sl > ct.getPhuTung().getSoLuongTon()) {
                    loiDong = true;
                    if (thongBaoLoi == null) {
                        thongBaoLoi = "Mã " + ct.getPhuTung().getMaSKU() + ": Tồn kho trên hệ thống không đủ (Tồn hiện tại: " + ct.getPhuTung().getSoLuongTon() + ")";
                    }
                } else {
                    ct.setSoLuong(sl);
                }
            } catch (NumberFormatException ex) {
                loiDong = true;
                if (thongBaoLoi == null) thongBaoLoi = "Số lượng phải là số nguyên dương";
            }

            UIComponents.setError(txt, loiDong);
            txt.setForeground(loiDong ? UIConstants.STATUS_DANGER : UIConstants.TEXT_DARK);
        }

        UIComponents.showError(view.getLblLoiSoLuongPT(), thongBaoLoi);
        return thongBaoLoi == null;
    }

    private void moPopupChonPhuTung(String tuKhoaBanDau) {
        try {
            List<PhuTung> dsPhuTung = phuTungDao.search(tuKhoaBanDau);
            if (dsPhuTung.isEmpty()) {
                dsPhuTung = phuTungDao.findAll();
            }
            if (dsPhuTung.isEmpty()) {
                JOptionPane.showMessageDialog(view, "Không tìm thấy phụ tùng phù hợp còn được phép yêu cầu.",
                        "Thông báo", JOptionPane.WARNING_MESSAGE);
                return;
            }

            DefaultTableModel modelChon = UIComponents.modelKhongSua(
                    "Mã SKU", "Tên phụ tùng", "Hãng", "Vị trí", "Tồn kho", "Giá bán lẻ"
            );
            for (PhuTung pt : dsPhuTung) {
                modelChon.addRow(new Object[]{
                        pt.getMaSKU(),
                        pt.getTenPhuTung(),
                        pt.getHangSanXuat(),
                        pt.getViTriLuuKho(),
                        pt.getSoLuongTon(),
                        FormatUtil.formatCurrency(pt.getGiaBanLe())
                });
            }

            JTable tblChon = new JTable(modelChon);
            UIComponents.styleTable(tblChon);
            tblChon.setRowHeight(40);
            UIComponents.datDoRong(tblChon, 100, 220, 100, 80, 70, 110);
            if (tblChon.getRowCount() > 0) tblChon.setRowSelectionInterval(0, 0);

            JScrollPane sp = UIComponents.cuonBang(tblChon);
            sp.setPreferredSize(new Dimension(680, 280));

            int confirm = JOptionPane.showConfirmDialog(
                    view,
                    sp,
                    "Chọn phụ tùng từ kho vật tư AUTORA",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );

            if (confirm == JOptionPane.OK_OPTION) {
                int selectedRow = tblChon.getSelectedRow();
                if (selectedRow >= 0) {
                    PhuTung ptChon = dsPhuTung.get(selectedRow);
                    themHoacTangPhuTung(ptChon);
                }
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(view, "Lỗi truy vấn danh mục phụ tùng: " + ex.getMessage(),
                    "Lỗi CSDL", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void themHoacTangPhuTung(PhuTung pt) {
        for (int i = 0; i < danhSachPhuTungYeuCau.size(); i++) {
            ChiTietYeuCauXuatKho ct = danhSachPhuTungYeuCau.get(i);
            if (ct.getPhuTung().getMaSKU().equalsIgnoreCase(pt.getMaSKU())) {
                int slMoi = ct.getSoLuong() + 1;
                if (i < danhSachOInputSoLuong.size()) {
                    danhSachOInputSoLuong.get(i).setText(String.valueOf(slMoi));
                }
                kiemTraHopLeTatCaSoLuong();
                return;
            }
        }

        danhSachPhuTungYeuCau.add(new ChiTietYeuCauXuatKho(
                new PhieuYeuCauXuatKho(view.getTxtMaYeuCau().getText()), pt, 1));
        veDanhSachPhuTungYeuCau();
        kiemTraHopLeTatCaSoLuong();
    }

    private void xuLyGuiYeuCauPhuTung() {
        if (danhSachPhuTungYeuCau.isEmpty()) {
            UIComponents.showError(view.getLblLoiSoLuongPT(), "Vui lòng chọn ít nhất một phụ tùng cần xuất kho!");
            return;
        }
        if (!kiemTraHopLeTatCaSoLuong()) {
            return;
        }

        try {
            String maPYC = yeuCauDao.nextId();
            view.getTxtMaYeuCau().setText(maPYC);

            // Danh sách phía sau có thể đã tải lại và chọn phiếu khác: lưu đúng phiếu đang hiện trên form.
            String maPhieu = view.getTxtPhieuSuaChuaYC().getText();
            String maKTV = kyThuatVienHienTai != null ? kyThuatVienHienTai.getMaNV() : util.PhienDangNhap.getHienTai().getMaNV();
            PhieuYeuCauXuatKho phieu = new PhieuYeuCauXuatKho(
                    maPYC,
                    LocalDateTime.now(),
                    null,
                    TrangThaiYeuCauXuat.CHO_XUAT,
                    new PhieuTiepNhanVaSuaChua(maPhieu),
                    new NhanVien(maKTV),
                    null
            );

            yeuCauDao.insertWithDetails(phieu, danhSachPhuTungYeuCau, PhienDangNhap.getHienTai().getTenDangNhap());
            JOptionPane.showMessageDialog(view,
                    "Đã gửi phiếu yêu cầu xuất kho " + maPYC + " thành công!\nPhiếu sửa chữa đã chuyển sang trạng thái 'Chờ phụ tùng'.",
                    "Thành công", JOptionPane.INFORMATION_MESSAGE);

            view.hienThiManHinh(QLTienDoSuaChua.CARD_TIEN_DO);
            taiLai(maPhieu);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(view, "Lỗi lưu phiếu yêu cầu phụ tùng: " + ex.getMessage(),
                    "Lỗi CSDL", JOptionPane.ERROR_MESSAGE);
        }
    }
}
