package gui;

import controller.ChiTietPhieuSuaChuaController;
import controller.DieuHuongPhieu;
import entity.DichVu;
import entity.BaoGiaSuaChua;
import entity.KhuyenMai;
import entity.Thue;
import entity.TrangThaiTienDo;
import util.UIComponents;
import util.UIComponents.*;
import util.UIConstants;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Chi tiết phiếu & chỉ định thợ (JPanel trong khung chính) theo Figma. Phụ trách: Nguyễn Xuân Việt Anh. */
public class ChiTietPhieuSuaChua extends JPanel {
    public static final String CHO_PHAN_CONG = "Chờ phân công";
    public static final int COT_THO = 2;
    public static final int COT_TIEN_CONG = 4;

    private final JLabel lblMaPhieu = UIComponents.label("", UIConstants.FONT_PAGE_TITLE.deriveFont(30f), UIConstants.TEXT_DARK);
    private final ThanhTienTrinh thanhTienTrinh = new ThanhTienTrinh(2, "Tiếp nhận", "Báo giá", "Sửa & xuất kho", "Thanh toán");
    private final JLabel lblKhoa = UIComponents.errorLabel();

    private final JTextField txtBienSo = new JTextField();
    private final JTextField txtXe = new JTextField();
    private final JTextField txtKhachHang = new JTextField();
    private final JTextField txtSoDienThoai = new JTextField();
    private final JTextField txtSoKm = new JTextField();
    // Dùng Object vì mục đầu là chuỗi CHO_PHAN_CONG, các mục sau là NhanVien.
    private final JComboBox<Object> cboKtvPhuTrach = new JComboBox<>();
    private final JLabel lblTrangThaiPhieu = UIComponents.label("", UIConstants.FONT_FORM_LABEL, UIConstants.TEXT_DARK);
    private final JTextArea txtGhiChuKyThuat = new JTextArea(3, 20);

    private boolean khoa;
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] {"STT", "Hạng mục dịch vụ", "Thợ phụ trách", "Trạng thái", "Tiền công (đ)"}, 0) {
        @Override
        public boolean isCellEditable(int hang, int cot) {
            return !khoa && cot == COT_THO;
        }
    };
    private final JTable tblChiTiet = new JTable(tableModel);
    private final JComboBox<Object> cboThoTrongBang = new JComboBox<>();
    private final JComboBox<DichVu> cboDichVu = new JComboBox<>();
    private final JButton btnThemDichVu = UIComponents.nutChinh("+  Thêm dịch vụ", UIConstants.ROLE_RECEPTION);
    private final JButton btnXoaDichVu = UIComponents.nutPhu("Xóa dòng");
    private final JLabel lblTongTienCong = UIComponents.label("", UIConstants.FONT_SECTION_TITLE, UIConstants.TEXT_DARK);

    private final JLabel lblLoi = UIComponents.errorLabel();
    private final JButton btnQuayVe = UIComponents.nutPhu("Về danh sách phiếu");
    private final JButton btnHuyPhieu = UIComponents.nutPhu("Hủy phiếu");
    private final JButton btnInPhieu = UIComponents.nutPhu("In phiếu");
    private final JButton btnTuDongPhanCong = UIComponents.nutPhu("Tự động phân công");
    private final JButton btnBaoGia = UIComponents.nutChinh("Báo giá", UIConstants.ROLE_RECEPTION);
    private final JButton btnBoPhuTung = UIComponents.nutPhu("Bỏ phụ tùng đã chọn");
    private final JButton btnLapBanMoi = UIComponents.nutPhu("Lập bản mới");
    private final JComboBox<Thue> cboThueBaoGia = new JComboBox<>();
    private final JComboBox<KhuyenMai> cboKhuyenMaiBaoGia = new JComboBox<>();
    private final JTextField txtGhiChuXacNhan = new JTextField();
    private final JTable tblPhuTung = new JTable(UIComponents.modelKhongSua("Mã SKU", "Phụ tùng", "SL", "Đơn giá", "Thành tiền"));
    private final JPanel pnlDieuChinhGia = UIComponents.trong(new GridLayout(1, 2, 12, 0));
    private final JPanel pnlGhiChuXacNhan = UIComponents.trong(new BorderLayout(8, 0));
    private final JPanel pnlPhuTung;
    private final JButton btnLuuPhanCong = UIComponents.nutPhu("Lưu phân công");

    public ChiTietPhieuSuaChua() {
        setLayout(new BorderLayout());
        setBackground(UIConstants.APP_BG);
        CotDoc noiDung = new CotDoc();
        noiDung.setBorder(new EmptyBorder(24, 24, 24, 24));
        noiDung.them(taoTheDau(), 0);
        noiDung.them(lblKhoa, 8);
        noiDung.them(taoTheThongTin(), 12);
        noiDung.them(taoTheDichVu(), 16);
        pnlPhuTung = taoThePhuTung();
        noiDung.them(pnlPhuTung, 16);
        noiDung.ketThuc();
        add(UIComponents.cuonTrang(noiDung), BorderLayout.CENTER);
        add(taoThanhHanhDong(), BorderLayout.SOUTH);
    }

    /** Điểm tạo View theo chuẩn nhóm. */
    public static JPanel createPanel(String maPhieu, DieuHuongPhieu dieuHuong) {
        ChiTietPhieuSuaChua panel = new ChiTietPhieuSuaChua();
        panel.lblMaPhieu.setText(maPhieu);
        new ChiTietPhieuSuaChuaController(panel, maPhieu, dieuHuong);
        return panel;
    }

    private JPanel taoTheDau() {
        RoundedPanel the = UIComponents.card();
        the.setLayout(new BorderLayout(0, 12));
        the.setBorder(new EmptyBorder(16, 24, 16, 24));
        JPanel dau = UIComponents.trong(new GridLayout(2, 1));
        dau.add(UIComponents.label("Phiếu sửa chữa", UIConstants.FONT_BODY.deriveFont(14f), UIConstants.TEXT_DARK));
        dau.add(lblMaPhieu);
        the.add(dau, BorderLayout.NORTH);

        RoundedPanel khung = new RoundedPanel(8, UIConstants.CARD_BG, UIConstants.BORDER_COLOR);
        khung.setLayout(new BorderLayout(0, 4));
        khung.setBorder(new EmptyBorder(8, 12, 10, 24));
        khung.add(UIComponents.label("Tiến trình phiếu", UIConstants.FONT_BODY.deriveFont(14f), UIConstants.TEXT_DARK), BorderLayout.NORTH);
        khung.add(thanhTienTrinh, BorderLayout.CENTER);
        the.add(khung, BorderLayout.CENTER);
        return the;
    }

    private JPanel taoTheThongTin() {
        for (JTextField o : new JTextField[] {txtBienSo, txtXe, txtKhachHang, txtSoDienThoai, txtSoKm}) {
            UIComponents.styleInput(o);
            o.setEditable(false);
        }
        UIComponents.styleCombo(cboKtvPhuTrach);
        JPanel than = UIComponents.trong(null);
        than.setLayout(new BoxLayout(than, BoxLayout.Y_AXIS));
        than.setBorder(new EmptyBorder(4, 20, 22, 20));
        than.add(QLTiepNhanSuaChua.luoi(2,
                QLTiepNhanSuaChua.o("Biển số", false, txtBienSo), QLTiepNhanSuaChua.o("Xe", false, txtXe),
                QLTiepNhanSuaChua.o("Khách hàng", false, txtKhachHang), QLTiepNhanSuaChua.o("Số điện thoại", false, txtSoDienThoai),
                QLTiepNhanSuaChua.o("Số km", false, txtSoKm), QLTiepNhanSuaChua.o("Trạng thái phiếu", false, lblTrangThaiPhieu),
                QLTiepNhanSuaChua.o("KTV phụ trách", false, cboKtvPhuTrach)));
        than.add(Box.createVerticalStrut(12));
        than.add(QLTiepNhanSuaChua.o("Ghi chú kỹ thuật", false, QLTiepNhanSuaChua.vungChu(txtGhiChuKyThuat)));
        RoundedPanel the = UIComponents.theMuc("Thông tin phiếu", Loai.CLIPBOARD, UIConstants.ROLE_RECEPTION);
        the.add(than, BorderLayout.CENTER);
        return the;
    }

    private JPanel taoTheDichVu() {
        UIComponents.styleTable(tblChiTiet);
        tblChiTiet.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblChiTiet.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tblChiTiet.getColumnModel().getColumn(COT_THO).setCellEditor(new DefaultCellEditor(cboThoTrongBang) {
            @Override
            public Component getTableCellEditorComponent(JTable table, Object value, boolean selected, int row, int col) {
                // Giữ thợ đã khóa khi mở rồi đóng ô mà không chọn thợ thay thế.
                cboThoTrongBang.getModel().setSelectedItem(value);
                return super.getTableCellEditorComponent(table, value, selected, row, col);
            }
        });
        tblChiTiet.getColumnModel().getColumn(3).setCellRenderer(new BadgeRenderer(ChiTietPhieuSuaChua::mauTienDo));
        UIComponents.datDoRong(tblChiTiet, 50, 340, 230, 110, 130);
        DefaultTableCellRenderer veTien = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean chon, boolean focus, int h, int c) {
                super.getTableCellRendererComponent(t, v, chon, focus, h, c);
                setBorder(new EmptyBorder(0, 0, 0, 16));
                return this;
            }
        };
        veTien.setHorizontalAlignment(SwingConstants.RIGHT);
        tblChiTiet.getColumnModel().getColumn(COT_TIEN_CONG).setCellRenderer(veTien);
        UIComponents.canPhaiTieuDe(tblChiTiet, COT_TIEN_CONG);

        JPanel bangVaTong = UIComponents.trong(new BorderLayout(0, 8));
        bangVaTong.add(UIComponents.cuonBang(tblChiTiet), BorderLayout.CENTER);
        bangVaTong.add(lblTongTienCong, BorderLayout.SOUTH);

        UIComponents.styleCombo(cboDichVu);
        cboDichVu.setPreferredSize(new Dimension(320, 40));
        JPanel themDong = UIComponents.trong(new FlowLayout(FlowLayout.LEFT, 8, 0));
        themDong.add(cboDichVu);
        themDong.add(btnThemDichVu);
        themDong.add(btnXoaDichVu);

        JPanel than = UIComponents.trong(new BorderLayout(0, 12));
        than.setBorder(new EmptyBorder(4, 20, 22, 20));
        than.add(themDong, BorderLayout.NORTH);
        than.add(bangVaTong, BorderLayout.CENTER);
        RoundedPanel the = UIComponents.theMuc("Hạng mục & Chỉ định thợ", Loai.WRENCH, UIConstants.ROLE_RECEPTION);
        the.add(than, BorderLayout.CENTER);
        return the;
    }

    private JPanel taoThePhuTung() {
        UIComponents.styleTable(tblPhuTung);
        tblPhuTung.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UIComponents.datDoRong(tblPhuTung, 105, 340, 60, 105, 110);
        UIComponents.styleCombo(cboThueBaoGia);
        UIComponents.styleCombo(cboKhuyenMaiBaoGia);
        cboThueBaoGia.setPreferredSize(new Dimension(220, cboThueBaoGia.getPreferredSize().height));
        cboKhuyenMaiBaoGia.setPreferredSize(new Dimension(280, cboKhuyenMaiBaoGia.getPreferredSize().height));
        DefaultListCellRenderer veKhuyenMai = new DefaultListCellRenderer();
        cboKhuyenMaiBaoGia.setRenderer((ds, km, i, chon, focus) -> veKhuyenMai.getListCellRendererComponent(
                ds, km == null ? "Không áp dụng" : km.getTenChuongTrinh(), i, chon, focus));
        UIComponents.styleInput(txtGhiChuXacNhan);
        pnlDieuChinhGia.add(QLTiepNhanSuaChua.o("Thuế", false, cboThueBaoGia));
        pnlDieuChinhGia.add(QLTiepNhanSuaChua.o("Khuyến mãi", false, cboKhuyenMaiBaoGia));
        pnlGhiChuXacNhan.add(new JLabel("Ghi chú xác nhận"), BorderLayout.WEST);
        pnlGhiChuXacNhan.add(txtGhiChuXacNhan, BorderLayout.CENTER);
        JPanel nut = UIComponents.trong(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        nut.add(btnBoPhuTung);
        nut.add(btnLapBanMoi);
        nut.add(btnBaoGia);
        JPanel duoi = UIComponents.trong(new BorderLayout(0, 8));
        duoi.add(pnlDieuChinhGia, BorderLayout.NORTH);
        duoi.add(pnlGhiChuXacNhan, BorderLayout.CENTER);
        duoi.add(nut, BorderLayout.SOUTH);
        JPanel than = UIComponents.trong(new BorderLayout(0, 8));
        than.setBorder(new EmptyBorder(4, 20, 18, 20));
        than.add(UIComponents.cuonBang(tblPhuTung), BorderLayout.CENTER);
        than.add(duoi, BorderLayout.SOUTH);
        RoundedPanel the = UIComponents.theMuc("Phụ tùng báo giá", Loai.CLIPBOARD, UIConstants.ROLE_RECEPTION);
        the.add(than, BorderLayout.CENTER);
        return the;
    }

    public void hienPhuTungBaoGia(java.util.List<BaoGiaSuaChua.Dong> dong, boolean hien, boolean khoa,
            boolean dangChoKhach, boolean duocTrinh) {
        pnlPhuTung.setVisible(hien);
        tblPhuTung.clearSelection();
        DefaultTableModel model = (DefaultTableModel) tblPhuTung.getModel();
        model.setRowCount(0);
        for (BaoGiaSuaChua.Dong d : dong) {
            if (d.phuTung()) {
                model.addRow(new Object[]{d.ma(), d.ten(), d.soLuong(), util.FormatUtil.formatCurrency(d.donGia()),
                        util.FormatUtil.formatCurrency(d.donGia() * d.soLuong())});
            }
        }
        UIComponents.canChieuCaoBang(tblPhuTung, 2, 5);
        btnBoPhuTung.setVisible(!khoa);
        btnBoPhuTung.setEnabled(false);
        btnLapBanMoi.setVisible(!khoa && dangChoKhach);
        pnlDieuChinhGia.setVisible(!khoa && !dangChoKhach);
        pnlGhiChuXacNhan.setVisible(!khoa && dangChoKhach);
        btnBaoGia.setEnabled(khoa || duocTrinh);
    }

    private JPanel taoThanhHanhDong() {
        lblLoi.setBorder(new EmptyBorder(0, 16, 0, 0));
        btnHuyPhieu.setForeground(UIConstants.ROLE_RECEPTION);
        JPanel nut = UIComponents.trong(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        nut.add(btnQuayVe);
        nut.add(btnHuyPhieu);
        nut.add(btnInPhieu);
        nut.add(btnTuDongPhanCong);
        nut.add(btnLuuPhanCong);
        JPanel thanh = new JPanel(new BorderLayout());
        thanh.setBackground(UIConstants.CARD_BG);
        thanh.setBorder(new CompoundBorder(new MatteBorder(1, 0, 0, 0, UIConstants.BORDER_COLOR), new EmptyBorder(10, 8, 10, 16)));
        thanh.add(lblLoi, BorderLayout.CENTER);
        thanh.add(nut, BorderLayout.EAST);
        return thanh;
    }

    private static Color mauTienDo(String tienDo) {
        if (TrangThaiTienDo.HOAN_THANH.getText().equals(tienDo)) {
            return UIConstants.STATUS_SUCCESS;
        }
        return TrangThaiTienDo.DANG_SUA.getText().equals(tienDo) ? UIConstants.PRIMARY_LIGHT : UIConstants.STATUS_WARNING;
    }

    // ==========================================================
    // API cho Controller
    // ==========================================================

    /** Khóa toàn bộ thao tác ghi khi phiếu đã có hóa đơn. */
    public void setKhoa(boolean khoa, boolean daChot) {
        this.khoa = khoa;
        UIComponents.showError(lblKhoa, !khoa ? null : daChot
                ? "Báo giá đã chốt. Dịch vụ, thợ và giá chỉ được xem."
                : "Phiếu đã kết thúc hoặc đã có hóa đơn. Nội dung chỉ được xem.");
        for (JComponent c : new JComponent[] {cboKtvPhuTrach, cboDichVu, btnThemDichVu, btnXoaDichVu,
                btnHuyPhieu, btnTuDongPhanCong, btnLuuPhanCong}) {
            c.setEnabled(!khoa);
        }
        txtGhiChuKyThuat.setEditable(!khoa);
    }

    public void hienLoi(String thongBao) {
        UIComponents.showError(lblLoi, thongBao);
    }

    public void setTongTienCong(String tongTien) {
        lblTongTienCong.setText("Tổng tiền công: " + tongTien);
    }

    public void canChieuCaoBang() {
        UIComponents.canChieuCaoBang(tblChiTiet, 3, 8);
        revalidate();
    }

    public ThanhTienTrinh getThanhTienTrinh() { return thanhTienTrinh; }
    public JTextField getTxtBienSo() { return txtBienSo; }
    public JTextField getTxtXe() { return txtXe; }
    public JTextField getTxtKhachHang() { return txtKhachHang; }
    public JTextField getTxtSoDienThoai() { return txtSoDienThoai; }
    public JTextField getTxtSoKm() { return txtSoKm; }
    public JComboBox<Object> getCboKtvPhuTrach() { return cboKtvPhuTrach; }
    public void hienTrangThaiPhieu(String trangThai) { lblTrangThaiPhieu.setText(trangThai); }
    public JTextArea getTxtGhiChuKyThuat() { return txtGhiChuKyThuat; }
    public JTable getTblChiTiet() { return tblChiTiet; }
    public DefaultTableModel getTableModel() { return tableModel; }
    public JComboBox<Object> getCboThoTrongBang() { return cboThoTrongBang; }
    public JComboBox<DichVu> getCboDichVu() { return cboDichVu; }
    public JButton getBtnThemDichVu() { return btnThemDichVu; }
    public JButton getBtnXoaDichVu() { return btnXoaDichVu; }
    public JButton getBtnQuayVe() { return btnQuayVe; }
    public JButton getBtnHuyPhieu() { return btnHuyPhieu; }
    public JButton getBtnInPhieu() { return btnInPhieu; }
    public JButton getBtnTuDongPhanCong() { return btnTuDongPhanCong; }
    public JButton getBtnBaoGia() { return btnBaoGia; }
    public JButton getBtnBoPhuTung() { return btnBoPhuTung; }
    public JButton getBtnLapBanMoi() { return btnLapBanMoi; }
    public JTable getTblPhuTung() { return tblPhuTung; }
    public JComboBox<Thue> getCboThueBaoGia() { return cboThueBaoGia; }
    public JComboBox<KhuyenMai> getCboKhuyenMaiBaoGia() { return cboKhuyenMaiBaoGia; }
    public JTextField getTxtGhiChuXacNhan() { return txtGhiChuXacNhan; }
    public JButton getBtnLuuPhanCong() { return btnLuuPhanCong; }
}
