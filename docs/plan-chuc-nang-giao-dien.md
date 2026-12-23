# DevCaption – Kế hoạch chức năng và giao diện

> Nguồn sự thật về sản phẩm. Agent chỉ đọc, không sửa. Kỹ thuật chi tiết ở `tech-stack.md`, thiết kế ở `design/`.
> Lập ngày 09/12/2026. Lộ trình: thứ Hai 14/12/2026 → Chủ nhật 17/01/2027.
> **Phiên bản 2 (23/12/2026): giao diện mới, F-21 … F-29, mốc M6.** Mục 3.D mô tả giao diện mới và thay phần giao diện của F-01 … F-20; cách dịch, nghe và lưu dữ liệu giữ nguyên.

## 1. Tổng quan

DevCaption là app Android cá nhân cho dân IT người Việt:

- **Dịch văn bản IT Anh ↔ Việt**: đọc hiểu tài liệu, tin nhắn, ticket bằng tiếng Anh. Giữ nguyên code, log, lệnh, tên biến; áp bảng thuật ngữ; văn phong như kỹ sư Việt Nam trao đổi.
- **Nghe dịch trực tiếp Anh → Việt**: điện thoại đặt cạnh laptop trong cuộc họp tiếng Anh, nghe qua mic và hiện phụ đề tiếng Việt liên tục, tách theo người nói, lưu transcript.
- **Dịch ảnh Anh ↔ Việt**: chụp hoặc chọn ảnh, xem bản dịch dựng lại theo bố cục của ảnh hoặc đè lên ảnh.

Một người dùng, không đăng nhập, không máy chủ riêng, không thương mại, ưu tiên miễn phí: OpenRouter (model `:free`), Deepgram (tín dụng tặng 200 $) với Soniox làm nguồn nhận dạng dự phòng khi Deepgram hết hạn mức, ML Kit offline. Chi phí dự kiến 0 đ/tháng, chỉ nạp OpenRouter 10,8 $ một lần để mở 1.000 lượt/ngày.

## 2. Phạm vi

### Làm (v1)

- Dịch văn bản Anh ↔ Việt hiểu ngữ cảnh IT, giữ nguyên code, log, tên biến.
- Bảng thuật ngữ có sẵn khoảng 150 mục, thêm sửa được.
- Mục "DevCaption" khi bôi đen chữ ở app khác, và nhận văn bản chia sẻ.
- Nghe dịch trực tiếp Anh → Việt qua mic, tách người nói, chạy nền.
- Tự chuyển sang dịch offline khi hết lượt free hoặc mạng chập chờn.
- Lịch sử, transcript cuộc họp, thống kê lượt đã dùng.
- Dịch nội dung trong ảnh chụp hoặc ảnh từ thư viện (F-20, sau v1.0).

### Làm (v2, giao diện mới)

- Thiết kế lại toàn bộ màn hình: gradient xanh dương và pastel, bốn tab, thao tác chính nằm trong tầm ngón cái.
- Chế độ màu Sáng, Tối, Tự động (theo điện thoại).
- Chuyển động ngắn, nhẹ, không làm chậm app. Tốc độ được ưu tiên hơn hiệu ứng.
- Hiện phiên bản đang cài trong Cài đặt.

### Không làm

- Chiều nói (Việt → Anh phát vào cuộc họp), clone giọng.
- Đăng nhập, tài khoản, thanh toán, backend.
- Biên bản họp, hỏi đáp, gợi ý trả lời bằng AI.
- Bản Windows, iOS; phát hành lên Google Play.
- Thu âm thanh trực tiếp từ app họp trên điện thoại (Android không cho thu âm cuộc gọi).
- Dịch chữ viết tay, dịch qua camera theo thời gian thực, dịch nhiều ảnh một lúc, xuất ảnh đã dịch.

### Việc người làm trước khi bắt đầu (không phải ticket)

- Tạo tài khoản Deepgram và OpenRouter, nạp OpenRouter 10 $, nhập key trong app. Không bao giờ gửi key qua chat, issue hay repo.
- Chọn máy Android dùng thử (hãng, phiên bản Android).
- Chốt model free mặc định sau khi chạy bộ 30 câu ở M0.
- Chuẩn bị danh sách thuật ngữ riêng của dự án/công ty để nạp sẵn (nếu có).
- Quyết định có cần chế độ "Chỉ dùng offline" ngay từ M3 không (mặc định: có, là một công tắc trong Cài đặt).

## 3. Tính năng

Mã F-xx dùng chung với milestone và ticket. Mỗi tính năng có tiêu chí chấp nhận (AC) kiểm tra được; mục _(máy thật)_ chỉ kiểm tra được trên điện thoại.

### A. Dịch văn bản IT

#### F-01 · Dịch hai chiều (M1)

Màn Dịch có ô nhập và ô kết quả, nút ⇄ đổi chiều, tự nhận ngôn ngữ đầu vào.

- AC1: Nhập tiếng Anh, bấm Dịch → kết quả tiếng Việt; nhập tiếng Việt → kết quả tiếng Anh (tự nhận ngôn ngữ).
- AC2: Nút ⇄ đổi chiều và hoán đổi nội dung hai ô.
- AC3: Nút "Sao chép" chép kết quả vào clipboard và hiện thông báo ngắn "Đã sao chép".
- AC4: Phía trên kết quả luôn hiện nguồn dịch, ví dụ "OpenRouter · free" hoặc "ML Kit · offline".
- AC5: Thanh dưới cùng hiện "Hôm nay: N lượt · Còn M".

#### F-02 · Giữ nguyên kỹ thuật (M1)

Code block, `inline code`, URL, đường dẫn, lệnh, log, mã lỗi, tên biến/hàm/class không bị dịch.

- AC1: Mọi đoạn kỹ thuật trong đầu vào xuất hiện lại trong kết quả giống từng byte (kể cả khoảng trắng, xuống dòng trong code block).
- AC2: Nếu model làm mất hoặc sửa một đoạn kỹ thuật, app không trả kết quả thiếu code: thử model kế tiếp, rồi dịch offline.
- AC3: Tất cả ca trong `tests/golden/protected-segments/` đều đạt.
- Ví dụ: "The pipeline fails when `npm ci` runs on the staging runner." → "Pipeline bị lỗi khi chạy `npm ci` trên runner staging."

#### F-03 · Giữ thuật ngữ (M1)

deploy, merge, rollback, pull request… giữ tiếng Anh; có công tắc "Giữ thuật ngữ" để dịch hẳn.

- AC1: Công tắc "Giữ thuật ngữ: bật" (mặc định) → các thuật ngữ IT phổ biến giữ tiếng Anh.
- AC2: Tắt công tắc → thuật ngữ được dịch sang tiếng Việt, trừ các mục trong bảng đánh dấu "Giữ EN".
- AC3: Trong kết quả, thuật ngữ hiện như chữ thường, không tô nền, không đổi màu hay độ đậm (người dùng quyết định ngày 12/12/2026).

#### F-04 · Bảng thuật ngữ (M1)

Khoảng 150 thuật ngữ có sẵn; thêm, sửa, xoá; nhập xuất CSV.

- AC1: Lần mở đầu tiên đã có sẵn khoảng 150 mục (deploy, pull request, backlog, requirement, on-call…).
- AC2: Tìm theo thuật ngữ hoặc nghĩa, không phân biệt hoa thường và có/không dấu.
- AC3: Mỗi mục có: thuật ngữ, nghĩa, lựa chọn "Giữ EN" hoặc "Dịch VI", ghi chú.
- AC4: Thêm, sửa, xoá; xoá có hoàn tác.
- AC5: Xuất CSV (`term,translation,keep_english,note`, UTF-8) và nhập lại được cùng file đó; trùng thuật ngữ thì cập nhật.
- AC6: Bảng thuật ngữ được áp vào cả dịch LLM (qua prompt) và dịch offline (thay trước và sau khi dịch).

#### F-05 · Dự phòng offline (M1)

OpenRouter lỗi 429, hết lượt, lỗi máy chủ hoặc quá 6 giây → dịch bằng ML Kit, có nhãn nguồn dịch.

- AC1: OpenRouter trả 429/5xx hoặc quá 6 giây → kết quả vẫn có, dịch bằng ML Kit, nhãn "offline".
- AC2: Vượt 18 lượt/phút hoặc hạn mức ngày → dịch offline ngay, không gọi mạng.
- AC3: Công tắc "Chỉ dùng offline" trong Cài đặt → không có yêu cầu mạng nào tới OpenRouter.
- AC4: Chưa tải gói ML Kit EN↔VI → báo rõ "Chưa tải gói dịch offline" kèm nút tới Cài đặt, không treo.
- AC5: Lỗi mạng hiện thanh mỏng phía trên, không chặn màn hình.

#### F-17 · Cài đặt và API key (M1)

- AC1: Nhập key OpenRouter và Deepgram, và key Soniox (không bắt buộc, chỉ để dự phòng, xem F-19); key được mã hoá bằng Android Keystore (AES-GCM) và chỉ hiện dạng rút gọn (`sk-…abcd`).
- AC2: Nút "Kiểm tra" cho từng key, báo "Hợp lệ" hoặc lỗi cụ thể.
- AC3: Chọn model mặc định từ danh sách model `:free` và sắp xếp danh sách model dự phòng.
- AC4: Chỉnh cỡ chữ phụ đề 16–32sp (mặc định tiếng Việt 20sp, tiếng Anh 14sp), hạn mức lượt/ngày (mặc định 1.000), công tắc "Chỉ dùng offline".
- AC5: Tải và xoá gói ML Kit EN↔VI (khoảng 30 MB), chỉ tải qua Wi-Fi, có tiến độ.
- AC6: Chưa có key → màn hướng dẫn từng bước thay cho màn Dịch/Trực tiếp.

#### F-06 · "DevCaption" khi bôi đen (M2)

- AC1: Bôi đen chữ ở app khác → menu chọn chữ có mục "DevCaption".
- AC2: Chọn mục đó → cửa sổ nổi hiện bản dịch và nguồn dịch, có nút Sao chép và Mở trong app.
- AC3: _(máy thật)_ Bôi đen trong Slack hoặc Chrome ra bản dịch dưới 3 giây.

#### F-07 · Chia sẻ sang app (M2)

- AC1: Share văn bản (text/plain) từ Slack, Teams, Chrome… tới DevCaption → mở màn Dịch đã điền sẵn và tự dịch.

#### F-08 · Lịch sử, yêu thích (M2)

- AC1: Mỗi lần dịch được lưu: văn bản gốc, kết quả, chiều dịch, nguồn dịch, thời gian.
- AC2: Tìm kiếm toàn văn, tìm được cả khi gõ không dấu ("trien khai" ra "triển khai").
- AC3: Đánh dấu/bỏ yêu thích, lọc chỉ yêu thích, xoá từng mục.

#### F-18 · Thống kê lượt dùng (M2)

- AC1: Đếm lượt OpenRouter theo **ngày UTC** (đặt lại lúc 0h UTC = 7h sáng giờ Việt Nam) và số giây Deepgram, số giây Soniox.
- AC2: Màn thống kê: lượt LLM, lượt offline, phút Deepgram và phút Soniox theo ngày (7 ngày gần nhất).

### B. Nghe dịch trực tiếp

#### F-09 · Bắt đầu / Dừng (M3)

- AC1: Một nút lớn "Bắt đầu nghe" / "■ Dừng nghe"; đồng hồ thời lượng phiên.
- AC2: Lần đầu xin quyền mic; bị từ chối → màn giải thích và nút mở Cài đặt hệ thống.
- AC3: Chạy nền bằng foreground service có thông báo (nút Dừng, Tạm dừng); màn hình giữ sáng khi đang ở màn Trực tiếp.
- AC4: Có thanh mức âm để căn chỉnh vị trí điện thoại.
- AC5: _(máy thật)_ Chạy nền 60 phút liên tục không lỗi.

#### F-10 · Phụ đề liên tục (M3)

- AC1: Chữ tạm tiếng Anh hiện ngay ở dòng cuối, in nghiêng.
- AC2: Khi câu được chốt và dịch xong, dòng nghiêng được thay bằng câu tiếng Việt cỡ lớn (20sp) và câu tiếng Anh cỡ nhỏ (14sp) bên dưới.
- AC3: Danh sách tự cuộn theo câu mới; người dùng cuộn lên thì dừng tự cuộn và hiện nút "Mới nhất".
- AC4: _(máy thật)_ Phụ đề tiếng Việt trễ ≤ 3 giây sau khi người nói dứt câu.

#### F-11 · Tách người nói (M3)

- AC1: Mỗi câu có nhãn người nói ("Người 1", "Người 2"…) và màu riêng, giữ nguyên trong cả phiên.

#### F-12 · Dịch theo ngữ cảnh IT (M3)

- AC1: Mỗi lượt dịch trực tiếp gửi kèm 3 câu đã dịch trước đó và các thuật ngữ khớp trong bảng.
- AC2: Đoạn kỹ thuật và thuật ngữ được giữ như F-02, F-03.

#### F-13 · Giới hạn tốc độ (M3)

- AC1: Không quá 18 lượt gọi OpenRouter mỗi phút.
- AC2: Khi nói nhanh, các câu chốt trong tối đa 3 giây được gộp thành một lượt dịch.
- AC3: Vượt giới hạn → câu đó dịch offline, phụ đề không dừng.

#### F-14 · Đặt tên người nói (M4)

- AC1: Bấm nhãn "Người 1" để đổi tên; tên mới áp cho mọi câu của người đó trong phiên và trong transcript.
- AC2: Có thể đánh dấu một người là "Tôi" để ẩn câu của mình khỏi phụ đề (vẫn lưu).

#### F-15 · Tạm dừng khi tôi nói (M4)

- AC1: Giữ nút "Tôi đang nói" → ngừng gửi âm thanh; thả ra → tiếp tục, phiên không bị ngắt.

#### F-16 · Transcript (M4)

- AC1: Mỗi phiên được lưu: tiêu đề (sửa được), thời gian bắt đầu, thời lượng, số lượt LLM và offline.
- AC2: Xem lại transcript theo người nói và thời điểm; tìm kiếm trong transcript.
- AC3: Xuất file `.txt` và `.md` qua Share của Android.

#### Chung cho nghe trực tiếp

- Deepgram hết hạn mức hoặc key không dùng được → tự chuyển sang Soniox nếu đã nhập key (F-19).
- Mất kết nối Deepgram → hiện "Mất kết nối, đang thử lại", tự kết nối lại sau 1, 2, 4, 8 giây, giữ nguyên phiên và transcript.
- Hết lượt LLM → nhãn "đang dùng offline" trên thanh trạng thái.

#### F-19 · Dự phòng nhận dạng giọng nói: Soniox (M4)

Khi key Deepgram hết hạn mức (hết tín dụng 200 $), phụ đề trực tiếp vẫn phải chạy được bằng key Soniox mà người dùng tự nhập. Soniox là dịch vụ trả phí nên chỉ dùng khi cần.

- AC1: Cài đặt có ô key Soniox (không bắt buộc), lưu bằng Android Keystore như các key khác, hiện dạng rút gọn, có nút "Kiểm tra" báo "Hợp lệ" hoặc lỗi cụ thể. Không có key Soniox thì app vẫn dùng bình thường với Deepgram.
- AC2: Cài đặt có mục "Nguồn nhận dạng giọng nói" với ba lựa chọn: **Tự động** (mặc định: Deepgram trước, Soniox khi Deepgram không dùng được), **Chỉ Deepgram**, **Chỉ Soniox**.
- AC3: Ở chế độ Tự động, khi Deepgram báo hết tín dụng hoặc hạn mức, hoặc key không hợp lệ lúc kết nối, hoặc đóng kết nối vì lỗi xác thực, app chuyển sang Soniox ngay, kể cả giữa phiên đang nghe. Phiên và transcript đã có được giữ nguyên, không mất câu đã chốt. Lỗi mạng thông thường vẫn chỉ kết nối lại Deepgram theo 1, 2, 4, 8 giây, không chuyển sang Soniox.
- AC4: Khi đang dùng Soniox, thanh trạng thái hiện "Đang dùng Soniox (dự phòng)". Trong cùng một phiên không chuyển ngược về Deepgram; phiên sau thử lại Deepgram trước.
- AC5: Soniox cho kết quả giống Deepgram với phần còn lại của app: chữ tạm tiếng Anh in nghiêng, câu chốt, người nói và màu theo người nói, thuật ngữ trong bảng Thuật ngữ được gửi làm từ khoá (context) để nhận dạng đúng hơn.
- AC6: Cần Soniox mà chưa có key (hoặc key sai, hết tiền) → thông báo rõ nguyên nhân, kèm nút tới Cài đặt, không treo màn Trực tiếp.
- AC7: Số giây Soniox được đếm theo ngày UTC và hiện trong Thống kê (F-18). Key Soniox không bao giờ xuất hiện trong log, lỗi hay ảnh chụp màn hình.
- AC8: _(máy thật)_ Dùng key Deepgram đã hết hạn mức (hoặc cố ý sai) và key Soniox thật: phiên tự chuyển sang Soniox, phụ đề tiếp tục, chất lượng nhận dạng và tách người nói chấp nhận được qua mic.

### C. Dịch ảnh

#### F-20 · Dịch nội dung trong ảnh (M5)

Chụp ảnh hoặc chọn ảnh từ thư viện, app đọc chữ trong ảnh, dịch Anh ↔ Việt rồi hiện theo hai cách xem: **Theo bố cục** (dựng lại bằng giao diện của app, giống cấu trúc ảnh gốc) và **Đè lên ảnh**. Không có danh sách "loại ảnh" cố định: AI xem ảnh và mô tả nó bằng các khối ghép được với nhau, app vẽ từng khối theo kiểu của khối đó. Ảnh blog ra tiêu đề và đoạn văn, ảnh chat ra bong bóng của từng người, ảnh lẫn nhiều kiểu thì ghép nhiều loại khối.

Các loại khối:

| Khối       | Hiện trong "Theo bố cục"                                                                  | Ví dụ ảnh                    |
| ---------- | ----------------------------------------------------------------------------------------- | ---------------------------- |
| Tiêu đề    | Chữ lớn, đậm, 3 cấp                                                                       | Blog, tài liệu               |
| Đoạn văn   | Chữ thường                                                                                | Blog, email, ticket          |
| Danh sách  | Gạch đầu dòng hoặc đánh số, giữ số gốc                                                    | Tài liệu, release note       |
| Tin nhắn   | Bong bóng trái/phải như ảnh gốc, tên người gửi, giờ gửi, mỗi người một màu                | Slack, Teams, Messenger, Zalo |
| Code, log  | Font monospace, giữ nguyên, không dịch                                                    | Terminal, IDE, stack trace   |
| Bảng       | Hàng và cột, cuộn ngang được                                                              | Bảng cấu hình, so sánh       |
| Giao diện  | Nhãn, nút, thông báo: bản dịch và chữ gốc cỡ nhỏ bên dưới, theo thứ tự trên màn hình       | Màn hình app, hộp thoại lỗi  |

- AC1: Màn Dịch có nút "Chụp ảnh" và "Chọn ảnh". Chụp bằng app camera của máy, chọn bằng trình chọn ảnh của Android; app không xin thêm quyền nào. Huỷ giữa chừng thì về màn Dịch, nội dung đang nhập giữ nguyên.
- AC2: Chọn ảnh xong thì tự đọc chữ và dịch, hiện bước đang làm ("Đang đọc chữ…", "Đang dựng bố cục…", "Đang dịch…") và nút Huỷ. Chiều dịch tự nhận theo ngôn ngữ chiếm đa số trong ảnh, đổi được bằng nút ⇄ mà không phải chọn lại ảnh.
- AC3: "Theo bố cục" (mặc định) dựng ảnh bằng các khối ở bảng trên, đúng thứ tự đọc. Ảnh chat: tin của cùng một người có cùng tên và màu, bong bóng nằm đúng bên trái/phải như ảnh gốc; không đọc được tên thì dùng "Người A", "Người B"…; tin nằm bên phải mà không có tên thì ghi "Tôi". Ảnh blog: tiêu đề và đoạn văn tách riêng, đúng cấp.
- AC4: "Đè lên ảnh" vẽ bản dịch đúng vị trí từng đoạn chữ gốc, nền che lấy theo màu nền quanh đoạn đó, chữ tự thu nhỏ cho vừa (không dưới 10sp ở mức thu phóng 100%; dài hơn thì cắt bằng "…"). Phóng to, kéo được bằng hai ngón; chạm một đoạn để xem đủ bản gốc và bản dịch.
- AC5: Đổi qua lại giữa hai cách xem không gọi dịch lại và không tốn thêm lượt.
- AC6: Chữ hiện ra luôn lấy từ kết quả đọc chữ trên máy. AI xem ảnh chỉ được xếp các dòng đã đọc vào khối, không được thêm, bớt hay sửa chữ. Dòng nào AI bỏ sót vẫn hiện thành đoạn văn ở đúng thứ tự.
- AC7: F-02, F-03 và F-04 áp dụng như dịch văn bản: code, lệnh, URL, log, tên biến không bị dịch hay sửa so với chữ đọc được từ ảnh; trong "Đè lên ảnh", vùng code để nguyên ảnh gốc.
- AC8: Lần đầu dịch ảnh, app hỏi một lần: "Gửi ảnh cho AI để dựng đúng bố cục? Model miễn phí có thể lưu lại ảnh." với hai lựa chọn "Cho phép" và "Chỉ đọc trên máy". Đổi lại được bằng công tắc "Dùng AI xem ảnh" trong Cài đặt. Công tắc này tắt, đang bật "Chỉ dùng offline" hoặc đang chọn ML Kit ở màn Dịch → ảnh không bao giờ rời điện thoại.
- AC9: Không dùng được AI xem ảnh (đã tắt, chưa có key, lỗi, hết lượt, quá 20 giây, trả về sai định dạng) → vẫn có kết quả, kèm nhãn "Bố cục đơn giản": chữ được xếp thành đoạn văn theo vị trí, riêng ảnh chat thì theo AC15. "Đè lên ảnh" không bị ảnh hưởng.
- AC10: Dịch chữ dùng chung chuỗi dự phòng F-05 và hiện nguồn dịch như F-01. Mọi lượt gọi, kể cả lượt AI xem ảnh, tính vào giới hạn 18 lượt/phút và hạn mức ngày (F-13, F-18). Một ảnh chụp màn hình thông thường tốn không quá 3 lượt khi không có lỗi.
- AC11: Ảnh không có chữ → "Không tìm thấy chữ trong ảnh." kèm nút chọn ảnh khác. Ảnh không mở được → "Không mở được ảnh này." Không treo, không thoát app.
- AC12: Nút "Sao chép" chép toàn bộ bản dịch dạng chữ, theo thứ tự đọc; tin nhắn ghi dạng "Tên: nội dung". Bản dịch được lưu vào Lịch sử (F-08) dạng chữ; ảnh không được lưu và file tạm bị xoá khi rời màn.
- AC13: Cài đặt có mục "Model xem ảnh", chỉ liệt kê model `:free` nhận được ảnh, có model dự phòng như F-17 AC3.
- AC14: _(máy thật)_ Ảnh chụp màn hình Slack, một bài blog, một hộp thoại lỗi và một ảnh chụp màn hình laptop bằng camera: đọc đúng chữ, bố cục nhận ra được như ảnh gốc, có kết quả trong 15 giây khi mạng tốt.
- AC15: Trong "Bố cục đơn giản", app tự nhận ảnh chat ngay trên máy theo vị trí chữ (không gọi AI, không tốn lượt) và hiện bong bóng trái/phải, tên và màu như AC3. Nhận là chat khi có ít nhất hai tin kèm giờ gửi, trong đó có tên người gửi (kiểu Slack, Teams, nhóm Zalo), hoặc khi mỗi bên có ít nhất hai tin (kiểu Messenger). Không đủ dấu hiệu thì giữ dạng đoạn văn. Tin bên trái không đọc được tên thì ghi "Người A", kể cả khi thật ra có nhiều người. Blog, hộp thoại lỗi, bảng, terminal và màn cài đặt không bị dựng thành chat.

### D. Giao diện mới (v2)

F-21 … F-29 là việc mới, cần ticket mới, kể cả khi ticket F-01 … F-20 đã đóng. Các mục này chỉ thay giao diện và cách thao tác; quy tắc dịch, dự phòng, giới hạn lượt, key và dữ liệu đã lưu của F-01 … F-20 không đổi. Chỗ nào AC cũ nói khác về giao diện thì theo mục D.

Mockup từng màn ở `design/screens/`, ảnh tổng hợp sáng và tối ở `design/overview/`, token và chuyển động ở `design/README.md`. Làm F-21 trước, rồi F-22; F-23 … F-29 dựa trên hai mục đó.

**Áp dụng cho mọi mục F-21 … F-29:**

- Mọi màn đúng ở cả hai chế độ sáng và tối; chữ đạt tương phản từ 4.5:1; nút chạm từ 48dp; icon không có chữ đi kèm phải có nhãn cho TalkBack.
- Cỡ chữ hệ thống 200% vẫn đọc và bấm được: nội dung cuộn, không cắt mất nút.
- Mỗi mục cập nhật luôn các luồng Maestro có thao tác bị đổi. Không bỏ bớt điều đang được kiểm tra.
- Dữ liệu và cài đặt của bản đang cài còn nguyên sau khi cập nhật.

#### F-21 · Màu, chữ, logo và chế độ Sáng / Tối / Tự động (M6)

- AC1: Toàn app dùng bộ màu xanh dương trong `design/README.md`. Không còn màu xanh lá cũ (`#00a86b` và các màu đi kèm) ở màn hình, icon launcher hay thông báo.
- AC2: Cài đặt có mục "Giao diện", ô "Chế độ màu" với ba lựa chọn "Sáng", "Tối", "Tự động". Mặc định là "Tự động", đổi theo chế độ sáng, tối của điện thoại.
- AC3: Chọn xong thì đổi màu ngay, không khởi động lại app, không mất nội dung đang nhập và không ngắt phiên đang nghe. Mở lại app vẫn giữ lựa chọn; không có khung hình nào hiện sai chế độ lúc mở.
- AC4: Dòng giải thích dưới ô chọn: "Luôn dùng nền sáng", "Luôn dùng nền tối" hoặc "Theo chế độ sáng, tối của điện thoại". Cửa sổ nổi khi bôi đen cũng theo lựa chọn này. Biểu tượng trên thanh trạng thái của điện thoại luôn đọc được trên nền app.
- AC5: Tiêu đề dùng font Be Vietnam Pro đóng gói trong app, không tải từ mạng; nội dung dùng Roboto; code dùng font monospace.
- AC6: Icon launcher, icon theo theme và màn mở app dùng logo mới trong `design/logo/`. Màn mở app là màn splash của Android, không chờ thêm để khoe logo.

#### F-22 · Điều hướng bốn tab, chuyển động và tốc độ (M6)

- AC1: Dưới đáy có bốn tab **Dịch · Trực tiếp · Lịch sử · Thuật ngữ**, dạng thanh nổi bo tròn. Thanh trên của bốn tab có tiêu đề và nút **Cài đặt** (bánh răng) ở góc phải; không còn biểu tượng Lịch sử trên thanh trên.
- AC2: Màn con (Cài đặt, Thống kê, Dịch ảnh, transcript) có nút quay lại và không hiện thanh tab. Quay lại đúng tab trước đó, đúng vị trí cuộn.
- AC3: Đổi tab rồi quay lại thì nội dung đang nhập, kết quả, ô tìm kiếm và vị trí cuộn vẫn còn.
- AC4: Khoảng trống phía trên tiêu đề giống nhau ở mọi màn, không bị cộng hai lần khoảng trống của thanh trạng thái (lỗi của rc.7 ở màn Dịch).
- AC5: Chuyển động đúng thời lượng và kiểu trong `design/README.md` § Chuyển động. Bấm tiếp được ngay khi hiệu ứng còn đang chạy.
- AC6: Khi Android tắt hiệu ứng (tỉ lệ thời lượng hoạt ảnh bằng 0), app hiện thẳng trạng thái cuối.
- AC7: Hiệu ứng chỉ đổi vị trí, tỉ lệ, độ xoay và độ mờ. Không làm mờ nền (blur), không gradient chuyển động, không thư viện hoạt ảnh mới.
- AC8: _(máy thật)_ Trên cùng máy và cùng cách đo với bản 1.0.0-rc.7 (mở nguội 177 ms, 0,92% khung hình giật, p50 5 ms, p99 8 ms): mở nguội không quá 220 ms, khung hình giật không quá 1,5%, p99 không quá 12 ms khi đổi tab, cuộn Lịch sử và chạy phụ đề.

#### F-23 · Màn Dịch và cửa sổ nổi (M6)

Mockup: `TranslateEmpty`, `TranslateLoading`, `Translate`, `TranslateViEn`, `TranslateEngineSheet`, `TranslateOffline`, `TranslateNoPack`, `ProcessText`.

- AC1: Một thẻ nhập chứa đủ: chiều dịch và nút ⇄, ô nhập (gợi ý "Nhập hoặc dán nội dung cần dịch"), nút xoá nhanh ✕ khi có chữ, ba icon **Dán**, **Chụp ảnh**, **Chọn ảnh**, và nút "Dịch". Chưa có chữ thì nút "Dịch" mờ và không bấm được. Bấm "Dịch" thì bàn phím tự đóng để thấy trọn kết quả.
- AC2: "Dán" chép clipboard vào ô nhập, chưa dịch. Clipboard rỗng hoặc không phải chữ thì ô nhập giữ nguyên và hiện "Clipboard không có chữ".
- AC3: Khi chưa nhập gì, bên dưới có "Dịch gần đây" với tối đa 3 bản dịch mới nhất, không lặp: các bản dịch có cùng bản gốc và cùng chiều dịch chỉ hiện bản mới nhất (tab Lịch sử vẫn giữ đủ). Bấm một dòng thì mở lại bản gốc và bản dịch đã lưu, không gọi dịch lại. Chưa có lịch sử thì ẩn mục này.
- AC4: Đang dịch thì hiện ba vạch chờ ở chỗ kết quả. Thẻ kết quả chỉ hiện khi có kết quả, gồm nguồn dịch ("OpenRouter · free" hoặc "ML Kit · offline"), bản dịch, nút "Sao chép", icon **Yêu thích** và **Chia sẻ**. "Yêu thích" chính là yêu thích trong Lịch sử; "Chia sẻ" mở bảng chia sẻ của Android với bản dịch.
- AC5: Bấm "Sao chép" thì nút đổi thành "Đã sao chép" trong 1,6 giây.
- AC6: Chip nguồn dịch trên thanh trên mở bảng "Dịch bằng" từ dưới lên với "OpenRouter" ("Hiểu ngữ cảnh IT. Hôm nay còn N lượt.") và "ML Kit (offline)" ("Dịch ngay trên máy, không cần mạng."). Chọn xong thì bảng đóng và áp dụng cho lần dịch sau.
- AC7: Công tắc "Giữ thuật ngữ tiếng Anh" nằm dưới kết quả, tác dụng như F-03.
- AC8: Thanh lượt dùng ở cuối màn: "Hôm nay: N lượt", "Còn M" và vạch tiến độ.
- AC9: Lỗi hiện bằng thanh mỏng dưới thanh trên, dùng đúng câu trong `design/README.md`. Chưa tải gói offline thì thanh có nút "Cài đặt". Nội dung đang nhập luôn còn.
- AC10: Bôi đen chữ ở app khác → bản dịch hiện trong bảng ở cuối màn hình (không che đoạn đang bôi nếu đoạn đó ở nửa trên), có nguồn dịch, nút "Sao chép", "Mở trong app" và đóng.

#### F-24 · Màn Dịch ảnh (M6)

Mockup: `ImageConsent`, `ImageProcessing`, `Image`, `ImageArticle`, `ImageOverlay`, `ImageOriginalSheet`, `ImageNoText`. Quy tắc đọc và dựng ảnh giữ nguyên như F-20.

- AC1: Khi đang xử lý, màn hiện ảnh đã chọn với vệt sáng quét ngang và ba bước "Đang đọc chữ…", "Đang dựng bố cục…", "Đang dịch…"; bước chưa tới thì mờ. Bước không chạy (không dùng AI xem ảnh) thì không hiện. Có nút "Huỷ".
- AC2: Hộp hỏi gửi ảnh: tiêu đề "Gửi ảnh cho AI để dựng đúng bố cục?", nội dung "Model miễn phí có thể lưu lại ảnh. Đổi lại được trong Cài đặt.", hai nút "Chỉ đọc trên máy" và "Cho phép".
- AC3: Có kết quả: ô chọn "Theo bố cục" / "Đè lên ảnh", nút ⇄ trên thanh trên, nút "Sao chép" và "Ảnh khác" ngay dưới nội dung.
- AC4: Theo bố cục dùng màu và kiểu khối trong `design/README.md` § Màn Dịch ảnh.
- AC5: Đè lên ảnh có dòng "Chạm vào một đoạn để xem chữ gốc. Chụm hai ngón để phóng to." Chạm một đoạn → bảng từ dưới lên có bản dịch, bản gốc và nút "Sao chép đoạn này".
- AC6: Ảnh không có chữ → "Không tìm thấy chữ trong ảnh.", dòng phụ "Thử ảnh rõ hơn hoặc chụp gần hơn." và nút "Chọn ảnh khác".

#### F-25 · Màn Trực tiếp (M6)

Mockup: `LiveIdle`, `LiveStarting`, `Live`, `LiveNewCaption`, `LiveSelfSpeaking`, `LiveTextSize`, `LiveSpeakerRename`, `LiveReconnecting`, `LiveSoniox`, `LiveMiniBar`, `LiveNotification`, `LiveStopped`.

- AC1: Trước khi nghe: nút micro tròn lớn "Bắt đầu nghe", câu "Đặt điện thoại cạnh loa laptop. Phụ đề tiếng Việt hiện theo từng người nói.", ba dòng sẵn sàng **Micro**, **Deepgram** (hoặc **Soniox** khi chọn "Chỉ Soniox"), **Dịch online**. Dòng nào chưa sẵn sàng thì hiện lý do ngắn, bấm vào để đi sửa. Xem ba dòng này không gọi mạng thêm.
- AC2: "Phiên gần nhất" hiện tên, thời gian, thời lượng và nút "Nghe tiếp" để nối vào phiên đó. "Bắt đầu nghe" luôn tạo phiên mới, nên không còn nút "Phiên mới". Chưa có phiên nào thì ẩn mục này.
- AC3: Đang nghe: thanh tab ẩn; trên cùng là đồng hồ phiên, chip nguồn nhận dạng và chip "LLM còn N"; dưới cùng là thanh điều khiển gồm "Cỡ chữ", nút dừng tròn và "Tôi đang nói" (giữ để ngừng gửi âm thanh, F-15).
- AC4: Vòng quanh nút dừng phồng theo mức âm thật của mic, thay thanh mức âm cũ. Im lặng hoặc đang giữ "Tôi đang nói" thì vòng đứng yên.
- AC5: Câu mới nhất nằm trong thẻ, chữ lớn hơn các câu trước 2sp. Mỗi câu có ảnh đại diện tròn (chữ cái đầu của tên hoặc số người nói), tên cùng màu, câu tiếng Việt và câu tiếng Anh. Chữ tạm nằm riêng ở dòng cuối, in nghiêng.
- AC6: "Cỡ chữ" mở bảng có câu mẫu và thanh trượt 16–32sp, áp dụng ngay cho phụ đề phía sau và là cùng một giá trị với Cài đặt.
- AC7: Nút thu nhỏ (mũi tên xuống) và nút Back của điện thoại đưa về tab đang mở trước đó, phiên vẫn chạy. Khi đó mọi tab có thanh "Đang nghe" kèm đồng hồ ngay trên thanh tab; bấm vào thanh này hoặc tab Trực tiếp thì quay lại màn phụ đề.
- AC8: Bấm dừng → bảng "Đã lưu phiên": thời lượng, số người nói, ô "Tên phiên" sửa được, nút "Nghe tiếp" và "Xem lại" (mở transcript). Đóng bảng thì phiên vẫn được lưu. Phiên không có câu nào thì không hiện bảng.
- AC9: Bấm tên người nói mở hộp "Đổi tên Người 2" với ô "Tên" và công tắc "Đây là tôi" ("Ẩn câu của tôi khỏi phụ đề, vẫn lưu lại").
- AC10: Mất kết nối, dùng Soniox, dịch offline hiện bằng thanh mỏng hoặc chip màu bơ, danh sách phụ đề không bị che hay nhảy vị trí. Lý do offline cụ thể đang có ở v1 vẫn xem được khi bấm vào chip.
- AC11: Thông báo khi chạy nền có đồng hồ, câu tiếng Việt mới nhất, "Tạm dừng" và "Dừng". Trên màn khoá, câu phụ đề bị ẩn nếu điện thoại đặt ẩn nội dung nhạy cảm.
- AC12: Nút dừng đọc rõ ở cả hai chế độ màu (rc.7 bị chữ trắng trên nền nhạt ở chế độ tối).

#### F-26 · Lịch sử và transcript (M6)

Mockup: `History`, `HistoryFavorites`, `HistorySearch`, `HistoryUndo`, `Sessions`, `Transcript`, `TranscriptExport`, `TranscriptRename`.

- AC1: Lịch sử là một tab, có ô chọn "Bản dịch" / "Phiên họp", ô tìm "Tìm, gõ không dấu cũng được", và hai bộ lọc "Tất cả", "Yêu thích" cho bản dịch.
- AC2: Bản dịch gom theo ngày: "Hôm nay", "Hôm qua", rồi ngày cụ thể. Mỗi dòng có bản dịch, bản gốc, chiều dịch, nguồn dịch, giờ và nút yêu thích. Bấm vào thì mở lại ở tab Dịch, không gọi dịch lại.
- AC3: Khi tìm, đoạn khớp được tô nền, kể cả khi gõ không dấu ("trien khai" tô "triển khai").
- AC4: Vuốt ngang để xoá, hiện "Đã xoá 1 bản dịch" và "Hoàn tác" trong 5 giây; hoàn tác trả lại đúng mục, đúng trạng thái yêu thích. Với TalkBack, xoá được bằng thao tác tuỳ chỉnh của dòng.
- AC5: Dòng phiên họp có tên, thời gian, thời lượng, "LLM N · offline M". Phiên dưới 1 phút ghi số giây ("45 giây"), không ghi "0 phút"; quy tắc này dùng cho mọi chỗ hiện thời lượng phiên. Khi tên phiên còn là tên mặc định (đã có ngày giờ) thì dòng dưới không lặp lại thời gian, chỉ ghi thời lượng.
- AC6: Transcript có tên phiên, ngày giờ, thời lượng, số người nói, ô "Tìm trong phiên", các câu kèm ảnh đại diện, tên và thời điểm. Icon bút mở "Đổi tên phiên", icon chia sẻ mở "Xuất transcript" với "Văn bản .txt" và "Markdown .md".

#### F-27 · Bảng thuật ngữ (M6)

Mockup: `Glossary`, `GlossaryEdit`, `GlossaryCsv`, `GlossaryUndo`, `GlossaryNoResult`.

- AC1: Ô tìm ghi "Tìm trong N thuật ngữ" với N là số mục thật; bộ lọc "Tất cả", "Giữ EN", "Dịch VI" kết hợp được với tìm kiếm.
- AC2: Nút nổi "Thêm" ở góc dưới phải. Thêm và sửa bằng bảng từ dưới lên: "Thuật ngữ", "Nghĩa", hai lựa chọn "Giữ EN" / "Dịch VI" kèm ví dụ kết quả, "Ghi chú", nút "Lưu". Bàn phím mở không che ô đang nhập và nút "Lưu".
- AC3: Nhập và xuất CSV nằm trong menu ⋮, mở bảng "Bảng thuật ngữ" với "Nhập CSV" ("Trùng thuật ngữ thì cập nhật") và "Xuất CSV" ("N thuật ngữ").
- AC4: Xoá bằng vuốt ngang dòng như ở Lịch sử, hoặc bằng nút "Xoá thuật ngữ" ở cuối bảng sửa (không có trong bảng thêm). Dòng thuật ngữ không có icon thùng rác. Với TalkBack, xoá được bằng thao tác tuỳ chỉnh của dòng. Xoá có "Hoàn tác" và nút "Thêm" không bị che lúc đó.
- AC5: Không tìm thấy → "Không tìm thấy thuật ngữ" và nút "Thêm “từ đang tìm”"; bấm thì mở bảng thêm đã điền sẵn từ đó.
- AC6: Đang nhập dở trong bảng thêm hoặc sửa mà đóng bảng (Back, vuốt xuống, bấm ra ngoài) thì hiện "Chưa lưu thuật ngữ" và "Mở lại" trong 5 giây; bấm thì bảng mở lại với đúng nội dung đang nhập.

#### F-28 · Cài đặt, thống kê và mã phiên bản (M6)

Mockup: `Settings`, `SettingsKey`, `SettingsModels`, `SettingsOfflinePack`, `UsageStats`.

- AC1: Cài đặt chia nhóm theo thứ tự: "Giao diện", "API key", "Dịch", "Phụ đề trực tiếp", "Thống kê". Mọi cài đặt của v1 vẫn còn, kể cả "Hiện thời gian dịch" và "Sao chép log thời gian dịch" (hiện dưới công tắc đó khi đang bật).
- AC2: Cuối Cài đặt hiện tên và phiên bản đang cài dạng "DevCaption 1.0.0-rc.7 (8) · 5cbc5f9", gồm `versionName`, `versionCode` và 7 ký tự đầu của commit đã dựng ra bản đó, đọc từ chính bản đang cài, không viết cứng. Nhờ vậy phân biệt được hai bản cùng số phiên bản. Bản dựng không có thông tin commit thì bỏ phần sau dấu "·". Bấm vào thì chép dòng đó và hiện "Đã sao chép".
- AC3: Mỗi key một dòng, có dạng rút gọn và nhãn "Hợp lệ", "Chưa có", "Không hợp lệ" hoặc "Chưa kiểm tra". Nhãn là kết quả lần kiểm tra gần nhất, mở Cài đặt không tự gọi mạng. Bấm dòng thì mở bảng nhập key với "Kiểm tra" và "Lưu"; key đầy đủ không bao giờ hiện lại.
- AC4: "Model dịch" và "Model xem ảnh" là màn con: danh sách đánh số theo thứ tự dùng, "Đang dùng" và "Dự phòng", menu ⋮ để "Lên trên", "Xuống dưới", "Xoá", nút "Thêm model" (từ danh sách miễn phí hoặc theo ID như v1).
- AC5: "Gói dịch offline" là màn con, có tiến độ tải và nút xoá.
- AC6: Thống kê có tổng lượt LLM 7 ngày, biểu đồ cột từng ngày (hôm nay màu đậm hơn), bốn ô "Lượt offline", "Phút Deepgram", "Phút Soniox", "Còn lại hôm nay". Số liệu giống F-18 và đọc được bằng TalkBack.

#### F-29 · Lần đầu dùng, màn trống và lỗi (M6)

Mockup: `NoKeyTranslate`, `NoKeyLive`, `MicPermission`, `LiveNoCredit`, `HistoryEmpty`, `SessionsEmpty`.

- AC1: Chưa có key → nhập được ngay tại tab cần key: tiêu đề "Thêm API key OpenRouter để dịch hay hơn" hoặc "Thêm API key Deepgram để bắt đầu nghe", dòng "Key được mã hoá và chỉ nằm trên điện thoại này.", nút "Mở trang OpenRouter" / "Mở trang Deepgram" (mở trình duyệt), ô "API key" và nút "Lưu và kiểm tra". Hợp lệ thì vào thẳng màn dùng được; không hợp lệ hoặc không có mạng thì báo ngay dưới ô nhập và giữ nội dung ô.
- AC2: Khi đã chọn "Chỉ dùng offline" hoặc chọn ML Kit và đã tải gói thì tab Dịch dùng được mà không cần key.
- AC3: Chưa có quyền micro → "Cần quyền micro", "DevCaption cần micro để nghe cuộc họp và hiện phụ đề tiếng Việt.", nút "Mở Cài đặt hệ thống". Cấp quyền rồi quay lại thì màn tự cập nhật.
- AC4: Hết credit Deepgram và chưa có key Soniox → thanh "Hết credit Deepgram." có nút "Mở Cài đặt", giữa màn là "Thêm key Soniox để nghe tiếp" và "Hoặc nạp thêm credit Deepgram. Transcript của các phiên cũ vẫn còn nguyên."
- AC5: Lịch sử trống → "Chưa có bản dịch nào", "Mỗi lần dịch sẽ tự lưu ở đây để bạn tìm lại." và nút "Dịch thử một câu" (sang tab Dịch); "Chưa có phiên nào", "Bật nghe trong cuộc họp tới, transcript sẽ nằm ở đây." và nút "Bắt đầu nghe" (sang tab Trực tiếp, chưa tự nghe).

## 4. Màn hình

Điều hướng dưới đáy có bốn tab: **Dịch · Trực tiếp · Lịch sử · Thuật ngữ**. Nút **Cài đặt** (bánh răng) ở góc phải thanh trên; Thống kê mở từ Cài đặt. Khi đang nghe, thanh tab nhường chỗ cho thanh điều khiển. Mockup, token và chuyển động ở `design/`.

| Màn hình                    | Tính năng                     | Thiết kế (`design/screens/`)                          |
| --------------------------- | ----------------------------- | ----------------------------------------------------- |
| Dịch                        | F-01, F-02, F-03, F-05, F-23  | `Translate.html` và các trạng thái `Translate*.html`  |
| Cửa sổ nổi khi bôi đen      | F-06, F-23                    | `ProcessText.html`                                    |
| Dịch ảnh (mở từ màn Dịch)   | F-20, F-24                    | `Image.html` và `Image*.html`                         |
| Trực tiếp                   | F-09 … F-15, F-19, F-25       | `LiveIdle.html`, `Live.html` và `Live*.html`          |
| Lịch sử (bản dịch, phiên)   | F-08, F-16, F-26              | `History*.html`, `Sessions.html`, `Transcript*.html`  |
| Thuật ngữ                   | F-04, F-27                    | `Glossary.html` và `Glossary*.html`                   |
| Cài đặt, Thống kê           | F-17 … F-21, F-28             | `Settings*.html`, `UsageStats.html`                   |
| Lần đầu, trống, lỗi         | F-17, F-29                    | `NoKey*.html`, `MicPermission.html`, `LiveNoCredit.html`, `*Empty.html` |

Nguyên tắc: phụ đề đọc được từ 50 cm; luôn hiện nguồn dịch; nút chạm tối thiểu 48dp; lỗi mạng hiện thanh mỏng, không chặn màn hình; chế độ Sáng, Tối, Tự động; tốc độ được ưu tiên hơn hiệu ứng.

## 5. Milestone

Mỗi milestone là một bản APK có tiêu chí "xong khi" kiểm tra được.

| Mốc | Phiên bản          | Hạn        | Mục tiêu                                                              | Xong khi                                                              |
| --- | ------------------ | ---------- | --------------------------------------------------------------------- | --------------------------------------------------------------------- |
| M0  | Thử nghiệm         | 18/12/2026 | Dựng repo và CI, đo thật các dịch vụ trước khi viết tính năng         | Có bảng số đo độ trễ và chi phí thật; chốt model                      |
| M1  | v0.1 · Dịch văn bản | 27/12/2026 | Màn Dịch dùng được hằng ngày, giữ code và thuật ngữ, có dự phòng offline | 30/30 câu mẫu giữ nguyên code; tắt mạng vẫn dịch được              |
| M2  | v0.2 · Tích hợp    | 03/01/2027 | Dịch được từ bất kỳ app nào và tìm lại bản dịch cũ                    | Bôi đen trong Slack hoặc Chrome ra bản dịch dưới 3 giây               |
| M3  | v0.3 · Nghe trực tiếp | 10/01/2027 | Phụ đề tiếng Việt chạy liên tục trong cuộc họp, chạy nền           | Chạy nền 60 phút liên tục không lỗi; phụ đề tiếng Việt trễ ≤ 3 giây   |
| M4  | v1.0 · Phát hành   | 17/01/2027 | Hoàn thiện transcript, ổn định và dùng trong họp thật                 | 3 cuộc họp thật không mất phụ đề; APK v1.0 trên GitHub Releases      |
| M5  | v1.1 · Dịch ảnh    | 31/01/2027 | Dịch ảnh chụp và ảnh từ thư viện, theo bố cục hoặc đè lên ảnh         | Ảnh chat, blog, hộp thoại lỗi và ảnh chụp laptop đều ra bản dịch đúng bố cục (F-20 AC14) |
| M6  | v2.0 · Giao diện mới | 14/02/2027 | Giao diện xanh dương mới, bốn tab, sáng/tối/tự động, chuyển động nhẹ | Mọi màn khớp mockup ở cả hai chế độ màu; tốc độ đạt F-22 AC8 trên máy thật |

Tính năng theo mốc: M1 = F-01…F-05, F-17 · M2 = F-06, F-07, F-08, F-18 · M3 = F-09…F-13 · M4 = F-14, F-15, F-16, F-19 · M5 = F-20 · M6 = F-21…F-29.

## 6. Thứ tự ticket gợi ý (T-01 … T-39)

Ticket thật do BA tạo (tính năng) và Tech Lead chia nhỏ (ticket con). Bảng này là gợi ý thứ tự và phụ thuộc. Cỡ S = 1, M = 3, L = 5 điểm. Ticket đánh dấu **người** là việc đo đạc ở M0, không giao cho agent.

| Ticket | Mốc | Cỡ | Việc                                                     | Tính năng  | Cần trước       |
| ------ | --- | -- | -------------------------------------------------------- | ---------- | --------------- |
| T-01   | M0  | M  | Repo, Gradle KTS, Compose rỗng, CI ra APK cài được        | –          | –               |
| T-02   | M0  | M  | **Người:** đo Deepgram qua mic điện thoại (độ chính xác, độ trễ, giây/giờ) | F-10, F-11 | – |
| T-03   | M0  | M  | **Người:** chạy bộ 30 câu IT qua 3–5 model free, chọn mặc định và danh sách dự phòng | F-02, F-03 | – |
| T-04   | M0  | S  | **Người:** thử ML Kit EN↔VI trên cùng 30 câu             | F-05       | –               |
| T-05   | M1  | M  | Màn Dịch, đổi chiều, sao chép, thanh lượt dùng           | F-01       | T-01            |
| T-06   | M1  | M  | PromptBuilder và giữ đoạn kỹ thuật, thuật ngữ            | F-02, F-03 | T-03            |
| T-07   | M1  | M  | Bảng thuật ngữ 150 mục, thêm sửa xoá, CSV                | F-04       | T-01            |
| T-08   | M1  | M  | FallbackEngine sang ML Kit, nhãn nguồn dịch              | F-05       | T-04, T-06      |
| T-09   | M1  | S  | Màn Cài đặt, API key bằng Keystore, chọn model, cỡ chữ    | F-17       | T-01            |
| T-10   | M2  | M  | Mục "DevCaption" trong menu bôi đen, cửa sổ nổi          | F-06       | T-08            |
| T-11   | M2  | S  | Nhận văn bản qua Share                                   | F-07       | T-05            |
| T-12   | M2  | M  | Lịch sử, yêu thích, tìm không dấu (FTS4)                 | F-08       | T-05            |
| T-13   | M2  | S  | Bộ đếm lượt theo ngày UTC, RateLimiter 18/phút           | F-18, F-13 | T-08            |
| T-14   | M3  | M  | LiveCaptionService và AudioRecord, quyền mic             | F-09       | T-02            |
| T-15   | M3  | L  | DeepgramSocket: chữ tạm, câu chốt, người nói, màu        | F-10, F-11 | T-14            |
| T-16   | M3  | M  | Hàng đợi ≤ 18 lượt/phút, gộp 3 giây, ngữ cảnh 3 câu, lưu Segment | F-12, F-13 | T-15, T-13 |
| T-17   | M3  | S  | Tự chuyển ML Kit khi hết lượt, nhãn "offline"            | F-05       | T-16, T-08      |
| T-18   | M4  | M  | Lưu, xem lại và xuất transcript                          | F-16       | T-16            |
| T-19   | M4  | M  | Đặt tên người nói, tạm dừng khi tôi nói                  | F-14, F-15 | T-15            |
| T-20   | M4  | M  | Tự kết nối lại, màn thống kê sử dụng                     | F-18       | T-15, T-13      |
| T-22   | M4  | L  | SonioxSocket, chọn nguồn nhận dạng, tự chuyển khi Deepgram hết hạn mức, key Soniox, đếm giây | F-19, F-17, F-18 | T-15, T-09, T-20 |
| T-21   | M4  | L  | **Người + agent:** dùng trong 3 cuộc họp thật, sửa lỗi, ra v1.0 | –   | T-18, T-19, T-20, T-22 |
| T-23   | M5  | S  | **Người:** thử các model free nhận ảnh trên khoảng 10 ảnh thật, chọn mặc định và dự phòng | F-20 | – |
| T-24   | M5  | M  | Đọc chữ bằng ML Kit: dòng chữ và toạ độ, xoay và thu nhỏ ảnh, bản giả cho test | F-20 | – |
| T-25   | M5  | L  | AI xem ảnh: gửi ảnh, đọc và kiểm tra JSON khối, bố cục đơn giản khi lỗi | F-20 | T-24     |
| T-26   | M5  | M  | Dịch các khối qua chuỗi dự phòng, gộp lượt, lưu lịch sử   | F-20, F-05 | T-24            |
| T-27   | M5  | L  | Nút chụp/chọn ảnh, màn Dịch ảnh "Theo bố cục", hỏi đồng ý, mục trong Cài đặt | F-20 | T-25, T-26 |
| T-28   | M5  | M  | Cách xem "Đè lên ảnh": che nền, co chữ, phóng to, chạm xem gốc | F-20 | T-27            |
| T-29   | M5  | M  | Tự nhận ảnh chat trên máy trong bố cục đơn giản (AC15)    | F-20 | T-25            |
| T-30   | M6  | M  | Bộ màu, font, logo, splash; chế độ Sáng / Tối / Tự động   | F-21 | –               |
| T-31   | M6  | M  | Bốn tab, thanh trên, màn con, chuyển động dùng chung      | F-22 | T-30            |
| T-32   | M6  | M  | Màn Dịch mới, bảng chọn nguồn dịch, cửa sổ nổi            | F-23 | T-31            |
| T-33   | M6  | M  | Màn Dịch ảnh mới                                          | F-24 | T-31            |
| T-34   | M6  | L  | Màn Trực tiếp: trước khi nghe, đang nghe, thu nhỏ, kết thúc, thông báo | F-25 | T-31 |
| T-35   | M6  | M  | Tab Lịch sử, vuốt xoá, tô đoạn tìm, transcript            | F-26 | T-31            |
| T-36   | M6  | M  | Thuật ngữ: bộ lọc, bảng thêm sửa, menu CSV                | F-27 | T-31            |
| T-37   | M6  | M  | Cài đặt chia nhóm, mã phiên bản, màn model, thống kê      | F-28 | T-31            |
| T-38   | M6  | M  | Nhập key tại chỗ, quyền micro, màn trống                  | F-29 | T-32, T-34, T-35 |
| T-39   | M6  | S  | **Người:** đo tốc độ trên máy thật, so với rc.7           | F-22 | T-30 … T-38     |

## 7. Quy trình phát hành

- `dev` là nhánh tích hợp; `main` chỉ người merge khi chốt một milestone.
- APK debug từ `dev` chỉ được build khi người dùng yêu cầu (workflow Debug APK, chạy tay hoặc bằng `scripts/download-latest-apk.ps1`) để cài thử.
- Cuối mỗi milestone: người gắn tag `v0.x.0` trên `main`, build APK ký bằng keystore cá nhân, đăng lên GitHub Releases.
- Thử thật: video họp tiếng Anh phát từ laptop, điện thoại cách 50 cm; ghi lỗi vào GitHub Issues bằng mẫu Bug.
