# BiluxuryProject_Model_WithMain

Bản này đã có file main chạy chương trình:

```text
src/GUI/Main.java
```

Main class cần chạy:

```text
GUI.Main
```

Cấu trúc package:

```text
src/GUI
src/model
src/database
```

Lưu ý: thư mục `model` phải viết thường, không dùng `Model`.

## Cần thêm

- Copy JDBC driver vào `lib`
- Copy ảnh vào `src/image` nếu cần: `logo.png`, `admin.png`, `nhanvien.png`
- Chạy SQL trong `sql/BiluxuryDB_full_seed.sql`

## Tài khoản test

ADMIN:
user: admin
pass: 12345

NHÂN VIÊN:
user: 0901000001
pass: 001204000001

## Lưu ý khi cài đặt và sử dụng

- Toàn bộ dữ liệu trong cơ sở dữ liệu là dữ liệu giả lập phục vụ mục đích học tập và kiểm thử phần mềm.
- File `sql/BiluxuryDB_full_seed.sql` có lệnh xóa và tạo lại cơ sở dữ liệu. Cần sao lưu dữ liệu trước khi thực thi.
- Mật khẩu kết nối SQL Server được thiết lập thông qua biến môi trường `DB_PASSWORD`, không khai báo trực tiếp trong mã nguồn.
- Người sử dụng cần cấu hình địa chỉ máy chủ, cổng kết nối và thông tin tài khoản SQL Server phù hợp với máy cá nhân.
- Đăng nhập ứng dụng bằng tài khoản hợp lệ trong cơ sở dữ liệu.