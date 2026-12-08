USE GaraAUTORA;
GO

SET XACT_ABORT ON;
BEGIN TRANSACTION;

-- Quyền đăng nhập hiện hành đã lấy từ TaiKhoan.vaiTro nên giữ nguyên các tài khoản.
IF COL_LENGTH(N'dbo.NhanVien', N'viTriLamViec') IS NOT NULL
BEGIN
    IF OBJECT_ID(N'dbo.CK_NV_ViTri', N'C') IS NOT NULL
        ALTER TABLE dbo.NhanVien DROP CONSTRAINT CK_NV_ViTri;

    ALTER TABLE dbo.NhanVien DROP COLUMN viTriLamViec;
END;

COMMIT TRANSACTION;
GO
