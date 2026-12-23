# DevCaption – Thiết kế (phiên bản 2)

Nguồn thiết kế cho agent (agent trong CI không mở được link artifact trên claude.ai). Phiên bản 2, ngày 23/12/2026, thay toàn bộ thiết kế xanh lá cũ. Yêu cầu từng màn ở `docs/plan-chuc-nang-giao-dien.md` mục 3.D (F-21 … F-29).

- `screens/*.html`: mỗi file một màn hoặc một trạng thái, khung 390 × 844. Mở trực tiếp bằng trình duyệt; màu theo chế độ sáng, tối của máy. Ép một chế độ bằng cách đặt `data-theme="light"` hoặc `data-theme="dark"` ở thẻ `<html>`.
- `overview/<nhóm>-light.jpg` và `-dark.jpg`: ảnh tổng hợp để xem nhanh cả hai chế độ.

Nội dung câu dịch, tên người, tên phiên, con số và tên model trong mockup là ví dụ. Chữ giao diện (tiêu đề, nút, nhãn, thông báo) là chữ thật. Khi khác nhau: plan trước, rồi README này, rồi mockup.

`1px` trong mockup là `1dp`, cỡ chữ `1px` là `1sp`. Khoảng 34px phía trên tiêu đề đã gồm thanh trạng thái của điện thoại; trong app dùng window insets, không viết cứng.

## Màn hình

| Màn hình | File trong `screens/` | Tính năng |
| -------- | --------------------- | --------- |
| Dịch | `Translate` (có kết quả), `TranslateEmpty` (lúc mở), `TranslateLoading`, `TranslateViEn`, `TranslateEngineSheet`, `TranslateOffline`, `TranslateNoPack` | F-23 |
| Cửa sổ nổi khi bôi đen | `ProcessText` | F-23 |
| Dịch ảnh | `Image` (ảnh chat), `ImageArticle`, `ImageOverlay`, `ImageOriginalSheet`, `ImageProcessing`, `ImageConsent`, `ImageNoText` | F-24 |
| Trực tiếp | `LiveIdle` (trước khi nghe), `LiveStarting`, `Live` (đang nghe), `LiveNewCaption`, `LiveSelfSpeaking`, `LiveTextSize`, `LiveSpeakerRename`, `LiveReconnecting`, `LiveSoniox`, `LiveMiniBar`, `LiveNotification`, `LiveStopped` | F-25 |
| Lịch sử | `History`, `HistoryFavorites`, `HistorySearch`, `HistoryUndo`, `Sessions` | F-26 |
| Transcript | `Transcript`, `TranscriptExport`, `TranscriptRename` | F-26 |
| Thuật ngữ | `Glossary`, `GlossaryEdit`, `GlossaryCsv`, `GlossaryUndo`, `GlossaryNoResult` | F-27 |
| Cài đặt, Thống kê | `Settings`, `SettingsKey`, `SettingsModels`, `SettingsOfflinePack`, `UsageStats` | F-28 |
| Lần đầu, trống, lỗi | `NoKeyTranslate`, `NoKeyLive`, `MicPermission`, `LiveNoCredit`, `HistoryEmpty`, `SessionsEmpty` | F-29 |
| Nhận diện, chuyển động | `Logo`, `Splash`, `Motion` | F-21, F-22 |

Trạng thái chưa có mockup thì ghép từ các thành phần dưới đây.

## Token

### Màu

Tên token là tên biến CSS trong mockup.

| Token | Sáng | Tối | Dùng cho |
| ----- | ---- | --- | -------- |
| `bg-top`, `bg-mid`, `bg-bottom` | `#d6e8ff`, `#eef5ff`, `#e6e6ff` | `#12264a`, `#111a30`, `#171731` | Nền app: gradient 165°, điểm dừng 0%, 48%, 100% |
| `surface` | `#ffffff` | `#1e2a44` | Thẻ, thanh tab, bảng từ dưới lên, hộp thoại |
| `ink` | `#0f1b33` | `#edf3ff` | Chữ chính; nền nút dừng, thanh "Đang nghe", thông báo hoàn tác (chữ trên đó dùng `surface`) |
| `muted` | `#4b5a75` | `#b4c1d8` | Chữ phụ, câu tiếng Anh dưới phụ đề, chữ tạm, viền ô nhập |
| `primary` | `#1d5bd6` | `#8fc0ff` | Icon thao tác, công tắc bật, liên kết |
| `grad-start` → `grad-end` | `#1f6feb` → `#5b5fe8` | `#7db8ff` → `#a3a6ff` | Nút chính: gradient 100° |
| `on-grad` | `#ffffff` | `#0a1a3f` | Chữ và icon trên nút chính |
| `container` / `on-container` | `#bfdaff` / `#123f94` | `#1e427a` / `#d3e6ff` | Nút phụ, chip đang chọn, nhãn "Giữ EN", đoạn khớp khi tìm |
| `container-alt` / `on-container-alt` | `#d9d6ff` / `#3a349c` | `#38387a` / `#deddff` | Chip nguồn dịch online, nhãn "Dịch VI", cuối gradient của tab và ô đang chọn |
| `alert` / `on-alert` | `#ffdde8` / `#8a1c46` | `#5a273f` / `#ffc7da` | Thanh lỗi, nhãn "Không hợp lệ", nút "Xoá thuật ngữ" |
| `warning` / `on-warning` | `#ffedb3` / `#644600` | `#4c3c13` / `#ffe29a` | Offline, Soniox dự phòng, "Đang giữ", nhãn "Chưa có" |
| `success` / `on-success` | `#d2f0df` / `#0b5138` | `#1f4735` / `#aeefd0` | "Hợp lệ", dòng đã sẵn sàng |
| `divider` | `#dce5f2` | `#38476a` | Đường kẻ trong thẻ, nền thanh tiến độ |
| `code-bg` | `#eef3fb` | `#101829` | `inline code`, code block, ô lựa chọn chưa chọn |
| `speaker-1` … `speaker-6` | `#1d5bd6`, `#0a6b66`, `#8a3fa8`, `#a3470b`, `#b3265e`, `#3f6b1d` | `#8fc0ff`, `#6fd8cf`, `#e3b0f5`, `#ffb77a`, `#ff9dbb`, `#b5db8b` | Màu người nói; quá 6 người thì lặp lại |

Mọi cặp chữ và nền ở bảng trên đạt từ 4.5:1. Tab và ô đang chọn dùng gradient 100° từ `container` đến `container-alt`, chữ `on-container`. Không dùng màu động của Android.

Bộ token cũ đổi sang: `primary-container` → `container`, `term-bg`/`term-fg` → `container-alt`/`on-container-alt` (chỉ cho nhãn "Dịch VI", không tô thuật ngữ trong kết quả), `outline` → `muted` cho ô nhập và `divider` cho đường kẻ, `surface-variant` → `code-bg`, `result-bg`/`result-outline` → `surface` không viền.

### Chữ

| Kiểu | Font | Cỡ |
| ---- | ---- | -- |
| Tiêu đề tab | Be Vietnam Pro 700 | 26sp |
| Tiêu đề màn con, bảng, đồng hồ phiên | Be Vietnam Pro 700 | 20sp |
| Tiêu đề nhóm | Be Vietnam Pro 700 | theo mockup |
| Nội dung | Roboto 400, 500 | 15sp, giãn dòng 1.45 |
| Chữ phụ, chip | Roboto 400, 500 | 13sp, không nhỏ hơn 12sp |
| Code | monospace | theo mockup |

Phụ đề: tiếng Việt mặc định **20sp** (500), câu mới nhất lớn hơn **2sp**, tiếng Anh bằng 70% tiếng Việt (mặc định 14sp). Chỉnh được 16–32sp. Chữ tạm 16sp, nghiêng, màu `muted`.

### Hình khối

- Thẻ, hộp thoại bo 24dp; bảng từ dưới lên bo 28dp ở hai góc trên; ô nhập bo 16dp; nút, chip, ô tìm, thanh tab dạng viên thuốc.
- Thẻ không viền, không bóng. Chỉ nút nổi "Thêm" có bóng nhẹ.
- Lề màn 12–20dp, khoảng cách giữa các thẻ 12dp.
- Nút và icon có vùng chạm từ **48dp**. Nút dừng nghe 64dp, nút bắt đầu nghe 120dp.
- Icon theo bộ Material Symbols dạng đặc như trong mockup, không dùng emoji.

## Thành phần chung

- **Thanh trên (tab và màn con):** nền trong suốt, gradient của app chạy liền từ mép trên màn hình qua sau thanh trạng thái và tiêu đề, không có đường cắt.
- **Thanh trên của tab:** tiêu đề 26sp bên trái; bên phải là chip hoặc icon của màn, rồi Cài đặt.
- **Thanh trên của màn con:** nút quay lại, tiêu đề 20sp, icon thao tác bên phải.
- **Thanh tab:** nổi, bo tròn, bốn ô bằng nhau, icon trên chữ dưới, viên nền trượt theo tab đang chọn. Danh sách cuộn tiếp phía sau thanh tab, không bị cắt ngang ở mép trên của thanh; cuộn hết thì mục cuối nằm trọn phía trên thanh tab và nút nổi.
- **Ô chọn hai, ba phần** (Bản dịch / Phiên họp, Theo bố cục / Đè lên ảnh, Sáng / Tối / Tự động): nền `surface`, viên nền trượt.
- **Bảng từ dưới lên:** dùng cho chọn, nhập nhanh và xuất. Vuốt xuống, bấm ra ngoài hoặc nút Back để đóng. **Hộp thoại** chỉ dùng khi cần trả lời (gửi ảnh cho AI) hoặc đổi tên.
- **Thanh mỏng:** ngay dưới thanh trên, tối đa một thanh, có thể kèm một nút. Nền `alert` cho lỗi, `warning` cho chuyển sang dự phòng.
- **Màn trống:** icon trong vòng tròn, một tiêu đề, một câu giải thích, nhiều nhất một nút.

### Câu trên thanh lỗi

Ô nhập luôn giữ nguyên nội dung.

- Hết lượt (vượt 18 lượt/phút hoặc hạn mức ngày): "Đã hết lượt dịch hôm nay, chuyển sang dịch offline."
- Hết credit OpenRouter: "Hết credit OpenRouter."
- Sai API key: "API key không hợp lệ, kiểm tra trong Cài đặt."
- Quá giờ hoặc lỗi mạng: "Lỗi mạng, thử lại sau."
- Chưa tải gói ML Kit: "Chưa tải gói dịch offline."
- Mất kết nối khi đang nghe: "Mất kết nối, đang thử lại" (tự kết nối lại sau 1, 2, 4, 8 giây).

Các câu lỗi khác đang có trong app giữ nguyên.

## Màn Dịch ảnh

- **Tiêu đề:** cấp 1 là 20sp, cấp 2 là 17sp, cấp 3 là 15sp, đều đậm. **Đoạn văn, danh sách:** 14sp.
- **Tin nhắn:** bong bóng bo 18dp, rộng tối đa 82% màn, chữ `ink`. Bên phải nền `container`. Bên trái mỗi người một màu nền theo thứ tự xuất hiện: `container-alt`, `success`, `warning`, `alert`, quá 4 người thì lặp lại. Tên 12sp đậm và giờ gửi 12sp dùng màu `on-…` của nền đó. Tin liên tiếp của cùng một người chỉ hiện tên một lần.
- **Code:** nền `code-bg`, bo 12dp, monospace 12sp, cuộn ngang. **Bảng:** viền `divider`, hàng đầu nền `code-bg`.
- **Giao diện:** mỗi nhãn một ô nền `code-bg` bo 12dp, bản dịch 14sp, chữ gốc 12sp màu `muted` bên dưới.
- **Đè lên ảnh:** ảnh nằm trọn chiều ngang; chữ dịch đen hoặc trắng tuỳ nền để đạt tương phản 4.5:1.
- Nhãn "Bố cục đơn giản" là chip `warning` dưới ô chọn cách xem, hiện cả khi app tự nhận ra ảnh chat.

## Chuyển động

Xem `screens/Motion.html` (các mẫu lặp lại chỉ để minh hoạ, trong app mỗi hiệu ứng chạy một lần).

| Khi nào | Hiệu ứng | Thời lượng |
| ------- | -------- | ---------- |
| Đổi tab, đổi ô chọn | Viên nền trượt sang, nội dung mờ dần 160 ms | 260 ms |
| Mở màn con | Trượt 28dp từ phải và rõ dần | 240 ms, quay lại 180 ms |
| Có bản dịch | Thẻ kết quả nhích lên 14dp và rõ dần | 240 ms |
| Đang chờ dịch | Vệt sáng chạy qua ba vạch chờ, dừng khi có kết quả | lặp 1,1 s |
| Đổi chiều dịch | Mũi tên xoay nửa vòng, rung nhẹ | 260 ms |
| Câu phụ đề mới | Câu chốt nhích lên, câu trước về cỡ thường, danh sách cuộn theo | 220 ms |
| Mức âm | Vòng quanh nút dừng phồng theo mic, tỉ lệ 1 đến 1,28 | theo âm thanh |
| Yêu thích, sao chép | Icon nảy một lần, rung nhẹ | 280 ms |
| Đang đọc ảnh | Vệt sáng quét ngang ảnh, dừng khi đọc xong | lặp 1,2 s |
| Bảng từ dưới lên | Trượt lên | mặc định Material 3 |

Easing: vào `cubic-bezier(0, 0, .2, 1)`, chuyển vị trí `cubic-bezier(.2, 0, 0, 1)`.

Quy tắc: chỉ đổi vị trí, tỉ lệ, độ xoay, độ mờ; không làm mờ nền; không gradient chuyển động ngoài vệt sáng khi chờ; thao tác không chờ hiệu ứng; màn Trực tiếp chỉ có vòng mức âm chạy liên tục; Android tắt hiệu ứng thì hiện thẳng kết quả.

## Nguyên tắc

- Phụ đề đọc được từ khoảng cách 50 cm.
- Luôn hiện nguồn dịch.
- Lỗi mạng không chặn màn hình.
- Tốc độ được ưu tiên hơn hiệu ứng.

## Logo

Xem `logo/README.md`. Icon launcher, icon theo theme và icon thông báo đã có sẵn dạng vector drawable trong `logo/android/`.
