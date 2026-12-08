package util;

import controller.NghiepVuHoaDon;
import entity.ChiTietSuaChua_DichVu;
import entity.ChiTietSuaChua_PhuTung;
import entity.HoaDon;
import entity.KhachHang;
import entity.PhieuTiepNhanVaSuaChua;
import entity.Xe;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Dựng một trang đen trắng 800 × 1200 điểm in và gửi qua driver Windows của SAPO G8. */
public final class InHoaDonSapoG8 {
    private static final int RONG = 800;
    private static final int CAO = 1200;
    private static final int TRAI = 36;
    private static final int PHAI = RONG - TRAI;
    private static final int SO_DONG_CHI_TIET = 8;
    private static final Font CHU = new Font("Arial", Font.PLAIN, 26);
    private static final Font NHAN = new Font("Arial", Font.BOLD, 25);
    private static final Font CHU_NHO = CHU.deriveFont(24f);
    private static final Font CHU_DAM = NHAN.deriveFont(29f);
    private static final DateTimeFormatter NGAY_GIO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Dùng khổ giấy do driver cung cấp để Windows gửi đúng thông số tem qua USB.
    private static final String LENH_IN = """
            $ErrorActionPreference = 'Stop'
            $ProgressPreference = 'SilentlyContinue'
            [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
            Add-Type -AssemblyName System.Drawing
            $driver = 'EML-400L (4inch)'
            $khoa = [System.Threading.Mutex]::new($false, 'AUTORA_SapoG8_Print')
            $daKhoa = $false
            try {
                try { $daKhoa = $khoa.WaitOne(0) }
                catch [System.Threading.AbandonedMutexException] { $daKhoa = $true }
                if (!$daKhoa) { throw 'AUTORA đang gửi một bản in đến SAPO G8.' }

                $mayIn = @(Get-Printer -ErrorAction Stop | Where-Object DriverName -eq $driver)
                $mayDungTen = $mayIn | Where-Object Name -eq $driver | Select-Object -First 1
                if ($null -ne $mayDungTen) {
                    $ten = $mayDungTen.Name
                } elseif ($mayIn.Count -eq 1) {
                    $ten = $mayIn[0].Name
                } elseif ($mayIn.Count -eq 0) {
                    throw 'Không tìm thấy driver SAPO G8 (EML-400L (4inch)) trên Windows.'
                } else {
                    throw 'Windows có nhiều máy dùng driver EML-400L. Đặt tên EML-400L (4inch) cho hàng đợi cần in.'
                }

                $lenh = [System.Drawing.Printing.PrintDocument]::new()
                $anh = $null
                try {
                    $lenh.PrinterSettings.PrinterName = $ten
                    if (!$lenh.PrinterSettings.IsValid) {
                        throw "Windows không mở được hàng đợi in $ten."
                    }
                    if (@(Get-PrintJob -PrinterName $ten -ErrorAction Stop).Count -gt 0) {
                        throw 'Máy in đang có lệnh chờ. Kiểm tra giấy và đợi lệnh đó xử lý xong.'
                    }
                    $kho = $lenh.PrinterSettings.PaperSizes |
                        Where-Object PaperName -eq 'LABEL(100mm x 150mm)' | Select-Object -First 1
                    if ($null -eq $kho) { throw 'Driver SAPO G8 không có khổ 100 × 150 mm.' }

                    $anh = [System.Drawing.Image]::FromFile($env:AUTORA_SAPO_ANH)
                    $lenh.DefaultPageSettings.PaperSize = $kho
                    $lenh.DefaultPageSettings.Landscape = $false
                    $lenh.DefaultPageSettings.Color = $false
                    $lenh.DefaultPageSettings.Margins = [System.Drawing.Printing.Margins]::new(0,0,0,0)
                    $lenh.PrinterSettings.Copies = 1
                    $lenh.DocumentName = 'AUTORA - ' + $env:AUTORA_SAPO_MA_HD
                    $lenh.PrintController = [System.Drawing.Printing.StandardPrintController]::new()
                    $lenh.add_PrintPage({
                        param($nguon, $trang)
                        $g = $trang.Graphics
                        $g.PageUnit = [System.Drawing.GraphicsUnit]::Pixel
                        $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
                        $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
                        $g.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceCopy
                        $khung = [System.Drawing.Rectangle]::new(0, 0, $anh.Width, $anh.Height)
                        $g.DrawImage($anh, $khung, $khung, [System.Drawing.GraphicsUnit]::Pixel)
                        $trang.HasMorePages = $false
                    })
                    $lenh.Print()
                } finally {
                    $lenh.Dispose()
                    if ($null -ne $anh) { $anh.Dispose() }
                }
            } catch {
                [Console]::Error.WriteLine($_.Exception.Message)
                exit 1
            } finally {
                if ($daKhoa) { $khoa.ReleaseMutex() }
                $khoa.Dispose()
            }
            """;

    private InHoaDonSapoG8() {
    }

    public static void in(HoaDon hd, PhieuTiepNhanVaSuaChua phieu, List<ChiTietSuaChua_DichVu> dichVu,
            List<ChiTietSuaChua_PhuTung> phuTung) throws IOException {
        String thuMucWindows = System.getenv("SystemRoot");
        if (thuMucWindows == null) {
            throw new IOException("In trực tiếp lên SAPO G8 cần driver Windows.");
        }
        Path powershell = Path.of(thuMucWindows, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
        Path tep = Files.createTempFile("autora-hoa-don-", ".png");
        try {
            ImageIO.write(taoAnh(hd, phieu, dichVu, phuTung), "png", tep.toFile());
            String lenh = Base64.getEncoder().encodeToString(LENH_IN.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder cauHinh = new ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-STA", "-EncodedCommand", lenh);
            cauHinh.environment().put("AUTORA_SAPO_ANH", tep.toString());
            cauHinh.environment().put("AUTORA_SAPO_MA_HD", hd.getMaHD());
            Process tienTrinh = cauHinh.redirectErrorStream(true).start();
            try {
                if (!tienTrinh.waitFor(35, TimeUnit.SECONDS)) {
                    throw new IOException("Chưa xác nhận được lệnh in. Kiểm tra hàng đợi và khe ra giấy trước khi thử lại.");
                }
                if (tienTrinh.exitValue() != 0) {
                    String loi = new String(tienTrinh.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
                    throw new IOException(loi.isEmpty() ? "Windows báo lỗi khi gửi lệnh in SAPO G8." : loi);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Quá trình gửi lệnh in bị gián đoạn. Hãy kiểm tra hàng đợi.", ex);
            } finally {
                if (tienTrinh.isAlive()) {
                    tienTrinh.destroyForcibly();
                }
            }
        } finally {
            try {
                Files.deleteIfExists(tep);
            } catch (IOException ex) {
                tep.toFile().deleteOnExit();
            }
        }
    }

    private static BufferedImage taoAnh(HoaDon hd, PhieuTiepNhanVaSuaChua phieu,
            List<ChiTietSuaChua_DichVu> dichVu, List<ChiTietSuaChua_PhuTung> phuTung) {
        BufferedImage anh = new BufferedImage(RONG, CAO, BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D g = anh.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, RONG, CAO);
            g.setColor(Color.BLACK);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            Xe xe = phieu.getXe();
            KhachHang kh = xe.getKhachHang();
            NumberFormat tien = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));

            viet(g, "AUTORA GARAGE", NHAN, TRAI, 55, PHAI - TRAI);
            viet(g, "HÓA ĐƠN THANH TOÁN", NHAN.deriveFont(43f), TRAI, 109, PHAI - TRAI);
            vietHaiCot(g, hd.getMaHD(), hd.getNgayLap() == null ? "" : hd.getNgayLap().format(NGAY_GIO),
                    CHU_DAM, CHU, 151);
            ke(g, 176, 3);

            int cotXe = 425;
            int rongTrai = cotXe - TRAI - 20;
            int rongXe = PHAI - cotXe;
            viet(g, "KHÁCH HÀNG", NHAN, TRAI, 215, rongTrai);
            viet(g, "THÔNG TIN XE", NHAN, cotXe, 215, rongXe);
            viet(g, kh.getHoTen(), CHU_DAM, TRAI, 255, rongTrai);
            viet(g, xe.getBienSo(), CHU_DAM, cotXe, 255, rongXe);
            viet(g, kh.getSoDienThoai(), CHU, TRAI, 290, rongTrai);
            String namXe = xe.getDoiXe() == null ? "" : " · Đời " + xe.getDoiXe();
            viet(g, xe.getHangXe() + " " + xe.getDongXe() + namXe, CHU, cotXe, 290, rongXe);
            viet(g, kh.getMaKH(), CHU_NHO, TRAI, 323, rongTrai);
            viet(g, "VIN " + (xe.getSoVIN() == null ? "—" : xe.getSoVIN()), CHU_NHO, cotXe, 323, rongXe);
            vietHaiCot(g, "Mã phiếu " + phieu.getMaPhieuTNSC(), hd.getTrangThaiThanhToan().getText(),
                    CHU_NHO, NHAN, 356);
            int y = 376;
            if (hd.getLyDoHuy() != null && !hd.getLyDoHuy().isBlank()) {
                viet(g, "Lý do hủy: " + hd.getLyDoHuy(), CHU_NHO, TRAI, y + 15, PHAI - TRAI);
                y += 36;
            }
            ke(g, y, 2);

            List<Dong> cong = dichVu.stream()
                    .map(d -> new Dong(d.getDichVu().getTenDichVu(), tien.format(d.getTienCongThucTe()))).toList();
            List<Dong> vatTu = phuTung.stream()
                    .map(d -> new Dong(d.getPhuTung().getTenPhuTung() + " × " + d.getSoLuongSuDung(),
                            tien.format(NghiepVuHoaDon.thanhTien(d)))).toList();
            int gioiHanCong = SO_DONG_CHI_TIET - Math.min(Math.max(1, vatTu.size()), SO_DONG_CHI_TIET / 2);
            int soDongCong = Math.min(Math.max(1, cong.size()), gioiHanCong);
            y = veMuc(g, y, "DỊCH VỤ", "TIỀN CÔNG (Đ)", cong, soDongCong);
            y = veMuc(g, y, "PHỤ TÙNG", "THÀNH TIỀN (Đ)", vatTu, SO_DONG_CHI_TIET - soDongCong);

            vietHaiCot(g, "Tổng tiền công", tien.format(hd.getTongTienCong()), CHU, CHU, y + 37);
            vietHaiCot(g, "Tổng tiền phụ tùng", tien.format(hd.getTongTienPhuTung()), CHU, CHU, y + 72);
            String km = hd.getKhuyenMai() == null ? "" : " (" + hd.getKhuyenMai().getMaKM() + ")";
            String giam = (hd.getTongTienGiam() > 0 ? "-" : "") + tien.format(hd.getTongTienGiam());
            vietHaiCot(g, "Giảm giá" + km, giam, CHU, CHU, y + 107);
            double thueSuat = hd.getThue() == null ? 0 : hd.getThue().getThueSuat();
            vietHaiCot(g, "VAT (" + tien.format(thueSuat) + "%)", tien.format(hd.getTongTienVAT()), CHU, CHU, y + 142);
            ke(g, y + 165, 3);
            vietHaiCot(g, "TỔNG THANH TOÁN", tien.format(hd.getTongThanhToan()) + " đ",
                    CHU_DAM, NHAN.deriveFont(43f), y + 216);
            ke(g, y + 235, 3);
            vietHaiCot(g, "Hình thức thanh toán", hd.getHinhThucThanhToan().getText(), CHU_NHO, NHAN, y + 272);
            return anh;
        } finally {
            g.dispose();
        }
    }

    private record Dong(String ten, String tien) {
    }

    private static int veMuc(Graphics2D g, int y, String tieuDe, String tieuDeTien, List<Dong> dong, int gioiHan) {
        vietHaiCot(g, tieuDe, tieuDeTien, CHU_DAM, NHAN, y += 39);
        int soDong = dong.size() > gioiHan ? gioiHan - 1 : dong.size();
        for (Dong d : dong.subList(0, soDong)) {
            vietHaiCot(g, d.ten(), d.tien(), CHU, CHU, y += 36);
        }
        if (dong.isEmpty()) {
            viet(g, "Không phát sinh", CHU_NHO, TRAI, y += 36, PHAI - TRAI);
        } else if (soDong < dong.size()) {
            viet(g, "Còn " + (dong.size() - soDong) + " dòng · Xem bản PDF", CHU_NHO, TRAI, y += 36, PHAI - TRAI);
        }
        ke(g, y += 19, 2);
        return y;
    }

    private static void ke(Graphics2D g, int y, int net) {
        g.fillRect(TRAI, y, PHAI - TRAI, net);
    }

    private static void vietHaiCot(Graphics2D g, String trai, String phai, Font fontTrai, Font fontPhai, int y) {
        g.setFont(fontPhai);
        int x = PHAI - g.getFontMetrics().stringWidth(phai);
        g.drawString(phai, x, y);
        viet(g, trai, fontTrai, TRAI, y, x - TRAI - 20);
    }

    private static void viet(Graphics2D g, String chu, Font font, int x, int y, int rong) {
        String noiDung = chu == null || chu.isBlank() ? "—" : chu.replaceAll("\\s+", " ").strip();
        g.setFont(font);
        FontMetrics co = g.getFontMetrics();
        if (co.stringWidth(noiDung) > rong) {
            int cuoi = noiDung.length();
            while (cuoi > 0 && co.stringWidth(noiDung.substring(0, cuoi) + "…") > rong) {
                cuoi = noiDung.offsetByCodePoints(cuoi, -1);
            }
            noiDung = noiDung.substring(0, cuoi).stripTrailing() + "…";
        }
        g.drawString(noiDung, x, y);
    }
}
