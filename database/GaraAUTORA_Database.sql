USE master;
GO

IF EXISTS (SELECT name FROM sys.databases WHERE name = N'GaraAUTORA')
BEGIN
    ALTER DATABASE GaraAUTORA SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE GaraAUTORA;
END
GO

CREATE DATABASE GaraAUTORA;
GO

USE GaraAUTORA;
GO

-- Chỉ mục có điều kiện của HoaDon cần tùy chọn này; sqlcmd mặc định tắt nó.
SET QUOTED_IDENTIFIER ON;
GO

-- ==============================================================
-- 1. TẠO CÁC BẢNG DANH MỤC ĐỘC LẬP (BÊN 1)
-- ==============================================================

-- 1.0. Bảng Ca làm việc (ca cố định, áp dụng mọi ngày)
CREATE TABLE CaLamViec (
    maCa VARCHAR(20) PRIMARY KEY,
    tenCa NVARCHAR(50) NOT NULL,
    gioBatDau TIME NOT NULL,
    gioKetThuc TIME NOT NULL
);
GO

-- 1.1. Bảng Nhân viên
CREATE TABLE NhanVien (
    maNV VARCHAR(20) PRIMARY KEY,
    hoTen NVARCHAR(100) NOT NULL,
    soDienThoai VARCHAR(15) NOT NULL UNIQUE,
    diaChi NVARCHAR(255),
    viTriLamViec NVARCHAR(50) NOT NULL, -- 'Chủ cửa hàng', 'Lễ tân', 'Kỹ thuật viên', 'Thủ kho'
    maCa VARCHAR(20) NULL,
    CONSTRAINT FK_NhanVien_CaLamViec FOREIGN KEY (maCa) REFERENCES CaLamViec(maCa)
);
GO

-- 1.2. Bảng Khách hàng
CREATE TABLE KhachHang (
    maKH VARCHAR(20) PRIMARY KEY,
    hoTen NVARCHAR(100) NOT NULL,
    soDienThoai VARCHAR(15) NOT NULL UNIQUE,
    diaChi NVARCHAR(255),
    email VARCHAR(100),
    maSoThue VARCHAR(50),
    loaiKhachHang NVARCHAR(50) DEFAULT N'Khách vãng lai', -- 'Khách vãng lai', 'Thành viên', 'VIP'
    duocGhiNo BIT DEFAULT 0 -- 1: Cho phép ghi nợ, 0: Không
);
GO

-- 1.3. Bảng Danh mục Dịch vụ
CREATE TABLE DichVu (
    maDichVu VARCHAR(20) PRIMARY KEY,
    tenDichVu NVARCHAR(150) NOT NULL,
    tienCong FLOAT NOT NULL DEFAULT 0,
    thoiGianChuan INT NOT NULL DEFAULT 60 -- Số phút chuẩn để làm xong dịch vụ
);
GO

-- 1.4. Bảng Danh mục Phụ tùng
CREATE TABLE PhuTung (
    maSKU VARCHAR(30) PRIMARY KEY,
    tenPhuTung NVARCHAR(150) NOT NULL,
    hangSanXuat NVARCHAR(100),
    viTriLuuKho NVARCHAR(50),
    giaNhap FLOAT NOT NULL DEFAULT 0,
    giaBanLe FLOAT NOT NULL DEFAULT 0,
    soLuongTon INT NOT NULL DEFAULT 0,
    nguongCanhBao INT NOT NULL DEFAULT 5
);
GO

-- 1.5. Bảng Nhà cung cấp
CREATE TABLE NhaCungCap (
    maNCC VARCHAR(20) PRIMARY KEY,
    tenNCC NVARCHAR(150) NOT NULL,
    soDienThoai VARCHAR(15),
    diaChi NVARCHAR(255)
);
GO

-- 1.6. Bảng Khuyến mãi
CREATE TABLE KhuyenMai (
    maKM VARCHAR(20) PRIMARY KEY,
    tenChuongTrinh NVARCHAR(150) NOT NULL,
    hinhThuc NVARCHAR(50) NOT NULL, -- 'Giảm %' hoặc 'Giảm tiền mặt'
    giaTri FLOAT NOT NULL DEFAULT 0,
    thoiGianBatDau DATETIME NOT NULL,
    thoiGianKetThuc DATETIME NOT NULL,
    trangThai BIT DEFAULT 1,
    phamViApDung NVARCHAR(50) NOT NULL DEFAULT N'Tổng hóa đơn', -- 'Tổng hóa đơn', 'Nhóm dịch vụ', 'Phụ tùng'
    soLuotToiDa INT NULL, -- NULL: không giới hạn; báo giá đã chốt giữ lượt khuyến mãi
    ghiChu NVARCHAR(500)
);
GO

-- 1.7. Bảng Thuế
CREATE TABLE Thue (
    maThue VARCHAR(20) PRIMARY KEY,
    tenLoaiThue NVARCHAR(100) NOT NULL,
    thueSuat FLOAT NOT NULL DEFAULT 8.0 -- % (Ví dụ: 8.0 hoặc 10.0)
);
GO

-- ==============================================================
-- 2. TẠO CÁC BẢNG CÓ QUAN HỆ KHÓA NGOẠI (BÊN N)
-- ==============================================================

-- 2.1. Bảng Tài khoản
CREATE TABLE TaiKhoan (
    tenDangNhap VARCHAR(50) PRIMARY KEY,
    matKhau VARCHAR(255) NOT NULL,
    vaiTro NVARCHAR(50) NOT NULL,
    trangThai BIT DEFAULT 1,
    maNV VARCHAR(20) NOT NULL UNIQUE,
    CONSTRAINT FK_TaiKhoan_NhanVien FOREIGN KEY (maNV) REFERENCES NhanVien(maNV) ON DELETE CASCADE
);
GO

-- 2.1b. Kỹ năng của kỹ thuật viên: một dòng là KTV làm được dịch vụ đó
CREATE TABLE NhanVien_DichVu (
    maNV VARCHAR(20) NOT NULL,
    maDichVu VARCHAR(20) NOT NULL,
    PRIMARY KEY (maNV, maDichVu),
    CONSTRAINT FK_NVDV_NhanVien FOREIGN KEY (maNV) REFERENCES NhanVien(maNV) ON DELETE CASCADE,
    CONSTRAINT FK_NVDV_DichVu FOREIGN KEY (maDichVu) REFERENCES DichVu(maDichVu)
);
GO

-- 2.2. Bảng Xe
CREATE TABLE Xe (
    bienSo VARCHAR(20) PRIMARY KEY,
    soVIN VARCHAR(50), -- Số khung / Số VIN (17 ký tự)
    hangXe NVARCHAR(50) NOT NULL,
    dongXe NVARCHAR(50),
    doiXe INT, -- Năm sản xuất (VD: 2022)
    mauSon NVARCHAR(50), -- Màu sơn xe
    maKH VARCHAR(20) NOT NULL,
    CONSTRAINT FK_Xe_KhachHang FOREIGN KEY (maKH) REFERENCES KhachHang(maKH)
);
GO

-- 2.3. Bảng Lịch hẹn (xóa khách thì xóa lịch hẹn; xóa xe thì lịch hẹn còn lại nhưng không gắn xe)
CREATE TABLE LichHen (
    maLichHen VARCHAR(20) PRIMARY KEY, -- LH00001
    thoiGianHen DATETIME NOT NULL,
    ghiChu NVARCHAR(255) NULL,
    trangThai NVARCHAR(30) NOT NULL DEFAULT N'Đang hẹn', -- 'Đang hẹn', 'Đã đến', 'Đã hủy'
    maKH VARCHAR(20) NOT NULL,
    bienSo VARCHAR(20) NULL,
    CONSTRAINT FK_LichHen_KhachHang FOREIGN KEY (maKH) REFERENCES KhachHang(maKH) ON DELETE CASCADE,
    CONSTRAINT FK_LichHen_Xe FOREIGN KEY (bienSo) REFERENCES Xe(bienSo) ON DELETE SET NULL
);
GO

-- ==============================================================
-- 3. TẠO CÁC BẢNG NGHIỆP VỤ CHÍNH
-- ==============================================================

-- 3.1. Bảng Phiếu Tiếp Nhận & Sửa Chữa
CREATE TABLE PhieuTiepNhanVaSuaChua (
    maPhieuTNSC VARCHAR(30) PRIMARY KEY,
    yeuCauBanDau NVARCHAR(500),
    soKm INT DEFAULT 0,
    mucNhienLieu FLOAT DEFAULT 50.0,
    trayXuoc NVARCHAR(255), -- Đánh giá ngoại thất
    danhGiaNoiThat NVARCHAR(255),
    taiSanTrenXe NVARCHAR(255),
    ghiChu NVARCHAR(500),
    phuTungDuKien NVARCHAR(500),
    ghiChuKyThuat NVARCHAR(500),
    uuTien NVARCHAR(20) NOT NULL DEFAULT N'Thường', -- 'Thường', 'Khẩn'
    thoiGianTiepNhan DATETIME DEFAULT GETDATE(),
    thoiGianDuKien DATETIME,
    trangThai NVARCHAR(50) DEFAULT N'Chờ kiểm tra', -- 'Chờ kiểm tra', 'Đang sửa', 'Chờ phụ tùng', 'Hoàn thành', 'Đã hủy'
    bienSo VARCHAR(20) NOT NULL,
    maNV_LapPhieu VARCHAR(20) NOT NULL,
    maNV_PhuTrach VARCHAR(20) NULL,
    canBaoGia BIT NOT NULL CONSTRAINT DF_PTNSC_CanBaoGia DEFAULT 0,
    chiKiemTra BIT NOT NULL CONSTRAINT DF_PTNSC_ChiKiemTra DEFAULT 0,
    maKH VARCHAR(20) NOT NULL, -- Chủ xe lúc tiếp nhận: xe đổi chủ về sau thì phiếu và hóa đơn cũ vẫn đúng người
    CONSTRAINT FK_PTNSC_Xe FOREIGN KEY (bienSo) REFERENCES Xe(bienSo),
    CONSTRAINT FK_PTNSC_KhachHang FOREIGN KEY (maKH) REFERENCES KhachHang(maKH),
    CONSTRAINT FK_PTNSC_NhanVien FOREIGN KEY (maNV_LapPhieu) REFERENCES NhanVien(maNV),
    CONSTRAINT FK_PTNSC_PhuTrach FOREIGN KEY (maNV_PhuTrach) REFERENCES NhanVien(maNV)
);
GO

-- 3.2. Bảng Phiếu Yêu Cầu Xuất Kho (KTV xin phụ tùng)
CREATE TABLE PhieuYeuCauXuatKho (
    maPhieuYC VARCHAR(30) PRIMARY KEY,
    ngayYeuCau DATETIME NOT NULL DEFAULT GETDATE(),
    ngayXuat DATETIME,
    trangThai NVARCHAR(50) DEFAULT N'Chờ xuất', -- 'Chờ xuất', 'Đã xuất', 'Từ chối'
    maPhieuTNSC VARCHAR(30) NOT NULL,
    maNV_KyThuat VARCHAR(20) NOT NULL,
    maNV_ThuKho VARCHAR(20),
    phienBanBaoGia INT NULL,
    lyDoTuChoi NVARCHAR(255) NULL,
    CONSTRAINT FK_PYC_PTNSC FOREIGN KEY (maPhieuTNSC) REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC),
    CONSTRAINT FK_PYC_KTV FOREIGN KEY (maNV_KyThuat) REFERENCES NhanVien(maNV),
    CONSTRAINT FK_PYC_ThuKho FOREIGN KEY (maNV_ThuKho) REFERENCES NhanVien(maNV)
);
GO

-- 3.3. Bảng Phiếu Nhập Kho
CREATE TABLE PhieuNhapKho (
    maPhieuNhap VARCHAR(30) PRIMARY KEY,
    ngayNhap DATETIME NOT NULL DEFAULT GETDATE(),
    tongTienNhap FLOAT DEFAULT 0,
    maNCC VARCHAR(20) NOT NULL,
    maNV_ThuKho VARCHAR(20) NOT NULL,
    CONSTRAINT FK_PNK_NCC FOREIGN KEY (maNCC) REFERENCES NhaCungCap(maNCC),
    CONSTRAINT FK_PNK_NhanVien FOREIGN KEY (maNV_ThuKho) REFERENCES NhanVien(maNV)
);
GO

-- 3.4. Bảng Hóa Đơn
CREATE TABLE HoaDon (
    maHD VARCHAR(30) PRIMARY KEY,
    tongTienCong FLOAT DEFAULT 0,
    tongTienPhuTung FLOAT DEFAULT 0,
    tongTienGiam FLOAT DEFAULT 0,
    tongTienVAT FLOAT DEFAULT 0,
    tongThanhToan FLOAT DEFAULT 0,
    hinhThucThanhToan NVARCHAR(50) DEFAULT N'Tiền mặt', -- 'Tiền mặt', 'Chuyển khoản', 'Công nợ'
    trangThaiThanhToan NVARCHAR(50) DEFAULT N'Đã thanh toán', -- 'Đã thanh toán', 'Công nợ', 'Đã hủy'
    lyDoHuy NVARCHAR(255),
    ngayLap DATETIME DEFAULT GETDATE(),
    ngayThanhToan DATETIME NULL, -- Ngày thu tiền; doanh thu tính theo ngày này. NULL: công nợ chưa thu
    maPhieuTNSC VARCHAR(30) NOT NULL,
    maNV_Lap VARCHAR(20) NOT NULL,
    maKM VARCHAR(20) NULL,
    maThue VARCHAR(20) NULL,
    CONSTRAINT FK_HoaDon_PTNSC FOREIGN KEY (maPhieuTNSC) REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC),
    CONSTRAINT FK_HoaDon_NhanVien FOREIGN KEY (maNV_Lap) REFERENCES NhanVien(maNV),
    CONSTRAINT FK_HoaDon_KhuyenMai FOREIGN KEY (maKM) REFERENCES KhuyenMai(maKM),
    CONSTRAINT FK_HoaDon_Thue FOREIGN KEY (maThue) REFERENCES Thue(maThue)
);
GO

-- Mỗi phiếu chỉ có một hóa đơn còn hiệu lực; hóa đơn đã hủy được giữ lại nên phiếu có thể lập hóa đơn mới.
CREATE UNIQUE INDEX UX_HoaDon_PhieuConHieuLuc ON HoaDon(maPhieuTNSC) WHERE trangThaiThanhToan <> N'Đã hủy';
GO

-- 3.5. Bảng Phiếu Bàn Giao Xe (Xuất Xưởng)
CREATE TABLE PhieuBanGiao (
    maPhieuBG VARCHAR(30) PRIMARY KEY,
    ngayBanGiao DATETIME DEFAULT GETDATE(),
    xacNhanHoanTat BIT DEFAULT 1,
    xacNhanThanhToan BIT DEFAULT 1,
    chuKyKhachHang NVARCHAR(255),
    maPhieuTNSC VARCHAR(30) NOT NULL UNIQUE,
    maNV_BanGiao VARCHAR(20) NOT NULL,
    CONSTRAINT FK_PBG_PTNSC FOREIGN KEY (maPhieuTNSC) REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC),
    CONSTRAINT FK_PBG_NhanVien FOREIGN KEY (maNV_BanGiao) REFERENCES NhanVien(maNV)
);
GO

-- ==============================================================
-- 4. TẠO CÁC BẢNG CHI TIẾT (QUAN HỆ NHIỀU - NHIỀU)
-- ==============================================================

-- 4.1. Chi tiết dịch vụ sửa chữa
CREATE TABLE ChiTietSuaChua_DichVu (
    maPhieuTNSC VARCHAR(30) NOT NULL,
    maDichVu VARCHAR(20) NOT NULL,
    maNV_KyThuat VARCHAR(20),
    trangThaiTienDo NVARCHAR(50) DEFAULT N'Chờ sửa', -- 'Chờ sửa', 'Đang sửa', 'Hoàn thành'
    tienCongThucTe FLOAT NOT NULL DEFAULT 0,
    PRIMARY KEY (maPhieuTNSC, maDichVu),
    CONSTRAINT FK_CTDV_PTNSC FOREIGN KEY (maPhieuTNSC) REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC) ON DELETE CASCADE,
    CONSTRAINT FK_CTDV_DichVu FOREIGN KEY (maDichVu) REFERENCES DichVu(maDichVu),
    CONSTRAINT FK_CTDV_KTV FOREIGN KEY (maNV_KyThuat) REFERENCES NhanVien(maNV)
);
GO

-- 4.2. Chi tiết phụ tùng sửa chữa (Thực tế đã gắn vào xe)
CREATE TABLE ChiTietSuaChua_PhuTung (
    maPhieuTNSC VARCHAR(30) NOT NULL,
    maSKU VARCHAR(30) NOT NULL,
    soLuongSuDung INT NOT NULL DEFAULT 1,
    giaBanThucTe FLOAT NOT NULL DEFAULT 0,
    PRIMARY KEY (maPhieuTNSC, maSKU),
    CONSTRAINT FK_CTPT_PTNSC FOREIGN KEY (maPhieuTNSC) REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC) ON DELETE CASCADE,
    CONSTRAINT FK_CTPT_PhuTung FOREIGN KEY (maSKU) REFERENCES PhuTung(maSKU)
);
GO

-- 4.3. Chi tiết phiếu yêu cầu xuất kho
CREATE TABLE ChiTietYeuCauXuatKho (
    maPhieuYC VARCHAR(30) NOT NULL,
    maSKU VARCHAR(30) NOT NULL,
    soLuong INT NOT NULL DEFAULT 1,
    PRIMARY KEY (maPhieuYC, maSKU),
    CONSTRAINT FK_CTYC_PYC FOREIGN KEY (maPhieuYC) REFERENCES PhieuYeuCauXuatKho(maPhieuYC) ON DELETE CASCADE,
    CONSTRAINT FK_CTYC_PhuTung FOREIGN KEY (maSKU) REFERENCES PhuTung(maSKU)
);
GO

-- 4.4. Chi tiết nhập kho
CREATE TABLE ChiTietNhapKho (
    maPhieuNhap VARCHAR(30) NOT NULL,
    maSKU VARCHAR(30) NOT NULL,
    soLuongNhap INT NOT NULL DEFAULT 1,
    giaNhapThucTe FLOAT NOT NULL DEFAULT 0,
    PRIMARY KEY (maPhieuNhap, maSKU),
    CONSTRAINT FK_CTNK_PNK FOREIGN KEY (maPhieuNhap) REFERENCES PhieuNhapKho(maPhieuNhap) ON DELETE CASCADE,
    CONSTRAINT FK_CTNK_PhuTung FOREIGN KEY (maSKU) REFERENCES PhuTung(maSKU)
);
GO

-- 4.5. Báo giá sửa chữa và phụ tùng dự kiến
CREATE TABLE PhuTungDuKienBaoGia (
    maPhieuTNSC VARCHAR(30) NOT NULL REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC) ON DELETE CASCADE,
    maSKU VARCHAR(30) NOT NULL REFERENCES PhuTung(maSKU),
    soLuong INT NOT NULL CHECK (soLuong > 0),
    PRIMARY KEY (maPhieuTNSC, maSKU)
);

CREATE TABLE BaoGiaSuaChua (
    maPhieuTNSC VARCHAR(30) NOT NULL REFERENCES PhieuTiepNhanVaSuaChua(maPhieuTNSC) ON DELETE CASCADE,
    phienBan INT NOT NULL,
    trangThai VARCHAR(20) NOT NULL CHECK (trangThai IN ('CHO_XAC_NHAN', 'DA_CHOT', 'HET_HIEU_LUC', 'TU_CHOI')),
    maNV_Lap VARCHAR(20) NOT NULL REFERENCES NhanVien(maNV),
    ngayLap DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    maNV_XacNhan VARCHAR(20) NULL REFERENCES NhanVien(maNV),
    ngayXacNhan DATETIME2 NULL,
    ghiChuXacNhan NVARCHAR(500) NULL,
    maThue VARCHAR(20) NOT NULL REFERENCES Thue(maThue),
    thueSuat FLOAT NOT NULL,
    maKM VARCHAR(20) NULL REFERENCES KhuyenMai(maKM),
    tienCong DECIMAL(18,0) NOT NULL,
    tienPhuTung DECIMAL(18,0) NOT NULL,
    tienGiam DECIMAL(18,0) NOT NULL,
    tienVAT DECIMAL(18,0) NOT NULL,
    tongTien DECIMAL(18,0) NOT NULL,
    PRIMARY KEY (maPhieuTNSC, phienBan)
);
CREATE UNIQUE INDEX UX_BaoGia_DaChot ON BaoGiaSuaChua(maPhieuTNSC) WHERE trangThai = 'DA_CHOT';
CREATE UNIQUE INDEX UX_BaoGia_ChoXacNhan ON BaoGiaSuaChua(maPhieuTNSC) WHERE trangThai = 'CHO_XAC_NHAN';
ALTER TABLE PhieuYeuCauXuatKho ADD CONSTRAINT FK_PYC_BaoGia
    FOREIGN KEY (maPhieuTNSC, phienBanBaoGia) REFERENCES BaoGiaSuaChua(maPhieuTNSC, phienBan);
CREATE UNIQUE INDEX UX_PYC_BaoGia_ChoXuat ON PhieuYeuCauXuatKho(maPhieuTNSC, phienBanBaoGia)
    WHERE phienBanBaoGia IS NOT NULL AND trangThai = N'Chờ xuất';

CREATE TABLE ChiTietBaoGia (
    maPhieuTNSC VARCHAR(30) NOT NULL,
    phienBan INT NOT NULL,
    loai CHAR(1) NOT NULL CHECK (loai IN ('D', 'P')),
    maHangMuc VARCHAR(30) NOT NULL,
    tenHangMuc NVARCHAR(255) NOT NULL,
    maTho VARCHAR(20) NULL,
    tenTho NVARCHAR(150) NULL,
    soLuong INT NOT NULL CHECK (soLuong > 0),
    donGia FLOAT NOT NULL CHECK (donGia >= 0),
    PRIMARY KEY (maPhieuTNSC, phienBan, loai, maHangMuc),
    FOREIGN KEY (maPhieuTNSC, phienBan) REFERENCES BaoGiaSuaChua(maPhieuTNSC, phienBan) ON DELETE CASCADE
);
GO

-- 4.6. Nhật ký thao tác nhạy cảm: không có khóa ngoại để nhật ký còn nguyên khi tài khoản bị xóa
CREATE TABLE NhatKyHoatDong (
    maNhatKy INT IDENTITY(1,1) PRIMARY KEY,
    tenDangNhap VARCHAR(50) NOT NULL,
    thoiGian DATETIME NOT NULL DEFAULT GETDATE(),
    hanhDong NVARCHAR(100) NOT NULL,
    doiTuong NVARCHAR(100) NOT NULL,
    giaTriCu NVARCHAR(500),
    giaTriMoi NVARCHAR(500)
);
GO

-- ==============================================================
-- 4.7. RÀNG BUỘC CHECK: CSDL tự từ chối số âm và trạng thái gõ sai,
--      kể cả khi dữ liệu không đi qua ứng dụng.
-- ==============================================================
ALTER TABLE KhachHang ADD CONSTRAINT CK_KH_Loai CHECK (loaiKhachHang IN (N'Khách vãng lai', N'Thành viên', N'VIP'));
ALTER TABLE NhanVien ADD CONSTRAINT CK_NV_ViTri CHECK (viTriLamViec IN (N'Chủ cửa hàng', N'Lễ tân', N'Kỹ thuật viên', N'Thủ kho'));
ALTER TABLE TaiKhoan ADD CONSTRAINT CK_TK_VaiTro CHECK (vaiTro IN (N'Chủ cửa hàng', N'Lễ tân', N'Kỹ thuật viên', N'Thủ kho'));
ALTER TABLE DichVu ADD CONSTRAINT CK_DV_So CHECK (tienCong >= 0 AND thoiGianChuan > 0);
ALTER TABLE PhuTung ADD CONSTRAINT CK_PT_So CHECK (giaNhap >= 0 AND giaBanLe >= 0 AND soLuongTon >= 0 AND nguongCanhBao >= 0);
ALTER TABLE KhuyenMai ADD CONSTRAINT CK_KM_GiaTri CHECK (giaTri > 0 AND (hinhThuc <> N'Giảm %' OR giaTri <= 100));
ALTER TABLE KhuyenMai ADD CONSTRAINT CK_KM_ThoiGian CHECK (thoiGianKetThuc >= thoiGianBatDau);
ALTER TABLE KhuyenMai ADD CONSTRAINT CK_KM_Loai CHECK (hinhThuc IN (N'Giảm %', N'Giảm tiền mặt')
    AND phamViApDung IN (N'Tổng hóa đơn', N'Nhóm dịch vụ', N'Phụ tùng') AND (soLuotToiDa IS NULL OR soLuotToiDa > 0));
ALTER TABLE Thue ADD CONSTRAINT CK_Thue_Suat CHECK (thueSuat >= 0 AND thueSuat <= 100);
ALTER TABLE LichHen ADD CONSTRAINT CK_LH_TrangThai CHECK (trangThai IN (N'Đang hẹn', N'Đã đến', N'Đã hủy'));
ALTER TABLE PhieuTiepNhanVaSuaChua ADD CONSTRAINT CK_PTN_So CHECK (soKm >= 0 AND mucNhienLieu BETWEEN 0 AND 100);
ALTER TABLE PhieuTiepNhanVaSuaChua ADD CONSTRAINT CK_PTN_TrangThai CHECK (trangThai IN (N'Chờ kiểm tra', N'Chờ báo giá', N'Chờ khách xác nhận', N'Chờ sửa', N'Đang sửa', N'Chờ phụ tùng', N'Hoàn thành', N'Đã hủy')
    AND uuTien IN (N'Thường', N'Khẩn'));
ALTER TABLE PhieuYeuCauXuatKho ADD CONSTRAINT CK_PYC_TrangThai CHECK (trangThai IN (N'Chờ xuất', N'Đã xuất', N'Từ chối'));
ALTER TABLE PhieuNhapKho ADD CONSTRAINT CK_PNK_Tong CHECK (tongTienNhap >= 0);
ALTER TABLE HoaDon ADD CONSTRAINT CK_HD_So CHECK (tongTienCong >= 0 AND tongTienPhuTung >= 0 AND tongTienGiam >= 0
    AND tongTienVAT >= 0 AND tongThanhToan >= 0);
ALTER TABLE HoaDon ADD CONSTRAINT CK_HD_TrangThai CHECK (trangThaiThanhToan IN (N'Đã thanh toán', N'Công nợ', N'Đã hủy')
    AND hinhThucThanhToan IN (N'Tiền mặt', N'Chuyển khoản', N'Công nợ'));
ALTER TABLE ChiTietSuaChua_DichVu ADD CONSTRAINT CK_CTDV CHECK (tienCongThucTe >= 0 AND trangThaiTienDo IN (N'Chờ sửa', N'Đang sửa', N'Hoàn thành'));
ALTER TABLE ChiTietSuaChua_PhuTung ADD CONSTRAINT CK_CTPT CHECK (soLuongSuDung > 0 AND giaBanThucTe >= 0);
ALTER TABLE ChiTietYeuCauXuatKho ADD CONSTRAINT CK_CTYC CHECK (soLuong > 0);
ALTER TABLE ChiTietNhapKho ADD CONSTRAINT CK_CTNK CHECK (soLuongNhap > 0 AND giaNhapThucTe >= 0);
GO

-- ==============================================================
-- 5. BỘ DỮ LIỆU MẪU ĐẦY ĐỦ ĐỂ TEST CHỨC NĂNG (SAMPLE DATA)
-- ==============================================================

-- 5.0. Thêm Ca làm việc
INSERT INTO CaLamViec (maCa, tenCa, gioBatDau, gioKetThuc) VALUES
('CA01', N'Ca sáng', '08:00', '12:00'),
('CA02', N'Ca chiều', '13:00', '17:00'),
('CA03', N'Ca hành chính', '08:00', '17:00');
GO

-- 5.1. Thêm Nhân viên
INSERT INTO NhanVien (maNV, hoTen, soDienThoai, diaChi, viTriLamViec, maCa) VALUES
('NV0001', N'Trần Thị Tường Vân', '0901234567', N'Gò Vấp, TP.HCM', N'Chủ cửa hàng', 'CA03'),
('NV0002', N'Nguyễn Tuấn Vũ', '0912345678', N'Bình Thạnh, TP.HCM', N'Lễ tân', 'CA03'),
('NV0003', N'Nguyễn Xuân Việt Anh', '0923456789', N'Quận 12, TP.HCM', N'Lễ tân', 'CA03'),
('NV0004', N'Bùi Thái Vy', '0934567890', N'Thủ Đức, TP.HCM', N'Thủ kho', 'CA03'),
('NV0005', N'Lê Văn Thợ Máy', '0945678901', N'Tân Bình, TP.HCM', N'Kỹ thuật viên', 'CA03'),
('NV0006', N'Trần Văn Điện Lạnh', '0956789012', N'Phú Nhuận, TP.HCM', N'Kỹ thuật viên', 'CA02');
GO

-- 5.2. Thêm Tài khoản (mật khẩu băm PBKDF2 bằng util.MatKhauUtil; mật khẩu mẫu mặc định: 123456)
INSERT INTO TaiKhoan (tenDangNhap, matKhau, vaiTro, trangThai, maNV) VALUES
('NV0001', 'pbkdf2$120000$DCU/ieYWYFQkxoXNgoLY/w==$vXLD0Utwf8RGgkIHb3PxMOnw0AHtO1IhMtkRbLvT9j8=', N'Chủ cửa hàng', 1, 'NV0001'),
('NV0002', 'pbkdf2$120000$fseqKZR6KAyQGQObNwdyyw==$IsjdHnuPwEimHXJlCKdg4q285J2txtg29NvmcnQIRX8=', N'Lễ tân', 1, 'NV0002'),
('NV0003', 'pbkdf2$120000$FOnS2npuR7VT8DpYdMaePw==$8yYBDmJPnULEs7GICOpP+JJaZxXaY6vBsxAyzxRs5R0=', N'Lễ tân', 1, 'NV0003'),
('NV0004', 'pbkdf2$120000$2YDN3FmsqjR0roIt6e30SA==$cy6lCFfe5JEf2cxMzEjjkor4q1959WlJxXRdLnp/cNM=', N'Thủ kho', 1, 'NV0004'),
('NV0005', 'pbkdf2$120000$hgAZEETxrqBwnr6fkVSTfA==$vMRHogMXeq/Rslfev+SzFFbo7U9Wr0U/pU4ZWdHN8aA=', N'Kỹ thuật viên', 1, 'NV0005'),
('NV0006', 'pbkdf2$120000$uv7Yrx5j5u8yDU0DubjQmg==$X79zGg36wLO57fUN9U6tjsVozylqsghURFZtJyvF+GE=', N'Kỹ thuật viên', 1, 'NV0006');
GO

-- 5.3. Thêm Khách hàng
INSERT INTO KhachHang (maKH, hoTen, soDienThoai, diaChi, email, maSoThue, loaiKhachHang, duocGhiNo) VALUES
('KH0001', N'Phạm Minh Hoàng', '0988111222', N'Quận 1, TP.HCM', 'hoang.pham@gmail.com', NULL, N'Thành viên', 0),
('KH0002', N'Công ty CP Vận Tải An Lạc', '0977222333', N'Bình Tân, TP.HCM', 'contact@anlac.vn', '0312456789', N'VIP', 1),
('KH0003', N'Lê Thị Thu Thảo', '0966333444', N'Quận 3, TP.HCM', 'thao.le@yahoo.com', NULL, N'Khách vãng lai', 0);
GO

-- 5.4. Thêm Xe
INSERT INTO Xe (bienSo, soVIN, hangXe, dongXe, doiXe, mauSon, maKH) VALUES
('51H-123.45', '1HGCR2F83HA001234', 'Honda', 'Civic', 2021, N'Trắng Ngọc Trai', 'KH0001'),
('51K-888.88', 'WBA3A5C50DF123456', 'BMW', '320i', 2023, N'Đen Kim Cương', 'KH0001'),
('50E-999.12', 'KMHD35LF2JU654321', 'Hyundai', 'SantaFe', 2022, N'Đỏ Mận', 'KH0002'),
('60A-456.78', 'JTDKN3DU0E0987654', 'Toyota', 'Cross', 2020, N'Xám Bạc', 'KH0003');
GO

-- 5.5. Thêm Danh mục Dịch vụ
INSERT INTO DichVu (maDichVu, tenDichVu, tienCong, thoiGianChuan) VALUES
-- DV0000: phiếu không chọn dịch vụ nào lúc tiếp nhận thì KTV kiểm tra trước rồi thêm hạng mục cần sửa (miễn phí).
('DV0000', N'Kiểm tra tổng quát', 0, 30),
('DV0001', N'Bảo dưỡng định kỳ cấp 1 (5.000 km)', 250000, 120),
('DV0002', N'Thay dầu động cơ & lọc nhớt', 150000, 45),
('DV0003', N'Vệ sinh kim phun buồng đốt', 450000, 90),
('DV0004', N'Cân chỉnh thước lái góc đặt bánh xe', 500000, 60),
('DV0005', N'Bảo dưỡng hệ thống phanh 4 bánh', 350000, 120),
('DV0006', N'Nạp gas & bảo dưỡng điều hòa', 400000, 90);
GO

-- 5.5b. Kỹ năng kỹ thuật viên
INSERT INTO NhanVien_DichVu (maNV, maDichVu) VALUES
('NV0005', 'DV0000'),
('NV0005', 'DV0001'),
('NV0005', 'DV0002'),
('NV0005', 'DV0004'),
('NV0005', 'DV0005'),
('NV0006', 'DV0000'),
('NV0006', 'DV0001'),
('NV0006', 'DV0003'),
('NV0006', 'DV0005'),
('NV0006', 'DV0006');
GO

-- 5.6. Thêm Danh mục Phụ tùng
INSERT INTO PhuTung (maSKU, tenPhuTung, hangSanXuat, viTriLuuKho, giaNhap, giaBanLe, soLuongTon, nguongCanhBao) VALUES
('SKU_OIL01', N'Dầu nhớt Castrol Magnatec 5W-30 (4L)', 'Castrol', N'Kệ A-01', 450000, 650000, 25, 5),
('SKU_OIL02', N'Dầu nhớt Mobil 1 Advanced Fuel 0W-20', 'Mobil', N'Kệ A-02', 650000, 950000, 18, 5),
('SKU_FLT01', N'Lọc dầu động cơ Honda Civic', 'Honda OEM', N'Kệ B-01', 80000, 150000, 30, 8),
('SKU_FLT02', N'Lọc gió điều hòa than hoạt tính', 'Denso', N'Kệ B-02', 120000, 250000, 15, 5),
('SKU_BRK01', N'Bộ má phanh trước Brembo Civic', 'Brembo', N'Kệ C-01', 800000, 1350000, 10, 3),
('SKU_SPK01', N'Bugi Iridium NGK Laser', 'NGK', N'Kệ D-01', 150000, 280000, 4, 6); -- Đang dưới ngưỡng cảnh báo để test cảnh báo đỏ
GO

-- 5.7. Thêm Nhà cung cấp
INSERT INTO NhaCungCap (maNCC, tenNCC, soDienThoai, diaChi) VALUES
('NCC0001', N'Công ty TNHH Phụ Tùng Ô Tô An Thái', '02838991234', N'Quận 5, TP.HCM'),
('NCC0002', N'Tổng Đại Lý Dầu Nhớt Castrol Miền Nam', '02837654321', N'KCX Tân Thuận, Q7, TP.HCM'),
('NCC0003', N'Phụ Tùng Chính Hãng Denso Việt Nam', '02839998888', N'Bình Dương');
GO

-- 5.8. Thêm Khuyến mãi & Thuế
INSERT INTO KhuyenMai (maKM, tenChuongTrinh, hinhThuc, giaTri, thoiGianBatDau, thoiGianKetThuc, trangThai) VALUES
('KM0001', N'Tri ân khách hàng - Giảm 10% tổng hóa đơn', N'Giảm %', 10.0, '2026-01-01', '2026-12-31', 1),
('KM0002', N'Ưu đãi bảo dưỡng mùa mưa - Tặng 100.000đ', N'Giảm tiền mặt', 100000, '2026-06-01', '2026-11-30', 1);
GO

INSERT INTO Thue (maThue, tenLoaiThue, thueSuat) VALUES
('VAT08', N'Thuế giá trị gia tăng 8%', 8.0),
('VAT10', N'Thuế giá trị gia tăng 10%', 10.0);
GO

-- 5.9. Thêm Phiếu tiếp nhận mẫu & Chi tiết
INSERT INTO PhieuTiepNhanVaSuaChua (maPhieuTNSC, bienSo, maKH, maNV_LapPhieu, yeuCauBanDau, soKm, mucNhienLieu, trayXuoc, taiSanTrenXe, thoiGianTiepNhan, thoiGianDuKien, trangThai) VALUES
('PTNSC00001', '51H-123.45', 'KH0001', 'NV0002', N'Bảo dưỡng định kỳ mốc 4 vạn km, thay nhớt lọc và kiểm tra phanh', 40250, 65.0, N'Trầy nhẹ cản sau', N'Ví tiền lẻ trong hộc, 1 cặp kính râm', '2026-10-20 08:30:00', '2026-10-20 16:30:00', N'Hoàn thành'),
('PTNSC00002', '50E-999.12', 'KH0002', 'NV0003', N'Xe có tiếng kêu lục cục ở bánh trước khi qua gờ giảm tốc', 68000, 45.0, N'Không trầy xước', N'Không gửi tài sản', '2026-10-23 09:15:00', '2026-10-23 17:00:00', N'Đang sửa');
GO

INSERT INTO ChiTietSuaChua_DichVu (maPhieuTNSC, maDichVu, maNV_KyThuat, tienCongThucTe, trangThaiTienDo) VALUES
('PTNSC00001', 'DV0001', 'NV0005', 250000, N'Hoàn thành'),
('PTNSC00001', 'DV0002', 'NV0005', 150000, N'Hoàn thành'),
('PTNSC00001', 'DV0005', 'NV0006', 350000, N'Hoàn thành'),
('PTNSC00002', 'DV0004', 'NV0005', 500000, N'Đang sửa');
GO

INSERT INTO ChiTietSuaChua_PhuTung (maPhieuTNSC, maSKU, soLuongSuDung, giaBanThucTe) VALUES
('PTNSC00001', 'SKU_OIL01', 1, 650000),
('PTNSC00001', 'SKU_FLT01', 1, 150000);
GO

-- 5.10. Thêm Hóa đơn mẫu (cho PTNSC00001)
-- Tiền công: 250k + 150k + 350k = 750k
-- Tiền phụ tùng: 650k + 150k = 800k
-- Tổng chưa giảm: 1.550.000đ
-- Giảm 10% (KM0001): 155.000đ -> Còn 1.395.000đ
-- VAT 8%: 111.600đ
-- Tổng thanh toán: 1.506.600đ
INSERT INTO HoaDon (maHD, maPhieuTNSC, maNV_Lap, maKM, maThue, ngayLap, tongTienCong, tongTienPhuTung, tongTienGiam, tongTienVAT, tongThanhToan, hinhThucThanhToan, trangThaiThanhToan, ngayThanhToan) VALUES
('HD000001', 'PTNSC00001', 'NV0002', 'KM0001', 'VAT08', '2026-10-20 16:45:00', 750000, 800000, 155000, 111600, 1506600, N'Chuyển khoản', N'Đã thanh toán', '2026-10-20 16:45:00');
GO

-- 5.11. Thêm Phiếu bàn giao xe mẫu (cho PTNSC00001)
INSERT INTO PhieuBanGiao (maPhieuBG, maPhieuTNSC, maNV_BanGiao, ngayBanGiao, xacNhanHoanTat, xacNhanThanhToan, chuKyKhachHang) VALUES
('PBG00001', 'PTNSC00001', 'NV0002', '2026-10-20 17:00:00', 1, 1, N'Phạm Minh Hoàng');
GO

-- 5.12. Thêm Lịch hẹn mẫu (tính theo ngày chạy script; khách và xe không có phiếu đang mở)
INSERT INTO LichHen (maLichHen, thoiGianHen, ghiChu, trangThai, maKH, bienSo) VALUES
('LH00001', DATEADD(HOUR, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)), N'Bảo dưỡng định kỳ', N'Đang hẹn', 'KH0001', '51K-888.88'),
('LH00002', DATEADD(HOUR, 9, DATEADD(DAY, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), N'Kiểm tra điều hòa', N'Đang hẹn', 'KH0003', '60A-456.78'),
('LH00003', DATEADD(HOUR, 14, DATEADD(DAY, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), N'Thay lốp', N'Đang hẹn', 'KH0001', NULL);
GO

-- Tài khoản ứng dụng chỉ đọc/ghi dữ liệu và sao lưu. Login do database/TaoLoginUngDung.sql tạo, nên chạy lại script này vẫn giữ quyền.
IF SUSER_ID(N'autora_app') IS NOT NULL
BEGIN
    CREATE USER autora_app FOR LOGIN autora_app;
    ALTER ROLE db_datareader ADD MEMBER autora_app;
    ALTER ROLE db_datawriter ADD MEMBER autora_app;
    ALTER ROLE db_backupoperator ADD MEMBER autora_app;
END
GO

PRINT N'==============================================================';
PRINT N'ĐÃ TẠO DATABASE GaraAUTORA VÀ DỮ LIỆU MẪU THÀNH CÔNG!';
PRINT N'==============================================================';
GO
