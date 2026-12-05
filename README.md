# Hệ thống quản lý bán hàng thời trang nam Billuxury – Nhóm 6

## 1. Giới thiệu bài toán

Hệ thống được xây dựng nhằm hỗ trợ quản lý hoạt động bán hàng tại cửa hàng thời trang nam Billuxury, tập trung vào nghiệp vụ bán hàng trực tiếp tại quầy. Ứng dụng giúp quản lý thông tin sản phẩm, kích cỡ, tồn kho, khách hàng, nhà cung cấp, nhân viên, hóa đơn và doanh thu trên cơ sở dữ liệu tập trung.

Đây là dự án phục vụ học tập và thực hành kiểm thử, đảm bảo chất lượng phần mềm. Dữ liệu mẫu là dữ liệu giả lập, không sử dụng cho vận hành thực tế.

## 2. Chức năng chính

| Chức năng | Nội dung |
| --- | --- |
| Đăng nhập và phân quyền | Xác thực tài khoản, phân quyền theo vai trò, ghi nhận lịch sử hoạt động |
| Quản lý sản phẩm | Thông tin hàng hóa, kích cỡ, giá bán, tồn kho và nhập hàng |
| Quản lý khách hàng | Thông tin khách hàng và điểm tích lũy |
| Quản lý hóa đơn | Lập và tra cứu hóa đơn bán tại quầy, chi tiết hóa đơn, trả hàng và xuất PDF |
| Quản lý nhân viên | Thông tin nhân viên, lịch làm việc và nhân viên nghỉ việc |
| Quản lý nhà cung cấp | Quản lý thông tin đối tác cung cấp hàng hóa |
| Quản lý doanh thu | Theo dõi và thống kê doanh thu |

Hệ thống có bốn vai trò: quản lý (`ADMIN`), nhân viên bán hàng (`STAFF`), nhân viên kho (`WAREHOUSE`) và kế toán (`ACCOUNTANT`). Các chức năng hiển thị phụ thuộc vào vai trò đăng nhập. Danh sách chức năng trên mô tả phạm vi hiện tại của mã nguồn, không phải kết luận rằng toàn bộ chức năng đã vượt qua kiểm thử.

## 3. Công nghệ và yêu cầu môi trường

- Java Swing; khuyến nghị JDK 21 (cần có cả `java` và `javac`).
- Microsoft SQL Server và SQL Server Management Studio (SSMS).
- JDBC Driver: `lib/mssql-jdbc-13.4.0.jre11.jar` (đã có trong mã nguồn).
- Visual Studio Code với Extension Pack for Java (khuyến nghị).
- Git (nếu tải hoặc cập nhật bằng Git).
- Hướng dẫn lệnh dưới đây dành cho Windows PowerShell.

## 4. Cấu trúc mã nguồn

```text
QuanLyBanHangThoiTrangNamBilluxury/
├── .vscode/                # Cấu hình VS Code
├── lib/                    # Thư viện JDBC
├── sql/
│   └── BiluxuryDB_full_seed.sql
├── src/
│   ├── database/           # Kết nối SQL Server
│   ├── GUI/                # Giao diện và xử lý thao tác
│   │   └── Main.java       # Điểm khởi chạy ứng dụng
│   ├── model/              # Các lớp dữ liệu và nghiệp vụ
│   └── image/              # Tài nguyên hình ảnh
├── .gitignore
└── README.md
```

Main class: `GUI.Main`. Thư mục `model` phải viết thường. Thư mục `bin/` và `out/` được tạo khi biên dịch, không cần đưa lên GitHub.

## 5. Hướng dẫn cài đặt và chạy

### Bước 1. Tải mã nguồn

Tải nhánh `main` bằng **Code → Download ZIP** trên GitHub rồi giải nén, hoặc chạy:

```powershell
git clone https://github.com/LuuHuy123/QuanLyBanHangThoiTrangNamBilluxury.git
cd QuanLyBanHangThoiTrangNamBilluxury
```

Mở đúng thư mục chứa `src`, `lib`, `sql` bằng VS Code. Mở Terminal PowerShell tại thư mục này.

```powershell
java -version
javac -version
```

### Bước 2. Chuẩn bị SQL Server

1. Khởi động dịch vụ SQL Server và kết nối bằng SSMS.
2. Đảm bảo instance hỗ trợ TCP/IP và xác thực SQL Server nếu dùng tài khoản SQL.
3. Nếu chưa có cơ sở dữ liệu phù hợp, mở file `sql/BiluxuryDB_full_seed.sql` bằng SSMS, kiểm tra nội dung và chạy trên SQL Server thực hành.

> **CẢNH BÁO:** Script chứa `DROP DATABASE BiluxuryDB`, sẽ xóa và tạo lại cơ sở dữ liệu nếu đã tồn tại. Không chạy lại trên CSDL đang sử dụng khi chưa sao lưu. Nếu đã có CSDL đúng phiên bản, không cần chạy lại script.

Kiểm tra các cổng TCP đang lắng nghe trong SSMS (có thể cần quyền quản trị):

```sql
SELECT ip_address, port, type_desc, state_desc
FROM sys.dm_tcp_listener_states;
```

Chọn cổng TCP của instance đang sử dụng (dòng TSQL/ONLINE, không mặc định mọi máy giống nhau). Ví dụ kiểm tra cổng 1434 trong PowerShell:

```powershell
Test-NetConnection localhost -Port 1434
```

Kiểm tra danh sách bảng:

```sql
USE BiluxuryDB;
GO
SELECT TABLE_NAME
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_TYPE = 'BASE TABLE'
ORDER BY TABLE_NAME;
```

Script mẫu tạo 13 bảng nghiệp vụ. Bảng hỗ trợ `sysdiagrams` có thể xuất hiện thêm nếu đã sử dụng Database Diagram.

### Bước 3. Thiết lập thông tin kết nối

Mã nguồn đọc cấu hình từ biến môi trường, không cần sửa mật khẩu trực tiếp trong `src/database/DBConnection.java`.

| Biến môi trường | Giá trị mặc định | Ý nghĩa |
| --- | --- | --- |
| `DB_HOST` | `localhost` | Máy chủ SQL Server |
| `DB_PORT` | `1434` | Cổng TCP thực tế |
| `DB_NAME` | `BiluxuryDB` | Tên cơ sở dữ liệu |
| `DB_USER` | `sa` | Tài khoản SQL Server |
| `DB_PASSWORD` | Không có | Mật khẩu SQL Server trên máy người dùng |

Trong PowerShell, thiết lập các thông số phù hợp với máy cá nhân. Ví dụ:

```powershell
$env:DB_HOST = "localhost"
$env:DB_PORT = "1434"
$env:DB_NAME = "BiluxuryDB"
$env:DB_USER = "sa"
$secret = Read-Host "Nhap mat khau SQL Server" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secret).Password
Remove-Variable secret
```

Nhập mật khẩu SQL Server khi được hỏi, không phải mật khẩu đăng nhập ứng dụng. Nếu máy sử dụng cổng 1433 thì đổi `DB_PORT` thành `1433`. Nên sử dụng tài khoản SQL dành riêng cho ứng dụng với quyền phù hợp khi có thể; cấu hình `sa` chỉ dành cho thực hành cục bộ.

**Giữ nguyên cửa sổ PowerShell này** trong các bước tiếp theo. Biến môi trường chỉ có hiệu lực trong phiên hiện tại và các tiến trình con. Khi mở Terminal mới, cần thiết lập lại. Không đưa mật khẩu thật vào GitHub, README hoặc ảnh minh chứng.

### Bước 4. Biên dịch mã nguồn

```powershell
New-Item -ItemType Directory -Force out | Out-Null
$files = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -cp "lib/*" -d out $files
```

Chỉ tiếp tục nếu không có lỗi biên dịch (`$LASTEXITCODE` bằng `0`):

```powershell
Copy-Item src\image out -Recurse -Force
```

### Bước 5. Kiểm tra kết nối cơ sở dữ liệu

```powershell
java -cp "out;lib/*" database.DBConnection
```

Kết quả mong đợi: `Kết nối SQL Server thành công!` và thông báo đóng kết nối.

### Bước 6. Khởi động ứng dụng

```powershell
java -cp "out;lib/*" GUI.Main
```

Chọn vai trò Quản lý hoặc Nhân viên tại màn hình đăng nhập, sau đó nhập tài khoản tương ứng. Nên chạy bằng Terminal đã thiết lập biến môi trường; nút Run Java có thể không nhận biến được đặt riêng trong Terminal.

## 6. Tài khoản và sử dụng hệ thống

Các tài khoản demo sau được tạo trong bảng `TaiKhoan` bởi script seed. Chỉ sử dụng trên CSDL giả lập cục bộ, không dùng cho môi trường thực tế. Mật khẩu demo ban đầu của bốn tài khoản là `12345` nếu chưa thay đổi dữ liệu.

| Tên đăng nhập | Vai trò trong CSDL | Màn hình chọn vai trò |
| --- | --- | --- |
| `admin` | `ADMIN` | Quản lý |
| `banhang` | `STAFF` | Nhân viên |
| `kho` | `WAREHOUSE` | Nhân viên |
| `ketoan` | `ACCOUNTANT` | Nhân viên |

Phiên bản hiện tại đã bỏ nhánh đăng nhập bằng mật khẩu cố định trong code. Các tài khoản demo chỉ nên được dùng theo dữ liệu được khởi tạo trong CSDL. Nếu mật khẩu đã thay đổi, sử dụng mật khẩu hiện tại của tài khoản. Đăng nhập bằng thông tin nhân viên là cơ chế riêng còn cần đánh giá bảo mật.

Quy trình sử dụng tham khảo: đăng nhập → chọn chức năng theo quyền → tra cứu sản phẩm/khách hàng → thực hiện nghiệp vụ bán hàng hoặc quản lý tương ứng → kiểm tra dữ liệu và đăng xuất.

## 7. Xử lý lỗi thường gặp

| Hiện tượng | Cách kiểm tra |
| --- | --- |
| `Connect timed out` | Kiểm tra IP, cổng TCP, dịch vụ SQL Server và firewall nếu kết nối từ xa |
| `Login failed for user 'sa'` | Kiểm tra đúng mật khẩu SQL Server, đúng instance/cổng và biến `DB_PASSWORD`; thử kết nối SSMS bằng SQL Server Authentication tới `tcp:localhost,<cổng>` |
| `Cannot open database` | Kiểm tra tên CSDL và quyền của tài khoản SQL |
| Không tìm thấy JDBC Driver | Kiểm tra file `.jar` trong `lib/` và classpath `lib/*` |
| Không tìm thấy main class | Biên dịch lại, dùng đúng `GUI.Main` và classpath `out;lib/*` |
| Không hiển thị hình ảnh | Sao chép `src/image` vào `out/` |
| Tiếng Việt lỗi dấu trong Terminal | Kiểm tra mã hóa Terminal; có thể dùng `java "-Dfile.encoding=UTF-8" -cp "out;lib/*" GUI.Main` |
| Đăng nhập ứng dụng thất bại | Kiểm tra tài khoản, mật khẩu, trạng thái và vai trò trong `TaiKhoan`; phân biệt với tài khoản SQL Server |

## 8. Kiểm thử và đóng góp

Dự án được sử dụng làm đối tượng kiểm thử của học phần Kiểm thử và đảm bảo chất lượng phần mềm. Các nội dung dự kiến gồm kiểm thử đơn vị, tích hợp, hệ thống, bảo mật, hiệu năng, tự động hóa và hồi quy. Kịch bản, mã kiểm thử và kết quả thực thi sẽ được bổ sung trong quá trình thực hiện; không coi README là bằng chứng các ca kiểm thử đã chạy hoặc đạt.

Khi cập nhật mã nguồn, nên sử dụng nhánh riêng, kiểm tra thay đổi và tạo commit có mô tả rõ ràng. Không commit mật khẩu, file cấu hình bí mật, dữ liệu thật, file sao lưu CSDL hoặc file Java đã biên dịch. Nếu mật khẩu thật từng bị công khai, cần thay đổi mật khẩu đó.

## 9. Phạm vi sử dụng

Dự án nhóm 6 phục vụ mục đích học tập. Dữ liệu mẫu, tài khoản demo và cấu hình JDBC hiện tại chỉ dành cho môi trường thực hành, không phải cấu hình an toàn để triển khai thương mại hoặc công khai dịch vụ SQL Server ra Internet.


### Khởi động nhanh trên Windows

Sau khi cài đặt JDK, SQL Server và khởi tạo cơ sở dữ liệu, mở PowerShell tại thư mục gốc của dự án và chạy:

```powershell
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

Script sẽ tự động:

- Kiểm tra môi trường Java.
- Yêu cầu nhập mật khẩu SQL Server nếu chưa thiết lập.
- Biên dịch mã nguồn Java.
- Sao chép tài nguyên hình ảnh.
- Khởi động giao diện phần mềm.

Cấu hình kết nối mặc định là `localhost:1434`, cơ sở dữ liệu `BiluxuryDB` và tài khoản `sa`. Người dùng có thể điều chỉnh thông qua các biến môi trường `DB_HOST`, `DB_PORT`, `DB_NAME` và `DB_USER` cho phù hợp với máy cá nhân.