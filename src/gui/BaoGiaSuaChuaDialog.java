package gui;

import entity.BaoGiaSuaChua;
import util.FormatUtil;
import util.UIComponents;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

/** Nội dung hiển thị cho khách tại quầy, dùng chung cho bản nháp và bản đã trình. */
public class BaoGiaSuaChuaDialog extends JPanel {
    private final JLabel tong = new JLabel();
    private final JPanel tuyChon = UIComponents.trong(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JPanel thaoTac = UIComponents.trong(new BorderLayout());
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "Dịch vụ / Phụ tùng", "KTV phụ trách", "SL", "Đơn giá", "Thành tiền"}, 0) {
        @Override
        public boolean isCellEditable(int row, int col) {
            return false;
        }
    };
    private final JTable tbl = new JTable(model);
    private List<BaoGiaSuaChua.Dong> dong;

    public BaoGiaSuaChuaDialog(String thongTin, List<BaoGiaSuaChua.Dong> dong) {
        super(new BorderLayout(0, 8));
        tbl.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setDong(dong);
        UIComponents.datDoRong(tbl, 85, 280, 155, 45, 100, 105);
        JScrollPane bang = new JScrollPane(tbl);
        bang.setPreferredSize(new Dimension(770, 200));
        add(new JLabel(thongTin), BorderLayout.NORTH);
        add(bang, BorderLayout.CENTER);
        JPanel duoi = UIComponents.trong(new BorderLayout(0, 4));
        duoi.add(thaoTac, BorderLayout.NORTH);
        duoi.add(tuyChon, BorderLayout.CENTER);
        duoi.add(tong, BorderLayout.SOUTH);
        add(duoi, BorderLayout.SOUTH);
    }

    public void setDong(List<BaoGiaSuaChua.Dong> duLieu) {
        tbl.clearSelection();
        dong = List.copyOf(duLieu);
        model.setRowCount(0);
        for (BaoGiaSuaChua.Dong d : dong) {
            model.addRow(new Object[]{d.ma(), d.ten(), d.tenTho() == null ? "—" : d.tenTho(), d.soLuong(),
                    FormatUtil.formatCurrency(d.donGia()), FormatUtil.formatCurrency(d.soLuong() * d.donGia())});
        }
    }

    public List<BaoGiaSuaChua.Dong> getDong() {
        return dong;
    }

    public void themNutBoPhuTung(Consumer<BaoGiaSuaChua.Dong> boPhuTung) {
        JButton nut = new JButton("Bỏ phụ tùng đã chọn");
        nut.setToolTipText("Chọn dòng phụ tùng khách không cần trong bảng.");
        nut.setEnabled(false);
        tbl.getSelectionModel().addListSelectionListener(e -> nut.setEnabled(phuTungDangChon() != null));
        nut.addActionListener(e -> {
            BaoGiaSuaChua.Dong d = phuTungDangChon();
            if (d != null) {
                boPhuTung.accept(d);
            }
        });
        thaoTac.add(nut, BorderLayout.EAST);
    }

    private BaoGiaSuaChua.Dong phuTungDangChon() {
        int hang = tbl.getSelectedRow();
        if (hang < 0) {
            return null;
        }
        BaoGiaSuaChua.Dong d = dong.get(tbl.convertRowIndexToModel(hang));
        return d.phuTung() ? d : null;
    }

    public void themTuyChon(String nhan, JComponent o) {
        tuyChon.add(new JLabel(nhan));
        tuyChon.add(o);
    }

    public void hienTong(double cong, double phuTung, double giam, double vat, double tongTien) {
        tong.setText("<html>Tiền công " + FormatUtil.formatCurrency(cong)
                + " &nbsp; | &nbsp; Phụ tùng " + FormatUtil.formatCurrency(phuTung)
                + " &nbsp; | &nbsp; Giảm " + FormatUtil.formatCurrency(giam)
                + " &nbsp; | &nbsp; VAT " + FormatUtil.formatCurrency(vat)
                + "<br><b>Tổng thanh toán " + FormatUtil.formatCurrency(tongTien) + "</b></html>");
    }
}
