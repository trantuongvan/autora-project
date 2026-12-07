package gui;

import entity.BaoGiaSuaChua;
import util.FormatUtil;
import util.UIComponents;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Phiếu chỉ đọc để trình khách. Chỉnh sửa dịch vụ và phụ tùng ở màn hình chi tiết. */
public class BaoGiaSuaChuaDialog extends JPanel {
    private final JLabel tong = new JLabel();
    private final JLabel ghiChu = new JLabel();

    public BaoGiaSuaChuaDialog(String thongTin, List<BaoGiaSuaChua.Dong> dong) {
        super(new BorderLayout(0, 10));
        add(new JLabel(thongTin), BorderLayout.NORTH);

        JPanel cacMuc = UIComponents.trong(null);
        cacMuc.setLayout(new BoxLayout(cacMuc, BoxLayout.Y_AXIS));
        cacMuc.add(taoMuc("Dịch vụ", dong.stream().filter(d -> !d.phuTung()).toList(), false));
        cacMuc.add(Box.createVerticalStrut(8));
        cacMuc.add(taoMuc("Phụ tùng", dong.stream().filter(BaoGiaSuaChua.Dong::phuTung).toList(), true));
        add(cacMuc, BorderLayout.CENTER);

        JPanel duoi = UIComponents.trong(new BorderLayout(0, 4));
        ghiChu.setVisible(false);
        duoi.add(ghiChu, BorderLayout.NORTH);
        duoi.add(tong, BorderLayout.CENTER);
        add(duoi, BorderLayout.SOUTH);
    }

    private static JPanel taoMuc(String nhan, List<BaoGiaSuaChua.Dong> dong, boolean phuTung) {
        JPanel muc = UIComponents.trong(new BorderLayout(0, 4));
        muc.add(new JLabel(nhan), BorderLayout.NORTH);
        if (dong.isEmpty()) {
            muc.add(new JLabel(phuTung ? "Không có phụ tùng" : "Không có dịch vụ"), BorderLayout.CENTER);
            return muc;
        }
        DefaultTableModel model = phuTung
                ? UIComponents.modelKhongSua("Mã SKU", "Tên phụ tùng", "SL", "Đơn giá", "Thành tiền")
                : UIComponents.modelKhongSua("Mã", "Tên dịch vụ", "KTV phụ trách", "Tiền công");
        for (BaoGiaSuaChua.Dong d : dong) {
            String gia = FormatUtil.formatCurrency(d.donGia());
            model.addRow(phuTung
                    ? new Object[]{d.ma(), d.ten(), d.soLuong(), gia, FormatUtil.formatCurrency(d.soLuong() * d.donGia())}
                    : new Object[]{d.ma(), d.ten(), d.tenTho() == null ? "—" : d.tenTho(), gia});
        }
        JTable tbl = new JTable(model);
        UIComponents.datDoRong(tbl, phuTung ? new int[]{105, 320, 45, 130, 130} : new int[]{85, 340, 180, 120});
        JScrollPane bang = new JScrollPane(tbl);
        bang.setPreferredSize(new Dimension(770, tbl.getTableHeader().getPreferredSize().height
                + tbl.getRowHeight() * Math.min(6, dong.size()) + 4));
        muc.add(bang, BorderLayout.CENTER);
        return muc;
    }

    public void hienGhiChu(String noiDung) {
        ghiChu.setText("Ghi chú xác nhận: " + noiDung);
        ghiChu.setVisible(true);
    }

    public void hienTong(double cong, double phuTung, double giam, double vat, double tongTien) {
        tong.setText("<html>Tiền công " + FormatUtil.formatCurrency(cong)
                + " &nbsp; | &nbsp; Phụ tùng " + FormatUtil.formatCurrency(phuTung)
                + " &nbsp; | &nbsp; Giảm " + FormatUtil.formatCurrency(giam)
                + " &nbsp; | &nbsp; VAT " + FormatUtil.formatCurrency(vat)
                + "<br><b>Tổng thanh toán " + FormatUtil.formatCurrency(tongTien) + "</b></html>");
    }
}
