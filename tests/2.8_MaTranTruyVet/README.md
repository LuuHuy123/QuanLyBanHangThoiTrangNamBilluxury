# 2.8 – Ma trận truy vết yêu cầu

39 yêu cầu tái dựng, 365 mã ca duy nhất, 350 PASS, 15 FAIL; 11 yêu cầu có ca FAIL.

**Nguồn yêu cầu:** README.md mục 1–2 và mô tả từng ca trong baseline.csv. Mã FR/NFR do nhóm đề xuất để truy vết, chưa có SRS độc lập được phê duyệt.

**Nguồn kết quả:** Regression_Evidence_V6.zip / Run_20261207_235250_960 / baseline.csv, case-comparison.csv, reports/<Suite>/TEST-junit-jupiter.xml.

**Phiên bản:** commit.txt: cb4ca3eb3e251ad95e26c077a4cbfc6a2fd3d961. Bộ điều phối được commit sau đó: 6965e82 (log Git do người dùng cung cấp).

**Đơn vị ánh xạ:** Mỗi Test Case có một yêu cầu chính để tránh đếm trùng. Các quan hệ phụ có thể bổ sung sau; không phải khẳng định mỗi ca chỉ kiểm tra đúng một yêu cầu.

**Đánh giá:** Đạt các ca liên kết nghĩa là tất cả các ca gắn với yêu cầu chính đều PASS; chưa chứng minh mọi tình huống thực tế đạt.

**Hiệu năng:** P95 và ngưỡng lấy từ các file summary CSV trong workspace/out/performance-evidence của lượt hồi quy V6; ngưỡng do nhóm đặt. Không dùng thay số liệu lượt hiệu năng chính thức riêng.

**FAIL:** 15 ca thất bại vẫn Open. Có thể có nguyên nhân gốc chung; không đếm thành 15 lỗi độc lập.

**Giới hạn:** Không có SRS độc lập để tính độ bao phủ yêu cầu thực tế hoặc xác nhận không còn yêu cầu bỏ sót. Không tính lượt hồi quy thành 365 ca mới.

**Repo:** https://github.com/LuuHuy123/QuanLyBanHangThoiTrangNamBilluxury/tree/feature/testing