# DevCaption – Kế hoạch chức năng và giao diện

> Nguồn sự thật về sản phẩm. Agent chỉ đọc, không sửa. Kỹ thuật chi tiết ở `tech-stack.md`, thiết kế ở `design/`.
> Lập ngày 09/12/2026. Lộ trình: thứ Hai 14/12/2026 → Chủ nhật 17/01/2027.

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
- AC3: Trong kết quả, thuật ngữ khớp bảng được tô nền hồng `term-bg` (`#ffe1e8`, xem `design/README.md`).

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

## 4. Màn hình

Điều hướng dưới đáy có ba tab: **Dịch · Trực tiếp · Thuật ngữ**. Thanh trên có hai biểu tượng góc phải: **Lịch sử** (đồng hồ) và **Cài đặt** (bánh răng); Thống kê mở từ Cài đặt. Mockup và token màu ở `design/`.

| Màn hình                    | Tính năng              | Thiết kế                         |
| --------------------------- | ---------------------- | -------------------------------- |
| Dịch                        | F-01, F-02, F-03, F-05 | `design/screens/Translate.html`  |
| Dịch ảnh (mở từ màn Dịch)   | F-20                   | `design/screens/Image.html`      |
| Trực tiếp                   | F-09 … F-15, F-19      | `design/screens/Live.html`       |
| Thuật ngữ                   | F-04                   | `design/screens/Glossary.html`   |
| Lịch sử (bản dịch, phiên)   | F-08, F-16             | theo token chung, như Thuật ngữ  |
| Cài đặt, Thống kê           | F-17 … F-20            | theo token chung                 |
| Cửa sổ nổi khi bôi đen      | F-06                   | thẻ kết quả của màn Dịch         |
| Hướng dẫn khi chưa có key   | F-17                   | theo token chung                 |

Nguyên tắc: phụ đề đọc được từ 50 cm; luôn hiện nguồn dịch; nút chạm tối thiểu 48dp; lỗi mạng hiện thanh mỏng, không chặn màn hình; chế độ tối theo hệ thống.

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

Tính năng theo mốc: M1 = F-01…F-05, F-17 · M2 = F-06, F-07, F-08, F-18 · M3 = F-09…F-13 · M4 = F-14, F-15, F-16, F-19 · M5 = F-20.

## 6. Thứ tự ticket gợi ý (T-01 … T-29)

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

## 7. Quy trình phát hành

- `dev` là nhánh tích hợp; `main` chỉ người merge khi chốt một milestone.
- APK debug từ `dev` chỉ được build khi người dùng yêu cầu (workflow Debug APK, chạy tay hoặc bằng `scripts/download-latest-apk.ps1`) để cài thử.
- Cuối mỗi milestone: người gắn tag `v0.x.0` trên `main`, build APK ký bằng keystore cá nhân, đăng lên GitHub Releases.
- Thử thật: video họp tiếng Anh phát từ laptop, điện thoại cách 50 cm; ghi lỗi vào GitHub Issues bằng mẫu Bug.
