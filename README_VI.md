# LBT Assistant Offline
## Bản xem thử 0.9.0
APK bản xem thử đã biên dịch từ mã Java, kiểm tra chữ ký APK v3 và kiểm tra gói nén. Chưa chạy trên thiết bị Android thật. Bản xem thử chỉ tra khớp 32 mẫu câu tĩnh (5 ngôn ngữ Việt Anh Trung Nhật Hàn), không dịch văn bản tự do, không OCR, không tải gói mô hình AI. Có giọng nói offline nếu điện thoại có gói nhận diện và phát âm offline, có đàm thoại luân phiên nếu câu khớp dữ liệu. Chức năng cẩm nang 18 địa điểm Việt–Anh, đổi ngôn ngữ giao diện, theme, tìm kiếm, lịch sử, dữ liệu cập nhật qua URL HTTPS do người dùng cấu hình. Không có ảnh địa điểm, không tích hợp bản đồ offline.
## Bản mã nguồn 1.0.0
Thư mục gốc là mã nguồn bản đầy đủ dùng Google ML Kit (dịch và OCR) và cơ chế offline Android. Bản này chưa biên dịch hoàn chỉnh do chưa lấy hết thư viện Gradle. Cần kiểm thử tích hợp.
- Windows: cài Android Studio, JDK 17, SDK API 35, Build Tools 35.0.0, Gradle 8.9. Mở thư mục dự án, đồng bộ Gradle, chọn Build APK. Hoặc chạy gradle assembleDebug từ thư mục gốc.
- GitHub: tạo repo private mới, tải toàn bộ nội dung thư mục này (bao gồm .github), tab Actions > Android debug APK > Run workflow. Mở artifact của lần chạy thành công để lấy APK. Workflow đã chuẩn bị nhưng chưa chạy trên GitHub.
- Repository này chỉ chứa ứng dụng Full v1.0.0; bản Preview được lưu riêng.
## Cài thử trên Samsung S24 Ultra
1. Tải APK preview. Mở tập tin, cho phép nguồn cài đặt nếu Android yêu cầu.
2. Vào Mẫu câu và Du lịch; tìm theo tên tiếng Việt hoặc Anh. Đổi giao diện EN, chế độ sáng/tối.
3. Tại Gói dịch, kiểm tra 5 ngôn ngữ có mẫu câu. Yêu cầu gói nhận giọng offline, cài giọng đọc offline trong Android.
4. Tắt mạng, thử nhập chính xác “Xin chào! Quý khách muốn uống gì?” rồi chọn Việt → Anh, hoặc dùng mẫu câu có sẵn. Thử mic khi đã tải gói nhận giọng.
5. Nếu nhập câu ngoài danh sách, ứng dụng sẽ báo không có mẫu khớp; không trả bản dịch giả.
## Kiểm tra đã thực hiện
- Kiểm thử tự động dữ liệu: 2/2 pass (32 mẫu câu, 18 địa điểm; các cột bắt buộc và tính duy nhất).
- Bản preview: javac + D8, aapt2, zipalign, apksigner hoàn thành; kiểm tra cấu trúc APK và chữ ký đạt.
- Bản full: javac với Android SDK 35 và các thư viện API ML Kit thực tế đã biên dịch mã Java thành công; còn cảnh báo annotation và API deprecated. Chưa hoàn tất Gradle đóng gói toàn bộ thư viện và chưa chạy trên Android.
- Chưa có kiểm thử microphone, TTS, mô hình, camera, chế độ máy bay, UI trên thiết bị thật.
- Các mô tả địa điểm là cẩm nang giới thiệu, không phải dữ liệu giờ mở cửa/giá vé đã xác minh thời gian thực. Các link nguồn đính kèm trong dữ liệu.
