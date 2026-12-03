package entity;

import java.util.Objects;

/** Một dòng NhanVien_DichVu: kỹ thuật viên làm được dịch vụ này. */
public class KyNang {
    private NhanVien nhanVien;
    private DichVu dichVu;

    public KyNang() {
    }

    public KyNang(NhanVien nhanVien, DichVu dichVu) {
        setNhanVien(nhanVien);
        setDichVu(dichVu);
    }

    public NhanVien getNhanVien() {
        return nhanVien;
    }

    public void setNhanVien(NhanVien nhanVien) {
        if (nhanVien == null) {
            throw new IllegalArgumentException("Nhân viên không được để trống.");
        }
        this.nhanVien = nhanVien;
    }

    public DichVu getDichVu() {
        return dichVu;
    }

    public void setDichVu(DichVu dichVu) {
        if (dichVu == null) {
            throw new IllegalArgumentException("Dịch vụ không được để trống.");
        }
        this.dichVu = dichVu;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        KyNang other = (KyNang) obj;
        return Objects.equals(nhanVien, other.nhanVien) && Objects.equals(dichVu, other.dichVu);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nhanVien, dichVu);
    }

    @Override
    public String toString() {
        return nhanVien + " - " + dichVu;
    }
}
