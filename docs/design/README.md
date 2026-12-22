# DevCaption – Thiết kế

Nguồn thiết kế cho agent (agent trong CI không mở được link artifact trên claude.ai). Material 3, chữ lớn dễ đọc khi họp. Nội dung chữ trong mockup là ví dụ minh hoạ; chuỗi giao diện chính thức nằm trong `docs/plan-chuc-nang-giao-dien.md`.

## Màn hình

| Màn hình  | File                       | Tính năng              |
| --------- | -------------------------- | ---------------------- |
| Dịch      | `screens/Translate.html`   | F-01, F-02, F-03, F-05 |
| Dịch ảnh  | `screens/Image.html`       | F-20                   |
| Trực tiếp | `screens/Live.html`        | F-09 … F-13            |
| Thuật ngữ | `screens/Glossary.html`    | F-04                   |

Các màn chưa có mockup (Lịch sử, Transcript, Cài đặt, Thống kê, cửa sổ nổi khi bôi đen, hướng dẫn khi chưa có key, giải thích quyền mic) dùng cùng token và thành phần dưới đây: thanh trên, danh sách dạng `gl` như màn Thuật ngữ, thẻ kết quả như màn Dịch, nút dạng viên thuốc.

## Bố cục chung

- **Thanh trên:** tiêu đề màn (17sp, đậm), một chip trạng thái (nguồn dịch, đồng hồ phiên hoặc số mục), rồi hai biểu tượng **Lịch sử** và **Cài đặt** ở góc phải.
- **Điều hướng dưới đáy:** ba tab **Dịch · Trực tiếp · Thuật ngữ** (Material 3 `NavigationBar`, chỉ báo tab đang chọn màu `primary-container`).
- **Thanh trạng thái phụ** (`stat`) ở cuối nội dung: lượt đã dùng / còn lại, hoặc nguồn nhận dạng và số lượt LLM còn.
- Lỗi mạng: thanh mỏng ngay dưới thanh trên, không dùng hộp thoại.
- Câu trên thanh lỗi khi dịch thất bại (màn Dịch), mỗi loại lỗi một câu; ô nhập giữ nguyên:
  - Hết lượt (vượt 18 lượt/phút hoặc hạn mức ngày): "Đã hết lượt dịch hôm nay, chuyển sang dịch offline."
  - Hết credit OpenRouter: "Hết credit OpenRouter."
  - Sai API key: "API key không hợp lệ, kiểm tra trong Cài đặt."
  - Quá giờ hoặc lỗi mạng: "Lỗi mạng, thử lại sau."
  - Chưa tải gói ML Kit: "Chưa tải gói dịch offline."

## Màn Dịch ảnh (F-20)

- Mở từ nút "Chụp ảnh" hoặc "Chọn ảnh" dưới ô nhập của màn Dịch; thanh trên có nút quay lại, không hiện điều hướng dưới đáy.
- Chọn cách xem bằng hai nút liền nhau "Theo bố cục" và "Đè lên ảnh", nút đang chọn nền `primary-container`.
- **Tiêu đề:** cấp 1 là 20sp, cấp 2 là 17sp, cấp 3 là 15sp, đều đậm. **Đoạn văn, danh sách:** 14sp.
- **Tin nhắn:** bong bóng bo 14dp, rộng tối đa 82% màn. Bên trái nền `surface-variant`, bên phải nền `primary-container`. Tên 12sp đậm theo màu người nói (`speaker-1`, `speaker-2`…), giờ gửi 12sp màu `muted`. Tin liên tiếp của cùng một người chỉ hiện tên một lần.
- **Code:** nền `code-bg`, bo 8dp, monospace 12sp, cuộn ngang. **Bảng:** viền `outline`, hàng đầu nền `surface-variant`.
- **Giao diện:** mỗi nhãn một ô viền `outline` bo 8dp, bản dịch 14sp, chữ gốc 12sp màu `muted` bên dưới.
- **Đè lên ảnh:** ảnh nằm trọn chiều ngang; chữ dịch đen hoặc trắng tuỳ nền để đạt tương phản 4.5:1.
- Nhãn "Bố cục đơn giản" dùng thanh `stat`, hiện cả khi app tự nhận ra ảnh chat; bong bóng vẽ giống hệt khi có AI. Câu hỏi đồng ý gửi ảnh là hộp thoại Material 3, hai lựa chọn ngang nhau.

## Token

### Màu (chế độ sáng)

| Token                    | Giá trị   | Dùng cho                                         |
| ------------------------ | --------- | ------------------------------------------------ |
| `primary`                | `#00a86b` | Màu chính, nút ⇄, icon                           |
| `primary-dark`           | `#007a4e` | Chữ "Dev" trong logo, người nói 1                |
| `primary-container`      | `#e8f7f0` | Chip trạng thái, nhãn "Giữ EN", tab đang chọn    |
| `on-primary-container`   | `#006b44` | Chữ trên `primary-container`                     |
| `term-bg` / `term-fg`    | `#ffe1e8` / `#8a1c3a` | Tô thuật ngữ trong kết quả, nhãn "Dịch VI" (plan gọi màu thuật ngữ là `#ffd6e0`, mockup dùng `#ffe1e8` cho nền chữ; dùng `#ffe1e8`) |
| `ink`                    | `#111111` | Chữ chính, nút "Dừng nghe"                       |
| `muted`                  | `#5d6762` | Chữ phụ, câu tiếng Anh dưới phụ đề, chữ tạm      |
| `outline`                | `#d6dbd8` | Viền ô nhập, nút viên thuốc                      |
| `divider`                | `#e6e9e7` | Đường kẻ dưới thanh trên                         |
| `surface-variant`        | `#f1f3f2` | Nền chọn ngôn ngữ, thanh `stat`                  |
| `result-bg` / `result-outline` | `#f3fbf7` / `#bfe8d4` | Ô kết quả dịch                       |
| `code-bg`                | `#e9ecea` | Nền `inline code` và code block                  |
| `speaker-1`, `speaker-2` | `#007a4e`, `#b0204a` | Màu người nói; thêm người thì lấy tiếp từ bảng: `#1565c0`, `#8e24aa`, `#ef6c00`, `#00838f` |

### Màu (chế độ tối, theo hệ thống)

Nền `#04140d`, bề mặt `#0a2118`, chữ `#e6f2ec`, chữ phụ `#9db3a8`, viền `#1e3a2e`, `primary` `#3fd69b`, `primary-container` `#0b2a1d`, thuật ngữ nền `#3a1a25` chữ `#ffb3c6`, code `#0a1d15`. Màu người nói dùng bản sáng hơn (`#3fd69b`, `#ff8fab`…) để đạt tương phản 4.5:1.

### Chữ

- Font hệ thống (Roboto); code dùng font monospace hệ thống.
- Phụ đề: tiếng Việt **20sp** (đậm vừa), tiếng Anh **14sp** (màu `muted`), chỉnh được 16–32sp trong Cài đặt (tiếng Anh luôn bằng 70% tiếng Việt).
- Chữ tạm (chưa chốt): 14sp, nghiêng, màu `muted`.
- Nội dung thường 14sp; nhãn nhỏ 12sp.

### Hình khối

- Bo góc: ô nhập 10dp, chip/ô nhỏ 8dp, nút và nhãn dạng viên thuốc 99dp.
- Phụ đề: vạch trái 4dp màu người nói, tên người nói 12sp cùng màu.
- Nút chạm tối thiểu **48dp**; nút "Dừng nghe" rộng hết màn, cao 48dp.

## Nguyên tắc

- Phụ đề đọc được từ khoảng cách 50 cm.
- Luôn hiện nguồn dịch (LLM hay ML Kit "offline").
- Lỗi mạng hiện thanh mỏng, không chặn màn hình.
- Có chế độ tối theo hệ thống.

## Trạng thái cần thiết kế

- Chưa nhập API key: hướng dẫn từng bước.
- Chưa cấp quyền mic: màn giải thích.
- Hết lượt LLM: nhãn "đang dùng offline".
- Mất kết nối Deepgram: "Mất kết nối, đang thử lại", tự kết nối lại (1, 2, 4, 8 giây).

## Logo

Xem `logo/README.md`. Icon launcher, icon theo theme và icon thông báo đã có sẵn dạng vector drawable trong `logo/android/`.
