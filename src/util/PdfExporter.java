package util;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfWriter;
import entity.ChiTietSuaChua_DichVu;
import entity.ChiTietSuaChua_PhuTung;
import entity.HoaDon;
import entity.KhachHang;
import entity.PhieuTiepNhanVaSuaChua;
import entity.Xe;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Xuất phiếu sửa chữa và hóa đơn ra PDF bằng iText. */
public final class PdfExporter {
    // shortcut: dùng font Arial của Windows để có đủ dấu tiếng Việt, đóng gói font vào dự án nếu cần chạy ngoài Windows (NFR-07 chỉ yêu cầu Windows).
    private static final String DUONG_DAN_FONT = "C:/Windows/Fonts/arial.ttf";
    private static final BaseColor XANH_HOA_DON = new BaseColor(26, 65, 105);
    private static final BaseColor CHU_CHINH = new BaseColor(28, 34, 40);
    private static final BaseColor CHU_PHU = new BaseColor(78, 88, 98);
    private static final BaseColor DUONG_KE = new BaseColor(204, 212, 220);
    private static final BaseColor NEN_NHAT = new BaseColor(239, 243, 247);
    private static final DateTimeFormatter DINH_DANG_GIO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private PdfExporter() {
    }

    public static void xuatPhieuSuaChua(File tep, PhieuTiepNhanVaSuaChua p, List<ChiTietSuaChua_DichVu> dong)
            throws IOException, DocumentException {
        BaseFont goc = BaseFont.createFont(DUONG_DAN_FONT, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        Font thuong = new Font(goc, 11);
        Font dam = new Font(goc, 11, Font.BOLD);
        Font tieuDe = new Font(goc, 18, Font.BOLD);
        NumberFormat tien = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));

        Document tai = new Document();
        try (OutputStream ra = Files.newOutputStream(tep.toPath())) {
            PdfWriter.getInstance(tai, ra);
            tai.open();
            tai.add(new Paragraph("AUTORA GARAGE - PHIẾU SỬA CHỮA", tieuDe));
            tai.add(new Paragraph("Mã phiếu: " + p.getMaPhieuTNSC(), dam));
            tai.add(new Paragraph(" ", thuong));

            PdfPTable thongTin = new PdfPTable(new float[] {1, 2});
            thongTin.setWidthPercentage(100);
            String[][] truong = {
                {"Khách hàng", p.getXe().getKhachHang().getHoTen()},
                {"Số điện thoại", p.getXe().getKhachHang().getSoDienThoai()},
                {"Biển số", p.getXe().getBienSo()}, {"Xe", p.getTenXe()},
                {"Số km", String.valueOf(p.getSoKm())}, {"Mức nhiên liệu", p.getMucNhienLieu() + "%"},
                {"Trạng thái", p.getTrangThai().getText()}, {"Ưu tiên", p.getUuTien().getText()},
                {"Thời gian tiếp nhận", p.getThoiGianTiepNhan() == null ? "" : p.getThoiGianTiepNhan().format(DINH_DANG_GIO)},
                {"Dự kiến hoàn thành", p.getThoiGianDuKien() == null ? "" : p.getThoiGianDuKien().format(DINH_DANG_GIO)},
                {"Yêu cầu của khách", p.getYeuCauBanDau()}, {"Đánh giá ngoại thất", p.getTrayXuoc()},
                {"Đánh giá nội thất", p.getDanhGiaNoiThat()}, {"Tài sản trên xe", p.getTaiSanTrenXe()},
                {"Phụ tùng dự kiến", p.getPhuTungDuKien()}, {"Ghi chú kỹ thuật", p.getGhiChuKyThuat()}
            };
            for (String[] t : truong) {
                thongTin.addCell(new Phrase(t[0], dam));
                thongTin.addCell(new Phrase(t[1] == null ? "" : t[1], thuong));
            }
            tai.add(thongTin);
            tai.add(new Paragraph(" ", thuong));

            PdfPTable dichVu = new PdfPTable(new float[] {0.5f, 3, 2, 1.2f, 1.2f});
            dichVu.setWidthPercentage(100);
            for (String cot : new String[] {"STT", "Hạng mục dịch vụ", "Thợ phụ trách", "Trạng thái", "Tiền công (đ)"}) {
                dichVu.addCell(new Phrase(cot, dam));
            }
            double tong = 0;
            int stt = 1;
            for (ChiTietSuaChua_DichVu d : dong) {
                dichVu.addCell(new Phrase(String.valueOf(stt++), thuong));
                dichVu.addCell(new Phrase(d.getDichVu().getTenDichVu(), thuong));
                dichVu.addCell(new Phrase(d.getKyThuatVien() == null ? "Chờ phân công" : d.getKyThuatVien().getHoTen(), thuong));
                dichVu.addCell(new Phrase(d.getTrangThaiTienDo().getText(), thuong));
                dichVu.addCell(new Phrase(tien.format(d.getTienCongThucTe()), thuong));
                tong += d.getTienCongThucTe();
            }
            tai.add(dichVu);
            tai.add(new Paragraph("Tổng tiền công: " + tien.format(tong) + " đ", dam));
            tai.close();
        }
    }

    public static void xuatHoaDon(File tep, HoaDon hd, PhieuTiepNhanVaSuaChua tt,
            List<ChiTietSuaChua_DichVu> dichVu, List<ChiTietSuaChua_PhuTung> phuTung)
            throws IOException, DocumentException {
        BaseFont goc = BaseFont.createFont(DUONG_DAN_FONT, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        BaseFont gocDam = BaseFont.createFont("C:/Windows/Fonts/arialbd.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        Font chu = new Font(goc, 10, Font.NORMAL, CHU_CHINH);
        Font chuPhu = new Font(goc, 9, Font.NORMAL, CHU_PHU);
        Font dam = new Font(gocDam, 10, Font.NORMAL, CHU_CHINH);
        Font nhanMuc = new Font(gocDam, 10, Font.NORMAL, XANH_HOA_DON);
        NumberFormat tien = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));

        Document tai = new Document(PageSize.A4, 42, 42, 43, 55);
        try (OutputStream ra = Files.newOutputStream(tep.toPath())) {
            PdfWriter ghi = PdfWriter.getInstance(tai, ra);
            ghi.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document document) {
                    PdfContentByte canvas = writer.getDirectContent();
                    float trai = document.left();
                    float phai = document.right();
                    canvas.saveState();
                    canvas.setColorStroke(DUONG_KE);
                    canvas.setLineWidth(0.6f);
                    canvas.moveTo(trai, 41);
                    canvas.lineTo(phai, 41);
                    canvas.stroke();
                    canvas.restoreState();
                    ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                            new Phrase("AUTORA GARAGE  /  " + hd.getMaHD(), chuPhu), trai, 27, 0);
                    ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
                            new Phrase("Trang " + writer.getPageNumber(), chuPhu), phai, 27, 0);
                }
            });
            tai.addTitle("Hóa đơn thanh toán " + hd.getMaHD());
            tai.open();

            PdfPTable dauTrang = bangHoaDon(3, 1);
            PdfPCell tieuDe = oHoaDon("", chu, Element.ALIGN_LEFT, 0, 0);
            tieuDe.addElement(new Paragraph("AUTORA GARAGE", new Font(gocDam, 12, Font.NORMAL, XANH_HOA_DON)));
            Paragraph ten = new Paragraph("HÓA ĐƠN THANH TOÁN", new Font(gocDam, 25, Font.NORMAL, CHU_CHINH));
            ten.setSpacingBefore(5);
            tieuDe.addElement(ten);
            tieuDe.setPaddingBottom(15);
            tieuDe.setBorder(Rectangle.BOTTOM);
            tieuDe.setBorderColor(XANH_HOA_DON);
            tieuDe.setBorderWidth(1.4f);
            dauTrang.addCell(tieuDe);
            String ngayLap = hd.getNgayLap() == null ? "—" : hd.getNgayLap().format(DINH_DANG_GIO);
            PdfPCell ma = oHoaDon("", chu, Element.ALIGN_RIGHT, 0, 0);
            ma.setBorder(Rectangle.BOTTOM);
            ma.setBorderColor(XANH_HOA_DON);
            ma.setBorderWidth(1.4f);
            ma.setPaddingBottom(15);
            Paragraph maHD = new Paragraph(hd.getMaHD(), new Font(gocDam, 16, Font.NORMAL, XANH_HOA_DON));
            maHD.setAlignment(Element.ALIGN_RIGHT);
            ma.addElement(maHD);
            Paragraph ngay = new Paragraph("Ngày lập   " + ngayLap, chuPhu);
            ngay.setAlignment(Element.ALIGN_RIGHT);
            ngay.setSpacingBefore(4);
            ma.addElement(ngay);
            dauTrang.addCell(ma);
            tai.add(dauTrang);

            Xe xe = tt.getXe();
            KhachHang khach = xe.getKhachHang();
            PdfPTable thongTin = bangHoaDon(1, 0.10f, 1);
            thongTin.setSpacingBefore(17);
            thongTin.setKeepTogether(true);
            thongTin.addCell(nhomThongTin("KHÁCH HÀNG", khach.getHoTen(),
                    new String[][] {{"Mã khách hàng", khach.getMaKH()}, {"Điện thoại", khach.getSoDienThoai()},
                        {"Email", khach.getEmail()}, {"Địa chỉ", khach.getDiaChi()}}, nhanMuc, dam, chu, chuPhu));
            thongTin.addCell(oHoaDon("", chu, Element.ALIGN_LEFT, 0, 0));
            thongTin.addCell(nhomThongTin("THÔNG TIN XE", xe.getBienSo(),
                    new String[][] {{"Xe", FormatUtil.moTaXeDayDu(xe)}, {"VIN", xe.getSoVIN()},
                        {"Mã phiếu sửa chữa", tt.getMaPhieuTNSC()}}, nhanMuc, dam, chu, chuPhu));
            tai.add(thongTin);

            PdfPTable trangThai = bangHoaDon(1);
            trangThai.setSpacingBefore(14);
            trangThai.setKeepTogether(true);
            String lyDoHuy = hd.getLyDoHuy();
            PdfPCell oTrangThai = oHoaDon("Trạng thái thanh toán   ·   " + hd.getTrangThaiThanhToan().getText(),
                    dam, Element.ALIGN_LEFT, 9, 6);
            oTrangThai.setBackgroundColor(NEN_NHAT);
            trangThai.addCell(oTrangThai);
            if (lyDoHuy != null && !lyDoHuy.trim().isEmpty()) {
                trangThai.addCell(oHoaDon("Lý do hủy   " + lyDoHuy, chu, Element.ALIGN_LEFT, 9, 6));
            }
            tai.add(trangThai);

            int trai = Element.ALIGN_LEFT;
            int giua = Element.ALIGN_CENTER;
            int phai = Element.ALIGN_RIGHT;
            PdfPTable bangDichVu = bangHoaDon(4, 2.7f, 1.65f, 1.65f);
            themTieuDeBang(bangDichVu, "DỊCH VỤ", nhanMuc);
            if (dichVu.isEmpty()) {
                themDongTrong(bangDichVu, "Không có dịch vụ.", chuPhu);
            } else {
                int[] canLe = {trai, trai, trai, phai};
                themDongChiTiet(bangDichVu, dam, true, canLe,
                        "Hạng mục", "Kỹ thuật viên", "Trạng thái", "Tiền công (đ)");
                bangDichVu.setHeaderRows(2);
                for (ChiTietSuaChua_DichVu d : dichVu) {
                    themDongChiTiet(bangDichVu, chu, false, canLe, d.getDichVu().getMaDichVu(), chuPhu,
                            d.getDichVu().getTenDichVu(), d.getThoHienThi(), d.getTrangThaiTienDo().getText(),
                            tien.format(d.getTienCongThucTe()));
                }
            }
            tai.add(bangDichVu);

            PdfPTable bangPhuTung = bangHoaDon(4.1f, 1.1f, 2.3f, 2.5f);
            themTieuDeBang(bangPhuTung, "PHỤ TÙNG", nhanMuc);
            if (phuTung.isEmpty()) {
                themDongTrong(bangPhuTung, "Không sử dụng phụ tùng.", chuPhu);
            } else {
                int[] canLe = {trai, giua, phai, phai};
                themDongChiTiet(bangPhuTung, dam, true, canLe,
                        "Tên phụ tùng", "SL", "Đơn giá (đ)", "Thành tiền (đ)");
                bangPhuTung.setHeaderRows(2);
                for (ChiTietSuaChua_PhuTung d : phuTung) {
                    themDongChiTiet(bangPhuTung, chu, false, canLe, d.getPhuTung().getMaSKU(), chuPhu,
                            d.getPhuTung().getTenPhuTung(), String.valueOf(d.getSoLuongSuDung()),
                            tien.format(d.getGiaBanThucTe()), tien.format(controller.NghiepVuHoaDon.thanhTien(d)));
                }
            }
            tai.add(bangPhuTung);

            PdfPTable tongKet = bangHoaDon(0.9f, 1.3f);
            tongKet.setSpacingBefore(19);
            tongKet.setKeepTogether(true);
            tongKet.addCell(nhomThongTin("HÌNH THỨC THANH TOÁN", hd.getHinhThucThanhToan().getText(),
                    new String[0][0], nhanMuc, dam, chu, chuPhu));

            PdfPTable bangTong = bangHoaDon(1, 1.15f);
            double giam = hd.getTongTienGiam();
            String maKM = hd.getKhuyenMai() == null ? "" : " (" + hd.getKhuyenMai().getMaKM() + ")";
            String thueSuat = tien.format(hd.getThue() == null ? 0 : hd.getThue().getThueSuat());
            String[][] tong = {
                {"Tổng tiền công", tien.format(hd.getTongTienCong()) + " đ"},
                {"Tổng tiền phụ tùng", tien.format(hd.getTongTienPhuTung()) + " đ"},
                {"Giảm giá" + maKM, (giam > 0 ? "-" : "") + tien.format(giam) + " đ"},
                {"VAT (" + thueSuat + "%)", tien.format(hd.getTongTienVAT()) + " đ"}
            };
            for (String[] dong : tong) {
                bangTong.addCell(oHoaDon(dong[0], chu, trai, 9, 5));
                bangTong.addCell(oHoaDon(dong[1], chu, phai, 9, 5));
            }
            PdfPCell nhanTong = oHoaDon("TỔNG THANH TOÁN", nhanMuc, trai, 9, 10);
            PdfPCell tienTong = oHoaDon(tien.format(hd.getTongThanhToan()) + " đ",
                    new Font(gocDam, 18, Font.NORMAL, XANH_HOA_DON), phai, 9, 10);
            for (PdfPCell o : new PdfPCell[] {nhanTong, tienTong}) {
                o.setBackgroundColor(NEN_NHAT);
                o.setBorder(Rectangle.TOP);
                o.setBorderColor(XANH_HOA_DON);
                o.setBorderWidth(1);
                bangTong.addCell(o);
            }
            PdfPCell oBangTong = new PdfPCell(bangTong);
            oBangTong.setBorder(Rectangle.NO_BORDER);
            tongKet.addCell(oBangTong);
            tai.add(tongKet);
            tai.close();
        }
    }

    private static PdfPTable bangHoaDon(float... doRongCot) {
        PdfPTable bang = new PdfPTable(doRongCot);
        bang.setWidthPercentage(100);
        return bang;
    }

    private static PdfPCell oHoaDon(String noiDung, Font chu, int canLe, float demNgang, float demDoc) {
        PdfPCell o = new PdfPCell(new Phrase(noiDung, chu));
        o.setBorder(Rectangle.NO_BORDER);
        o.setHorizontalAlignment(canLe);
        o.setVerticalAlignment(Element.ALIGN_MIDDLE);
        o.setPaddingLeft(demNgang);
        o.setPaddingRight(demNgang);
        o.setPaddingTop(demDoc);
        o.setPaddingBottom(demDoc);
        o.setLeading(0, 1.25f);
        o.setUseAscender(true);
        o.setUseDescender(true);
        return o;
    }

    private static PdfPCell nhomThongTin(String tieuDe, String noiDung, String[][] truong,
            Font nhanMuc, Font dam, Font chu, Font chuPhu) {
        PdfPCell o = oHoaDon("", chu, Element.ALIGN_LEFT, 0, 0);
        o.setVerticalAlignment(Element.ALIGN_TOP);
        o.addElement(new Paragraph(tieuDe, nhanMuc));
        Paragraph ten = new Paragraph(noiDung, dam);
        ten.setSpacingBefore(4);
        ten.setSpacingAfter(3);
        o.addElement(ten);
        for (String[] t : truong) {
            String giaTri = t[1] == null || t[1].trim().isEmpty() ? "—" : t[1];
            Paragraph dong = new Paragraph(14, new Chunk(t[0] + "   ", chuPhu));
            dong.add(new Chunk(giaTri, chu));
            o.addElement(dong);
        }
        return o;
    }

    private static void themTieuDeBang(PdfPTable bang, String ten, Font chu) {
        bang.setSpacingBefore(16);
        bang.setSplitLate(true);
        PdfPCell tieuDe = oHoaDon(ten, chu, Element.ALIGN_LEFT, 0, 6);
        tieuDe.setColspan(bang.getNumberOfColumns());
        bang.addCell(tieuDe);
        bang.setHeaderRows(1);
    }

    private static void themDongTrong(PdfPTable bang, String noiDung, Font chu) {
        PdfPCell o = oHoaDon(noiDung, chu, Element.ALIGN_LEFT, 8, 8);
        o.setColspan(bang.getNumberOfColumns());
        o.setBorder(Rectangle.TOP | Rectangle.BOTTOM);
        o.setBorderColor(DUONG_KE);
        o.setBorderWidth(0.6f);
        bang.addCell(o);
    }

    private static void themDongChiTiet(PdfPTable bang, Font chu, boolean tieuDeCot, int[] canLe, String... noiDung) {
        themDongChiTiet(bang, chu, tieuDeCot, canLe, null, null, noiDung);
    }

    private static void themDongChiTiet(PdfPTable bang, Font chu, boolean tieuDeCot, int[] canLe,
            String ma, Font chuPhu, String... noiDung) {
        for (int i = 0; i < noiDung.length; i++) {
            PdfPCell o = oHoaDon(noiDung[i], chu, canLe[i], 8, 6);
            if (i == 0 && ma != null) {
                o.getPhrase().add(new Chunk("\n" + ma, chuPhu));
            }
            o.setBorder(Rectangle.BOTTOM);
            o.setBorderColor(DUONG_KE);
            o.setBorderWidth(0.6f);
            if (tieuDeCot) {
                o.setBackgroundColor(NEN_NHAT);
            }
            bang.addCell(o);
        }
    }
}
