-- Chạy trong CSDL ứng dụng sau CapNhatBaoGiaSuaChua.sql.
SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
IF OBJECT_ID('dbo.BaoGiaSuaChua', 'U') IS NULL
    THROW 50000, N'Cần nâng cấp luồng báo giá trước khi nâng cấp luồng xuất kho.', 1;
IF COL_LENGTH('dbo.PhieuYeuCauXuatKho', 'phienBanBaoGia') IS NOT NULL RETURN;

BEGIN TRANSACTION;
ALTER TABLE PhieuYeuCauXuatKho ADD phienBanBaoGia INT NULL, lyDoTuChoi NVARCHAR(255) NULL;
EXEC sys.sp_executesql N'
    ALTER TABLE PhieuYeuCauXuatKho ADD CONSTRAINT FK_PYC_BaoGia
        FOREIGN KEY (maPhieuTNSC, phienBanBaoGia) REFERENCES BaoGiaSuaChua(maPhieuTNSC, phienBan);
    CREATE UNIQUE INDEX UX_PYC_BaoGia_ChoXuat ON PhieuYeuCauXuatKho(maPhieuTNSC, phienBanBaoGia)
        WHERE phienBanBaoGia IS NOT NULL AND trangThai = N''Chờ xuất'';';
COMMIT;
