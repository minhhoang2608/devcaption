# Logo DevCaption

Bong bóng phụ đề (nghe dịch trực tiếp) bọc cặp dấu code `‹ ›` (code giữ nguyên khi dịch). Bên trong: vạch xanh đêm là câu gốc, vạch xanh ngọc là câu dịch. Xem tất cả biến thể trong `preview.html`.

## Màu

| Vai trò            | Mã                                  |
| ------------------ | ----------------------------------- |
| Nền icon           | Gradient 135° `#1f6feb` → `#5b5fe8` |
| Dấu code           | `#1d5bd6`                           |
| Bong bóng          | `#ffffff`                           |
| Vạch câu gốc       | `#0f1b33`                           |
| Vạch câu dịch      | `#0e9f8e`                           |
| Chữ "Dev" nền sáng | `#1d5bd6`                           |
| Chữ "Dev" nền tối  | `#8fc0ff`                           |

## File

| File                            | Dùng cho                                                             |
| ------------------------------- | -------------------------------------------------------------------- |
| `devcaption-icon.svg`           | Icon vuông 108×108 (lưới adaptive icon), để launcher tự bo theo mask |
| `devcaption-badge.svg`          | Icon bo góc sẵn, dùng trong docs, README, ảnh chụp màn hình          |
| `devcaption-monochrome.svg`     | Bản một màu dạng viền: icon theo theme Android 13+, nền ảnh rối      |
| `devcaption-wordmark-light.svg` | Logo kèm chữ trên nền sáng                                           |
| `devcaption-wordmark-dark.svg`  | Logo kèm chữ trên nền tối                                            |
| `android/*.xml`                 | Vector drawable để chép thẳng vào app (xem bên dưới)                 |

Wordmark dùng Be Vietnam Pro 700, thiếu font thì lùi về font hệ thống. Nếu in hoặc dùng ngoài app, hãy chuyển chữ thành đường viền trước.

## Đưa vào app

- `android/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_notification.xml` → `app/src/main/res/drawable/`
- `android/ic_launcher.xml` → `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` và `ic_launcher_round.xml`
- minSdk 26 nên không cần PNG theo mật độ. Nếu cần ảnh 512×512, xuất từ `devcaption-icon.svg`.
- `ic_notification` là icon trên thanh trạng thái cho thông báo của `LiveCaptionService`.

Mọi nét vẽ nằm trong vùng an toàn 66dp (hình tròn bán kính 33 ở tâm lưới 108), nên mask tròn, squircle hay bo góc đều không cắt mất chi tiết.

## Màn mở app

Dùng splash của Android: nền một màu `#3d67ea` (điểm giữa gradient, vì splash của Android chỉ nhận một màu nền), giữa màn là `ic_launcher_foreground`. Không có chữ, không chờ thêm. `../screens/Splash.html` minh hoạ màu và logo.
