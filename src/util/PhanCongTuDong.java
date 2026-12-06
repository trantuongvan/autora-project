package util;

import entity.CaLamViec;
import entity.DichVu;
import entity.NhanVien;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tự chọn kỹ thuật viên cho từng dịch vụ:
 * 1. Có kỹ năng làm được dịch vụ.
 * 2. Ưu tiên KTV đang trong ca làm việc tại thời điểm tiếp nhận.
 * 3. Số lượng công việc chưa xong ít nhất.
 * 4. Hòa số việc thì mã nhân viên nhỏ hơn.
 */
public class PhanCongTuDong {
    // shortcut: ca chạy mọi ngày nên KTV nghỉ phép vẫn được giao việc, thêm bảng lịch trực/nghỉ khi chủ cửa hàng cần.

    /** Kết quả chọn: KTV từng dịch vụ (null khi không ai làm được), ghi chú, người phụ trách và giờ dự kiến xong. */
    public static class KetQua {
        private final Map<DichVu, NhanVien> phanCong = new LinkedHashMap<>();
        private final List<String> ghiChu = new ArrayList<>();
        private NhanVien phuTrach;
        private LocalDateTime duKien;

        public Map<DichVu, NhanVien> getPhanCong() { return phanCong; }
        public List<String> getGhiChu() { return ghiChu; }
        /** Người có nhiều dịch vụ nhất trên phiếu; null khi chưa giao được dịch vụ nào. */
        public NhanVien getPhuTrach() { return phuTrach; }
        /** Giờ xong muộn nhất trong các dịch vụ đã giao (tính theo ca và thời gian chuẩn); null khi chưa giao được dịch vụ nào. */
        public LocalDateTime getDuKien() { return duKien; }

        /** Báo lại cho người dùng ai được giao việc gì; null khi chưa giao được gì và không có ghi chú. */
        public String moTa() {
            StringBuilder mo = new StringBuilder();
            for (Map.Entry<DichVu, NhanVien> dong : phanCong.entrySet()) {
                if (dong.getValue() != null) {
                    mo.append("\n- ").append(dong.getKey().getTenDichVu()).append(": ").append(dong.getValue().getHoTen());
                }
            }
            if (phuTrach != null) {
                mo.append("\nKTV phụ trách: ").append(phuTrach.getHoTen());
            }
            for (String chu : ghiChu) {
                mo.append("\nCần chú ý: ").append(chu);
            }
            return mo.length() == 0 ? null : "Đã tự phân công:" + mo;
        }
    }

    /** Người làm được một dịch vụ. */
    public static class UngVien {
        private final NhanVien nhanVien;

        public UngVien(NhanVien nhanVien) {
            this.nhanVien = nhanVien;
        }

        public NhanVien getNhanVien() { return nhanVien; }
    }

    /** Số việc chưa xong đang xếp hàng của một kỹ thuật viên. */
    public static class HangDoi {
        private int soViec;

        public HangDoi(int soViec) {
            this.soViec = Math.max(0, soViec);
        }

        public int getSoViec() { return soViec; }
    }

    private static class Tong {
        NhanVien nhanVien;
        int soViec;
        LocalDateTime xongCuoi;
    }

    private final Map<String, List<UngVien>> ungVienTheoDichVu;
    private final Map<String, HangDoi> hangDoiTheoNhanVien;

    /** Ứng viên theo mã dịch vụ và hàng đợi theo mã nhân viên. */
    public PhanCongTuDong(Map<String, List<UngVien>> ungVienTheoDichVu, Map<String, HangDoi> hangDoiTheoNhanVien) {
        this.ungVienTheoDichVu = ungVienTheoDichVu != null ? ungVienTheoDichVu : new LinkedHashMap<>();
        this.hangDoiTheoNhanVien = hangDoiTheoNhanVien != null ? hangDoiTheoNhanVien : new LinkedHashMap<>();
    }

    /**
     * Chọn lần lượt theo thứ tự dịch vụ; việc vừa giao trong phiếu này tính vào số việc cho dịch vụ kế tiếp.
     */
    public KetQua chon(LocalDateTime hienTai, List<DichVu> dichVu) {
        KetQua ketQua = new KetQua();
        if (dichVu == null || dichVu.isEmpty()) {
            return ketQua;
        }
        Map<String, Tong> tong = new LinkedHashMap<>();

        for (DichVu dv : dichVu) {
            UngVien tot = null;
            HangDoi hangTot = null;
            boolean trongCaTot = false;

            for (UngVien u : ungVienTheoDichVu.getOrDefault(dv.getMaDichVu(), Collections.emptyList())) {
                if (u == null || u.nhanVien == null || u.nhanVien.getMaNV() == null) {
                    continue;
                }
                boolean trongCa = hienTai != null && dangTrongCa(u.nhanVien.getCaLamViec(), hienTai.toLocalTime());
                HangDoi hang = hangDoiTheoNhanVien.computeIfAbsent(u.nhanVien.getMaNV(), k -> new HangDoi(0));
                boolean hon = tot == null
                        || (trongCa && !trongCaTot)
                        || (trongCa == trongCaTot && (hang.soViec < hangTot.soViec
                        || (hang.soViec == hangTot.soViec && u.nhanVien.getMaNV().compareTo(tot.nhanVien.getMaNV()) < 0)));
                if (hon) {
                    tot = u;
                    hangTot = hang;
                    trongCaTot = trongCa;
                }
            }

            if (tot == null) {
                ketQua.phanCong.put(dv, null);
                ketQua.ghiChu.add("Không có kỹ thuật viên đủ kỹ năng cho \"" + ten(dv) + "\".");
                continue;
            }
            if (!trongCaTot) {
                CaLamViec ca = tot.nhanVien.getCaLamViec();
                String thongTinCa = ca != null ? ca.toString() : "chưa gán ca";
                ketQua.ghiChu.add("Chưa có kỹ thuật viên đủ kỹ năng đang trong ca; đã giao \"" + ten(dv)
                        + "\" cho " + tot.nhanVien.getHoTen() + " (" + thongTinCa + ").");
            }

            hangTot.soViec++;
            ketQua.phanCong.put(dv, tot.nhanVien);

            Tong t = tong.computeIfAbsent(tot.nhanVien.getMaNV(), k -> new Tong());
            t.nhanVien = tot.nhanVien;
            t.soViec++;

            int phutDv = dv.getThoiGianChuan() > 0 ? dv.getThoiGianChuan() : 60;
            if (hienTai != null) {
                LocalDateTime batDau = t.xongCuoi != null ? t.xongCuoi : hienTai;
                LocalDateTime xong = congPhut(tot.nhanVien.getCaLamViec(), batDau, phutDv);
                t.xongCuoi = xong;
                if (ketQua.duKien == null || xong.isAfter(ketQua.duKien)) {
                    ketQua.duKien = xong;
                }
            }
        }

        // Chọn người phụ trách: nhiều việc nhất trong phiếu; hòa thì xong sớm hơn; hòa nữa thì mã NV nhỏ hơn
        Tong phuTrach = null;
        for (Tong t : tong.values()) {
            if (phuTrach == null || t.soViec > phuTrach.soViec
                    || (t.soViec == phuTrach.soViec && (soSanhXongCuoi(t.xongCuoi, phuTrach.xongCuoi) < 0
                    || (soSanhXongCuoi(t.xongCuoi, phuTrach.xongCuoi) == 0
                    && t.nhanVien.getMaNV().compareTo(phuTrach.nhanVien.getMaNV()) < 0)))) {
                phuTrach = t;
            }
        }
        ketQua.phuTrach = phuTrach == null ? null : phuTrach.nhanVien;
        return ketQua;
    }

    private static int soSanhXongCuoi(LocalDateTime a, LocalDateTime b) {
        if (a == null && b == null) {
            return 0;
        }
        if (a == null) {
            return 1;
        }
        if (b == null) {
            return -1;
        }
        return a.compareTo(b);
    }

    public static boolean dangTrongCa(CaLamViec ca, LocalTime gio) {
        if (ca == null || gio == null) {
            return false;
        }
        return !gio.isBefore(ca.getGioBatDau()) && gio.isBefore(ca.getGioKetThuc());
    }

    /**
     * Giờ xong khi bắt đầu lúc {@code tu} và chỉ tính thời gian nằm trong ca.
     * Trước giờ vào ca thì bắt đầu từ giờ vào ca; từ giờ tan ca trở đi thì bắt đầu ca ngày hôm sau.
     */
    public static LocalDateTime congPhut(CaLamViec ca, LocalDateTime tu, int phut) {
        if (tu == null) {
            return null;
        }
        if (phut <= 0) {
            return tu;
        }
        if (ca == null) {
            return tu.plusMinutes(phut);
        }
        long can = phut * 60L;
        LocalDateTime t = tu;
        while (true) {
            LocalDateTime vao = t.toLocalDate().atTime(ca.getGioBatDau());
            LocalDateTime ra = t.toLocalDate().atTime(ca.getGioKetThuc());
            if (t.isBefore(vao)) {
                t = vao;
            } else if (!t.isBefore(ra)) {
                t = vao.plusDays(1);
                continue;
            }
            long con = Duration.between(t, ra).getSeconds();
            if (can <= con) {
                return t.plusSeconds(can);
            }
            can -= con;
            t = vao.plusDays(1);
        }
    }

    private static String ten(DichVu dv) {
        return dv.getTenDichVu() == null ? dv.getMaDichVu() : dv.getTenDichVu();
    }
}
