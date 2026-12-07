-- Chạy trong CSDL ứng dụng hiện có. Có thể chạy lại sau khi đã nâng cấp.
SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
IF COL_LENGTH('dbo.PhieuTiepNhanVaSuaChua', 'canBaoGia') IS NOT NULL RETURN;

BEGIN TRANSACTION;
ALTER TABLE PhieuTiepNhanVaSuaChua ADD
    canBaoGia BIT NOT NULL CONSTRAINT DF_PTNSC_CanBaoGia DEFAULT 0,
    chiKiemTra BIT NOT NULL CONSTRAINT DF_PTNSC_ChiKiemTra DEFAULT 0;
ALTER TABLE PhieuTiepNhanVaSuaChua DROP CONSTRAINT CK_PTN_TrangThai;
ALTER TABLE PhieuTiepNhanVaSuaChua ADD CONSTRAINT CK_PTN_TrangThai CHECK (
    trangThai IN (N'Chờ kiểm tra', N'Chờ báo giá', N'Chờ khách xác nhận', N'Chờ sửa', N'Đang sửa', N'Chờ phụ tùng', N'Hoàn thành', N'Đã hủy')
    AND uuTien IN (N'Thường', N'Khẩn'));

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

-- Chỉ đưa phiếu chưa sửa, chưa xuất hoặc yêu cầu vật tư sang luồng mới.
-- Dùng batch động để SQL Server nhận cột vừa thêm trong cùng transaction.
EXEC sys.sp_executesql N'
UPDATE p SET canBaoGia = 1, trangThai = CASE WHEN EXISTS (
    SELECT 1 FROM ChiTietSuaChua_DichVu d WHERE d.maPhieuTNSC = p.maPhieuTNSC
    AND d.maDichVu = ''DV0000'' AND d.trangThaiTienDo <> N''Hoàn thành''
) THEN N''Chờ kiểm tra'' ELSE N''Chờ báo giá'' END
FROM PhieuTiepNhanVaSuaChua p
WHERE p.trangThai NOT IN (N''Đã hủy'', N''Hoàn thành'')
AND NOT EXISTS (SELECT 1 FROM ChiTietSuaChua_DichVu d WHERE d.maPhieuTNSC = p.maPhieuTNSC
    AND d.maDichVu <> ''DV0000'' AND d.trangThaiTienDo <> N''Chờ sửa'')
AND NOT EXISTS (SELECT 1 FROM PhieuYeuCauXuatKho y WHERE y.maPhieuTNSC = p.maPhieuTNSC
    AND y.trangThai IN (N''Chờ xuất'', N''Đã xuất''))
AND NOT EXISTS (SELECT 1 FROM ChiTietSuaChua_PhuTung t WHERE t.maPhieuTNSC = p.maPhieuTNSC)
AND NOT EXISTS (SELECT 1 FROM HoaDon h WHERE h.maPhieuTNSC = p.maPhieuTNSC)
AND NOT EXISTS (SELECT 1 FROM PhieuBanGiao b WHERE b.maPhieuTNSC = p.maPhieuTNSC);';
COMMIT;
