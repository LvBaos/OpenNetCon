# OpenNetCon

Công cụ quản trị và kiểm tra mạng cho Android. Mã nguồn mở, miễn phí hoàn toàn: không quảng cáo, không paywall, không theo dõi.

- Package: `com.lvbao.opennetcon`
- Created & developed by **@LvBaos**
- Kotlin + Jetpack Compose, minSdk 26, targetSdk 35

## Tính năng

| Màn hình | Nội dung |
|---|---|
| Tổng quan | SSID, BSSID, IP, gateway, DNS, subnet, tốc độ liên kết, tín hiệu; IP công cộng, ISP, vị trí, múi giờ |
| Quét thiết bị mạng | Ping sweep + dò TCP, tên máy (reverse DNS), UPnP, cổng mở, đoán loại thiết bị |
| Chi tiết thiết bị | Ping, truy vết, tìm cổng mở, Wake-on-LAN |
| Kiểm tra bảo mật mạng | Chuẩn mã hoá Wi-Fi, UPnP, NAT-PMP, cổng quản trị của router |
| Tìm camera ẩn | Phát hiện camera/DVR theo cổng RTSP, cổng DVR, tên máy |
| Kiểm tra tốc độ | Tải xuống, tải lên, độ trễ, jitter (máy chủ Cloudflare) |
| Ping / Truy vết | Dùng lệnh `ping` của hệ thống |
| Trình quét Wi-Fi | Cường độ tín hiệu, kênh, băng tần, chuẩn bảo mật |
| Tìm cổng mở | Quét phạm vi hoặc cổng phổ biến |
| Khởi động từ xa | Gửi Magic Packet (Wake-on-LAN) |
| Giới thiệu | Tác giả, danh sách thư viện mã nguồn mở, dịch vụ bên thứ ba |

## Không có trong bản này

- **Chặn thiết bị / Tạm dừng internet**: cần quyền quản trị router hoặc kỹ thuật ARP spoofing, nên không đưa vào.
- **Địa chỉ MAC**: Android 10+ chặn đọc bảng ARP, nên thường để trống. Nhập tay MAC trong màn hình Wake-on-LAN.

## Build và ký APK (Fedora + GitHub Actions)

Chạy một lệnh trên máy Fedora (đã tải `OpenNetCon.zip` và `fedora-build.sh` vào `~/Downloads`):

```
bash ~/Downloads/fedora-build.sh
```

Script sẽ:

1. Cài `git`, `gh`, `keytool`... bằng `dnf` nếu còn thiếu.
2. Đăng nhập GitHub bằng trình duyệt (`gh auth login`).
3. Tạo keystore ký APK tại `~/.opennetcon-signing/` (mật khẩu ngẫu nhiên trong `credentials.txt`).
4. Tạo repo `<tài khoản>/OpenNetCon`, lưu khoá vào GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
5. Push code, chờ GitHub Actions build APK đã ký, tải về `~/Downloads/OpenNetCon.apk`.

Các lần sau:

```
bash ~/OpenNetCon/fedora-build.sh update                 # commit thay đổi trong ~/OpenNetCon rồi build
bash ~/OpenNetCon/fedora-build.sh update OpenNetCon.zip  # áp bản zip mới rồi build
```

**Sao lưu `~/.opennetcon-signing/`.** Mất keystore thì không thể cập nhật app với cùng chữ ký. Không bao giờ commit keystore (đã chặn trong `.gitignore`).

Nếu repo không có secret ký, workflow tự dùng debug key. Cài APK lên điện thoại qua USB: `sudo dnf install android-tools && adb install -r ~/Downloads/OpenNetCon.apk`.

Script Termux (`termux-build.sh`) vẫn còn nhưng chỉ build bằng debug key.

## Logo

`logo/opennetcon_logo.svg`, `logo/opennetcon_logo_1024.png`, `logo/opennetcon_logo_512.png`. Icon launcher là adaptive icon (vector) trong `app/src/main/res/drawable`.

## Thư viện mã nguồn mở (Apache-2.0)

Kotlin, Kotlinx Coroutines, Jetpack Compose, Material 3, Material Icons Extended, AndroidX Activity / Core KTX / Lifecycle.

Dịch vụ bên thứ ba: speed.cloudflare.com (đo tốc độ), ipwho.is (tra cứu IP công cộng).

## Giấy phép

MIT. Xem `LICENSE`.
