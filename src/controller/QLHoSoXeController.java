package controller;

import dao.Xe_Dao;
import entity.KhachHang;
import entity.PhieuTiepNhanVaSuaChua;
import entity.Xe;
import gui.QLHoSoXe;
import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Tìm kiếm và CRUD hồ sơ xe, danh sách chủ xe và biểu mẫu dữ liệu. */
public class QLHoSoXeController {
    private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final QLHoSoXe view;
    private final Xe_Dao dao = new Xe_Dao();
    private String selectedPlate;
    private int loadVersion;
    private boolean loadErrorShown;
    private boolean daTai;

    public QLHoSoXeController(QLHoSoXe view) {
        this.view = view;
        initController();
        loadChuSoHuu();
        util.UIComponents.tuTaiLai(this::load, view.getTxtTimKiem(), view.getCboLocHang());
        load();
    }

    private void initController() {
        view.getTxtTimKiem().addActionListener(e -> load());
        view.getBtnTaiDuLieu().addActionListener(e -> load());
        view.getBtnLuu().addActionListener(e -> save());
        view.getBtnThemHoSo().addActionListener(e -> selectedPlate = null);
        view.getBtnHuy().addActionListener(e -> selectedPlate = null);
        view.getTblDanhSach().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke("DELETE"), "xoaHoSoXe");
        view.getTblDanhSach().getActionMap().put("xoaHoSoXe", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                deleteSelected();
            }
        });
        view.getTblDanhSach().getSelectionModel().addListSelectionListener(e -> {
            int row = view.getTblDanhSach().getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0) {
                int modelRow = view.getTblDanhSach().convertRowIndexToModel(row);
                edit(String.valueOf(view.getTableModel().getValueAt(modelRow, 0)), modelRow);
            }
        });
        view.getTblDanhSach().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                JTable table = view.getTblDanhSach();
                if (util.UIComponents.viTriBieuTuong(table, e, QLHoSoXe.COT_THAO_TAC, 2) == QLHoSoXe.ICON_XOA) {
                    deleteSelected();
                }
            }
        });
    }

    /** Danh sách chủ xe cho biểu mẫu: cần ngay khi mở màn hình, không chờ bấm Tải dữ liệu. */
    private void loadChuSoHuu() {
        new SwingWorker<List<String>, Void>() {
            @Override protected List<String> doInBackground() throws Exception {
                return dao.findChuSoHuu();
            }
            @Override protected void done() {
                try {
                    view.setDanhSachChuSoHuu(get());
                } catch (Exception ex) {
                    view.setDanhSachChuSoHuu(Collections.emptyList());
                    JOptionPane.showMessageDialog(view, "Không tải được danh sách chủ xe: " + rootMessage(ex),
                            "Lỗi dữ liệu", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void load() {
        daTai = true;
        util.UIComponents.goiYChuaTai(view.getTblDanhSach(), false);
        final int version = ++loadVersion;
        final String query = view.getTxtTimKiem().getText();
        final String hang = QLHoSoXe.TAT_CA_HANG.equals(view.getCboLocHang().getSelectedItem())
                ? "" : String.valueOf(view.getCboLocHang().getSelectedItem());
        new SwingWorker<Object[], Void>() {
            @Override protected Object[] doInBackground() throws Exception {
                return new Object[]{dao.search(query, hang), dao.findChuSoHuu()};
            }
            @Override protected void done() {
                if (version != loadVersion) return;
                try {
                    Object[] result = get();
                    @SuppressWarnings("unchecked") List<Xe> dsXe = (List<Xe>) result[0];
                    List<Object[]> rows = new ArrayList<>();
                    for (Xe x : dsXe) {
                        rows.add(new Object[]{x.getBienSo(), x.getHangXe() + " / " + x.getDongXe(), x.getDoiXe(),
                                x.getSoVIN(), x.getKhachHang().getHoTen(), x.getKhachHang().getSoDienThoai(), ""});
                    }
                    @SuppressWarnings("unchecked") List<String> owners = (List<String>) result[1];
                    view.setDanhSach(rows);
                    view.setThongKeBang(rows.size(), selectedPlate);
                    view.setDanhSachChuSoHuu(owners);
                    loadErrorShown = false;
                } catch (Exception ex) {
                    view.setDanhSach(Collections.emptyList());
                    view.setThongKeBang(0, null);
                    view.setDanhSachChuSoHuu(Collections.emptyList());
                    if (!loadErrorShown) {
                        loadErrorShown = true;
                        JOptionPane.showMessageDialog(view,
                                "Không thể tải hồ sơ xe từ CSDL.\n" + rootMessage(ex),
                                "Lỗi dữ liệu", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        }.execute();
    }

    private void edit(String plate, int modelRow) {
        try {
            Xe xe = dao.findById(plate);
            if (xe == null) throw new SQLException("Không tìm thấy hồ sơ xe " + plate + ".");
            selectedPlate = plate;
            view.dienForm(xe);
            view.setCheDoSua(true);
            view.setThongKeBang(view.getTableModel().getRowCount(), selectedPlate);
            showHistory(modelRow);
        } catch (SQLException ex) {
            showLoadError("Không thể tải hồ sơ xe", ex);
        }
    }

    private void showHistory(int modelRow) {
        try {
            String plate = String.valueOf(view.getTableModel().getValueAt(modelRow, 0));
            List<Object[]> history = new ArrayList<>();
            boolean paid = false;
            for (PhieuTiepNhanVaSuaChua p : dao.findLichSu(plate)) {
                boolean daTra = p.getHoaDon() != null && NghiepVuHoaDon.daThanhToan(p.getHoaDon());
                paid |= daTra;
                history.add(new Object[]{
                        p.getMaPhieuTNSC(),
                        p.getThoiGianTiepNhan() == null ? "" : p.getThoiGianTiepNhan().format(NGAY),
                        p.getYeuCauBanDau(),
                        daTra ? "Hoàn tất " + NghiepVuPhieu.phanTramHoanTat(p) + "% • Đã thanh toán" : p.getTrangThai().getText(),
                        String.format(java.util.Locale.forLanguageTag("vi-VN"), "%,.0f đ",
                                p.getHoaDon() == null ? 0d : p.getHoaDon().getTongThanhToan()).replace(',', '.')
                });
            }
            String owner = String.valueOf(view.getTableModel().getValueAt(modelRow, 4));
            String info = String.valueOf(view.getTableModel().getValueAt(modelRow, 5)) + " • "
                    + view.getTableModel().getValueAt(modelRow, 1) + " " + view.getTableModel().getValueAt(modelRow, 2);
            view.hienThiLichSu(plate, owner, info, history,
                    paid ? "Phiếu đã thanh toán: nội dung sửa chữa được khóa, không thể thay đổi." : null);
        } catch (SQLException ex) {
            showLoadError("Không thể tải lịch sử sửa chữa", ex);
        }
    }

    private void save() {
        String plate = view.getTxtBienSo().getText().trim();
        String selected = String.valueOf(view.getCboChuSoHuu().getSelectedItem());
        String hang = java.util.Objects.toString(view.getCboHang().getSelectedItem(), "");
        String dong = java.util.Objects.toString(view.getCboDong().getSelectedItem(), "");
        String vin = view.getTxtVIN().getText();
        String nam = view.getTxtNam().getText().trim();
        // Cùng quy tắc với màn Tiếp nhận xe (entity.Xe); mọi ô sai báo cùng lúc, ngay dưới ô.
        String[] loi = {
            Xe.bienSoHopLe(plate) ? null : "Biển số xe không đúng định dạng.",
            Xe.loiVin(vin), Xe.loiHang(hang), Xe.loiDong(dong), Xe.loiNam(nam),
            selected.startsWith("Chọn") ? "Xe phải có chủ sở hữu. Vui lòng chọn trước khi lưu." : null};
        view.hienLoiBienSo(loi[0]);
        view.hienLoiVIN(loi[1]);
        view.hienLoiHang(loi[2]);
        view.hienLoiDong(loi[3]);
        view.hienLoiNam(loi[4]);
        view.hienLoiChuSoHuu(loi[5]);
        for (String l : loi) {
            if (l != null) {
                return;
            }
        }
        try {
            Xe xe = new Xe(plate, Xe.chuanVin(vin), hang, dong, Xe.docNam(nam), view.getTxtMauSon().getText(),
                    new KhachHang(selected.split(" - ", 2)[0]));
            boolean update = selectedPlate != null && plate.equalsIgnoreCase(selectedPlate);
            if (!update && dao.findById(xe.getBienSo()) != null) {
                view.hienLoiBienSo("Biển số đã tồn tại trong hồ sơ.");
                return;
            }
            if (!(update ? dao.update(xe) : dao.insert(xe))) throw new SQLException("Không thể ghi hồ sơ xe.");
            selectedPlate = null;
            view.xoaTrangForm();
            view.setCheDoSua(false);
            view.anLichSu();
            if (daTai) load();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(view, ex.getMessage(), "Dữ liệu chưa hợp lệ", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(view,
                    "Không thể lưu hồ sơ. Hãy kiểm tra dữ liệu hoặc xe đang được phiếu sửa chữa sử dụng.\n" + ex.getMessage(),
                    "Lỗi lưu dữ liệu", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelected() {
        int row = view.getTblDanhSach().getSelectedRow();
        if (row < 0) return;
        int modelRow = view.getTblDanhSach().convertRowIndexToModel(row);
        delete(String.valueOf(view.getTableModel().getValueAt(modelRow, 0)));
    }

    private void delete(String plate) {
        int confirm = JOptionPane.showConfirmDialog(view,
                "Xóa hồ sơ xe " + plate + "? Xe đã có phiếu sửa chữa sẽ không thể xóa.",
                "Xác nhận xóa", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            if (!dao.delete(plate)) throw new SQLException("Không tìm thấy hồ sơ xe.");
            // Biểu mẫu đang hiện xe vừa xóa: dọn đi để nút lưu không ghi lại xe đó.
            if (plate.equals(selectedPlate)) {
                selectedPlate = null;
                view.xoaTrangForm();
                view.setCheDoSua(false);
                view.anLichSu();
            }
            if (daTai) load();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(view,
                    "Không thể xóa hồ sơ xe đang được phiếu tiếp nhận hoặc dữ liệu khác sử dụng.\n" + ex.getMessage(),
                    "Không thể xóa", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void showLoadError(String title, SQLException ex) {
        JOptionPane.showMessageDialog(view, title + ": " + ex.getMessage(), "Lỗi dữ liệu", JOptionPane.ERROR_MESSAGE);
    }

    private static String rootMessage(Exception ex) {
        Throwable cause = ex;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? ex.getMessage() : cause.getMessage();
    }
}
