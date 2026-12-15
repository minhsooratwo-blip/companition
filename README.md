# MinhSoora Companion App

Ứng dụng Android nhỏ, **chỉ tồn tại vì Android không cho phép Termux (một
tiến trình chạy trong shell, không có app riêng đăng ký broadcast receiver
sống) nhận các sự kiện hệ thống được bảo vệ** (`SCREEN_ON`, `SCREEN_OFF`,
`USER_PRESENT`) và vì **Health Connect chỉ có API dành cho app Android**,
không có CLI/content-provider nào lộ ra ngoài cho Termux gọi được.

Ứng dụng này KHÔNG thay thế Agent chạy trên Termux. Nó chỉ là một cầu nối
local: nhận 3 loại sự kiện Android thật sự cần một app để nhận, rồi POST
JSON vào `http://127.0.0.1:<INGEST_PORT>` mà Agent (`android-agent/`) đang
lắng nghe trên cùng thiết bị.

## Vì sao cần app này (thay vì chỉ dùng Termux)

| Tính năng | Lấy được từ Termux:API? | Lý do |
|---|---|---|
| Pin, sạc, nhiệt độ | ✅ Có | `termux-battery-status` |
| Thông báo local | ✅ Có | `termux-notification` |
| Wi-Fi/network | ✅ Có | `termux-wifi-connectioninfo` |
| Số bước (cảm biến phần cứng) | ⚠️ Một phần | `termux-sensor -s step_counter`, cần máy có cảm biến + quyền `ACTIVITY_RECOGNITION` |
| Mở khóa máy / màn hình bật-tắt | ❌ Không | `SCREEN_ON/OFF`, `USER_PRESENT` là protected broadcast, từ Android 8 chỉ app đang chạy (foreground service) mới nhận được |
| Nhịp tim, giấc ngủ, quãng đường chính xác | ❌ Không | Chỉ có trong Health Connect, một API Android-only, không có CLI |

## Build

Yêu cầu Android Studio (Giraffe trở lên) hoặc `gradle` + Android SDK command-line tools.

```bash
cd companion-app
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Cài vào máy (qua `adb install` hoặc copy file APK và cài trực tiếp — cần bật
"Cài đặt từ nguồn không xác định" cho trình quản lý file bạn dùng, vì đây là
app cá nhân, không public lên Play Store).

> Lưu ý: project chưa có `gradle/wrapper/gradle-wrapper.jar` (file nhị phân) —
> mở project này bằng Android Studio một lần sẽ tự sinh wrapper, hoặc chạy
> `gradle wrapper` nếu đã có Gradle cài sẵn trên máy tính.

## Thiết lập

1. Mở app, nhập **COMPANION_APP_TOKEN** giống hệt giá trị trong
   `android-agent/config.json` (trường `COMPANION_APP_TOKEN`), và địa chỉ/port
   của Agent (mặc định `127.0.0.1:8787`, đúng vì Termux và app này chạy chung
   một thiết bị). Bấm **Lưu cấu hình**.
2. Bấm **Cấp quyền Health Connect** nếu muốn nhịp tim / giấc ngủ / quãng
   đường — hệ thống sẽ mở màn hình quyền chuẩn của Health Connect, bạn chọn
   chính xác các mục muốn chia sẻ. App chỉ đọc đúng những gì bạn cấp.
3. Bấm **Bật dịch vụ theo dõi**. Một thông báo nền (ưu tiên thấp) sẽ xuất
   hiện — đây là yêu cầu bắt buộc của Android cho foreground service, không
   thể tắt mà vẫn giữ dịch vụ chạy ổn định.
4. Vào **Cài đặt Android > Pin > Tối ưu hóa pin**, tìm app này, chọn
   **Không tối ưu hóa**, nếu không Android có thể dừng service sau một thời
   gian dài không tương tác.

## Giới hạn thực tế cần biết

- Android 11+ có thể trì hoãn hoặc gộp broadcast nếu thiết bị vào chế độ Doze
  sâu; độ trễ vài giây đến vài phút là có thể xảy ra, không phải lỗi.
- Nếu thiết bị khởi động lại, `BootReceiver` chỉ tự bật lại service nếu bạn
  từng bật nó trước đó (`serviceEnabled` lưu trong SharedPreferences) **và**
  đã tick "Tự khởi động" — một số ROM (MIUI, ColorOS, v.v.) có thêm lớp
  "tự khởi chạy" riêng ngoài Android gốc, cần bật thủ công trong cài đặt
  riêng của hãng.
- App không publish lên Play Store nên Health Connect có thể yêu cầu bạn cài
  riêng ứng dụng "Health Connect" từ Play Store nếu máy chạy Android 13 trở
  xuống (Android 14+ đã tích hợp sẵn trong hệ thống).
