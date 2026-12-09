# DevCaption – AI Software Factory

Cập nhật: 09/12/2026 · Trạng thái: **đã dựng, chưa chạy lần đầu**. Factory được dựng theo mô hình đã chạy thật ở dự án MoneyMates, chỉnh cho một app Android Kotlin duy nhất với 3 Dev fullstack. Hướng dẫn cài đặt và vận hành cho người nằm ở `docs/factory-setup.md`; quy tắc cho agent nằm ở `CLAUDE.md`.

## Ý tưởng

Dự án được làm như một dây chuyền: con người chỉ chuẩn bị đầu vào (`docs/`, `tests/golden/`), còn 4 loại AI agent — **BA, Tech Lead, Dev, Tester** — tự tạo ticket, code, review, merge và test trên GitHub. Mỗi role là một agent với prompt riêng (`.claude/agents/`) và các skill dùng chung (`.claude/skills/`).

- Tất cả agent chạy bằng **Claude Code GitHub Actions** dưới **một danh tính GitHub** (app Claude chính thức), xác thực bằng **gói Claude Pro** của chủ repo.
- **Agent chỉ đọc, viết code và ghi kết quả vào `.factory/result.json`. Việc đổi label, đặt commit status, merge và đóng ticket do các script của workflow làm** (`scripts/factory/`), theo quy tắc cố định, nên agent không thể tự đổi trạng thái sai. Mỗi script xong việc thì **chủ động gọi workflow của bước tiếp theo** (`workflow_dispatch`), vì GitHub không kích hoạt workflow từ thao tác dùng `GITHUB_TOKEN`.
- Có **3 agent Dev chạy song song: `dev-1`, `dev-2`, `dev-3`, cả ba đều fullstack** (Compose UI, logic, Room, client mạng, service, hạ tầng). Tech Lead giao ticket cho Dev ngay khi ticket đủ điều kiện, không đợi Dev rảnh; mỗi Dev có một hàng đợi và tự nhận ticket kế tiếp khi xong ticket trước. Mỗi Dev làm một ticket tại một thời điểm; PR nào xong trước thì merge trước; PR bị conflict thì Dev đó tự rebase.
- **Mô hình:** BA và bước lên plan của Dev dùng **Opus**; bước code của Dev, Tech Lead và Tester dùng **Sonnet** để tiết kiệm hạn mức. Đổi trong `.github/factory.env`.

## Hai cấp ticket

BA chỉ viết **ticket tính năng theo góc nhìn người dùng** (thường một mã F-xx là một ticket), không chia kỹ thuật và không gắn `area:*`. **Tech Lead chia từng ticket tính năng thành sub-ticket** khi triage.

| Cấp                  | Ai tạo    | Nội dung                                                                                             | Ai làm                                                                                         |
| -------------------- | --------- | ---------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| **Ticket tính năng** | BA        | Người dùng làm được gì; tiêu chí chấp nhận từ đầu đến cuối; không có chi tiết kỹ thuật               | Không ai code trực tiếp. Sau triage nó thành **ticket cha** (`type:epic`, không status, không giao) |
| **Sub-ticket**       | Tech Lead | Một PR công việc kỹ thuật, gắn khu vực code `area:ui` / `area:core` / `area:infra` (hoặc ui + core), có `Parent: #N` và `Depends on #N` | Bất kỳ Dev nào (xếp vào hàng đợi của Dev đó) |

Khu vực (`area:*`) **không quyết định ai làm** (cả 3 Dev đều fullstack). Nó dùng để định cỡ ticket và để Tech Lead xếp các ticket sửa cùng một module vào cùng một Dev.

Tech Lead bảo đảm các sub-ticket **cùng nhau phủ hết** tiêu chí chấp nhận của ticket cha và sắp thứ tự phụ thuộc (nền tảng → interface và schema → màn hình). Khi **mọi sub-ticket đã đóng**, **BA kiểm tra ticket cha từ đầu đến cuối** rồi mới đóng (đổi sang Tester bằng `BA_VERIFIES_FEATURES=false`).

### Interface trước để làm song song

Thay cho kiểu "FE dùng mock, BE làm endpoint" của dự án có backend, DevCaption chia theo **interface Kotlin**:

| Ticket             | Khu vực     | Phụ thuộc        | Nội dung                                                                                   |
| ------------------ | ----------- | ---------------- | ------------------------------------------------------------------------------------------ |
| **Interface**      | `area:core` | nền tảng         | Interface (ví dụ `TranslateEngine`, `SpeechEngine`, `GlossaryRepository`) + bản giả `Fake…` |
| **Màn hình**       | `area:ui`   | chỉ ticket interface | Compose + ViewModel chạy trên bản giả                                                  |
| **Cài đặt thật**   | `area:core` | chỉ ticket interface | Lớp thật (OpenRouter, Deepgram, Room…) + test với MockWebServer / Room in-memory       |
| **Nối dây** (nếu cần) | ui + core | cả hai           | Đổi DI từ bản giả sang bản thật khi việc đó nhiều hơn một dòng; kiểm tra bản giả khớp bản thật |

Hai ticket giữa chạy song song trên hai Dev khác nhau. Tính năng nhỏ thì gộp thành một sub-ticket ui + core.

## Vai trò từng agent

| Agent                                | Kích hoạt khi                                                                                                                     | Việc làm                                                                                                                                                                  | Kết quả                                                         |
| ------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------- |
| **BA** (Opus)                        | Push thay đổi yêu cầu trong `docs/` (không tính `factory-setup.md`, `ai-software-factory.md`, `design/`), hoặc chạy tay. Kiểm tra tính năng: sau khi Tester xử lý xong các sub-ticket | Đọc plan, so với issue đã có (kể cả đã đóng), tạo ticket tính năng còn thiếu theo thứ tự milestone; tối đa `MAX_BA_ISSUES_PER_RUN` ticket mỗi lần và tự chạy tiếp; kiểm tra ticket cha từ đầu đến cuối | Issue `status:triage` + `type:feature` + `priority:*`; đóng ticket cha khi đạt |
| **Tech Lead – Triage** (Sonnet)      | Có issue `status:triage` (từ BA hoặc bug từ Tester)                                                                               | Theo lô tối đa `MAX_TRIAGE_PER_RUN`; chia sub-ticket theo khu vực code, interface trước, gắn phụ thuộc, loại, ưu tiên                                                     | Sub-ticket `status:ready`; ticket tính năng thành ticket cha    |
| **Tech Lead – Phân công** (Sonnet)   | Liên tục: ngay khi có ticket mới `ready`, khi merge mở khoá ticket phụ thuộc, và quét dự phòng mỗi 30 phút                                                        | Giao **mọi** ticket đã đủ phụ thuộc cho một Dev (cân bằng hàng đợi; ticket cùng module về cùng một Dev), không đợi Dev rảnh                                                                     | `agent:dev-1` / `dev-2` / `dev-3` (ticket vào hàng đợi, vẫn `status:ready`)        |
| **Dev 1 / 2 / 3** (plan Opus, code Sonnet) | Được giao ticket, Tech Lead yêu cầu sửa, CI đỏ, hoặc PR bị conflict                                                          | Lên plan (comment trên ticket), tạo nhánh `feat/<số>-<slug>`, code + test, mở PR vào `dev`; sửa theo góp ý; rebase khi conflict                                         | PR + `status:review`                                            |
| **Tech Lead – Review** (Sonnet)      | CI chạy xong trên PR                                                                                                              | CI đỏ thì trả về Dev. CI xanh thì review theo từng tiêu chí và quy tắc repo; ổn thì check xanh và **squash merge ngay**                                                   | Merge vào `dev`, `status:testing`                               |
| **Tester** (Sonnet)                  | Có merge mới vào `dev`                                                                                                            | Workflow chạy toàn bộ test; Tester đối chiếu từng tiêu chí của sub-ticket với code và kết quả test; lỗi thì tạo bug                                                       | Đóng sub-ticket hoặc tạo bug `status:triage`                    |

## Flow một tính năng

```mermaid
flowchart TD
    D["Push docs/ hoặc chạy tay"] --> BA["BA: ticket tính năng<br/>status:triage, chưa có area"]
    BA --> TL1["Tech Lead triage: chia sub-ticket ui / core / infra<br/>interface trước, có Parent và Depends on"]
    TL1 -->|"sub-ticket status:ready"| TL2["Tech Lead phân công<br/>cho Dev 1/2/3 ngay lập tức<br/>(+ quét dự phòng mỗi 30 phút)"]
    TL1 -->|"ticket gốc"| PAR["Ticket cha type:epic<br/>không giao cho Dev"]
    TL2 --> DEV["Dev: plan (Opus) + code (Sonnet) + test<br/>mở PR vào dev, status:review"]
    DEV --> CI["CI: spotless, lint, unit, golden, build, ci-gate"]
    CI -->|"CI đỏ"| DEV
    CI -->|"CI xanh"| TL3{"Tech Lead review"}
    TL3 -->|"cần sửa"| DEV
    TL3 -->|"conflict với dev"| RB["Dev rebase lên dev mới nhất"] --> CI
    TL3 -->|"ổn"| M["Squash merge vào dev<br/>status:testing"]
    M -.->|"mở khoá ticket phụ thuộc"| TL2
    M --> T{"Tester test trên dev<br/>(+ E2E Maestro trên emulator)"}
    T -->|"đạt"| DONE["Đóng sub-ticket<br/>status:done"]
    T -->|"lỗi"| BUG["Tạo bug<br/>status:triage"] --> TL1
    T -->|"cần điện thoại thật"| HUM["test:real-device + needs-human"]
    DONE --> ALL{"Mọi sub-ticket<br/>của ticket cha đã đóng?"}
    ALL -->|"rồi"| TP["BA kiểm tra ticket cha<br/>từ đầu đến cuối"] --> PD["Đóng ticket cha"]
    ALL -->|"chưa"| TL2
```

## Label – "máy trạng thái"

| Label                                         | Ý nghĩa                                                                       |
| --------------------------------------------- | ----------------------------------------------------------------------------- |
| `status:triage`                               | Ticket mới, chờ Tech Lead kiểm tra                                            |
| `status:ready`                                | Đã duyệt. Chưa có `agent:*` là chờ phân công; có `agent:*` là đang trong hàng đợi của Dev đó |
| `agent:dev-1` / `agent:dev-2` / `agent:dev-3` | Đã giao cho Dev tương ứng (cả ba đều fullstack)                               |
| `status:in-progress`                          | Dev đang làm                                                                  |
| `status:review`                               | Có PR, chờ Tech Lead review                                                   |
| `status:changes-requested`                    | Tech Lead (hoặc CI đỏ) yêu cầu sửa                                            |
| `status:needs-rebase`                         | PR bị conflict với `dev`, chờ Dev rebase                                      |
| `status:testing`                              | Đã merge vào `dev`, chờ Tester                                                |
| `status:done`                                 | Đã test xong, đóng                                                            |
| `needs-human`                                 | Agent bị kẹt, mọi workflow bỏ qua ticket này chờ người xử lý                  |
| `test:real-device`                            | Cần kiểm tra trên điện thoại thật (đi kèm `needs-human`)                      |
| `type:feature` / `type:bug` / `type:chore`    | Loại ticket                                                                   |
| `type:epic`                                   | Ticket cha đã được chia sub-ticket; không giao cho Dev                        |
| `priority:p0`…`p3`                            | Ưu tiên (p0 cao nhất)                                                         |
| `area:ui` / `area:core` / `area:infra`        | Khu vực code, **do Tech Lead gắn**; không giới hạn Dev nào được làm           |

Mỗi ticket chỉ có một label `status:*` tại một thời điểm. Ticket cha không có label status.

## Tech Lead duyệt PR thế nào

GitHub không cho cùng một danh tính vừa mở PR vừa bấm "Approve", nên Tech Lead duyệt bằng **commit status** `tech-lead-review`: **đỏ** kèm comment góp ý, hoặc **xanh** rồi squash merge ngay (commit merge là tiêu đề PR cộng `Refs #N`). Ruleset trên `dev` (trong `.github/rulesets/`) chỉ cho merge khi **`ci-gate` và `tech-lead-review` xanh**; với repo private cần gói GitHub Pro.

## 3 Dev fullstack chạy song song

- Tech Lead đọc ticket và **giao liên tục**, không đợi Dev nào rảnh: mọi ticket đã đủ phụ thuộc được gắn `agent:dev-N` ngay. Một Dev có thể giữ **nhiều ticket cùng lúc**; các ticket chưa làm nằm trong hàng đợi của Dev đó (`status:ready` + `agent:dev-N`). Phân công chỉ gọi Claude khi có ticket đủ điều kiện chưa giao.
- Mỗi Dev vẫn **làm một ticket tại một thời điểm**. **Khi xong một ticket (PR đã mở, ticket chuyển sang chờ review), Dev tự nhận ticket kế tiếp trong hàng đợi của mình**, không đợi PR được merge hay đợi Tech Lead giao lại. Quét dự phòng mỗi 30 phút khởi động lại Dev nào đang rảnh mà hàng đợi còn ticket.
- Thứ tự trong hàng đợi: ưu tiên cao trước, bug trước tính năng cùng mức, rồi ticket cũ trước.
- Tech Lead cân bằng hàng đợi giữa ba Dev, và giao các ticket **đụng cùng module** (cùng bảng Room hoặc migration, cùng màn hình, cùng engine/client) cho **cùng một Dev** để chúng chạy tuần tự, không xung đột.
- Ticket có phụ thuộc chỉ được giao khi các ticket nó cần đã merge vào `dev`.
- Giảm số Dev chạy song song bằng `MAX_PARALLEL_DEVS` (thứ tự bật theo `DEV_ROLES_PRIORITY`).

**Merge và conflict:** PR nào xanh trước thì merge trước. Mỗi lần merge vào `dev`, workflow kiểm tra các PR đang mở; PR bị conflict được gắn `status:needs-rebase` và gọi đúng Dev của PR đó. Dev rebase lên `dev` mới nhất, chạy lại test, push `--force-with-lease` trên nhánh của mình. Quá số lần cho phép thì `needs-human`.

## Tester test thế nào

Tester chạy trên **GitHub Actions**, nên máy người không cần Android Studio hay máy ảo.

| Mức test       | Cần máy ảo?                       | Phạm vi                                                                                              |
| -------------- | --------------------------------- | ---------------------------------------------------------------------------------------------------- |
| Unit test (JVM) | Không                            | Giữ đoạn kỹ thuật, prompt, thuật ngữ, RateLimiter, đếm ngày UTC, fallback, hàng đợi phụ đề, client OpenRouter/Deepgram với MockWebServer, ViewModel |
| Golden test    | Không                             | Ca chuẩn trong `tests/golden/` (người sở hữu, agent không được sửa)                                  |
| Room           | Không (Robolectric)               | DAO, tìm kiếm FTS không dấu, migration                                                               |
| E2E            | Có – **Android emulator trong CI** | Dịch giữ code, thuật ngữ, nhãn offline, lịch sử, phiên nghe trực tiếp giả lập, Share, bôi đen        |

- **Cách làm việc:** workflow chạy test và E2E; Tester (Claude) **đọc và đối chiếu**, không tự chạy lại, không tự viết test. Test lỗi ngay trên `dev` thì workflow tự mở bug hồi quy p0.
- **Bản build E2E** (`-Pe2e=true`): Deepgram, OpenRouter, ML Kit được thay bằng bản giả đọc dữ liệu mẫu trong `assets/e2e/`, không cần mạng, mic hay API key.
- **Chỉ test được trên điện thoại thật:** mic thu âm từ loa laptop, chất lượng thật của Deepgram/OpenRouter, mục "DevCaption" trong menu bôi đen của app khác, chạy nền 60 phút, pin. Tester gắn `test:real-device` + `needs-human`; người kiểm tra bằng APK hằng đêm.

## Nhánh

- `dev`: nhánh tích hợp, mọi PR của Dev vào đây, Tester chỉ test ở đây.
- `main`: nhánh phát hành, **chỉ người cập nhật** khi chốt milestone.
- Nhánh làm việc: `feat/<số issue>-<slug>`, `fix/<số issue>-<slug>`.

## Con người làm gì

**Setup một lần** (chi tiết trong `docs/factory-setup.md`): tạo nhánh `dev`, cài Claude GitHub App, lưu secret `CLAUDE_CODE_OAUTH_TOKEN`, chạy `scripts/setup-labels.sh`, bật ruleset, đặt `FACTORY_ENABLED=true`, chạy workflow BA lần đầu.

**Việc ở M0 (không giao agent):** tạo tài khoản Deepgram và OpenRouter, đo Deepgram qua mic, chạy bộ 30 câu qua các model free, thử ML Kit; ghi kết quả vào `docs/` và bổ sung ca vào `tests/golden/`.

**Hằng ngày:**

- Đọc báo cáo hằng ngày lúc 8h sáng: một scheduled task của Claude trên máy bạn đọc GitHub và gửi báo cáo (xong gì trong 24 giờ qua, kẹt gì, đang làm gì, lượt chạy và lỗi), không tạo issue. Hoặc lọc issue theo label.
- Xử lý hàng `needs-human`: review quá số vòng, CI đỏ mãi, spec mơ hồ, việc cần sửa `.github/workflows/`, việc chỉ kiểm tra được trên điện thoại.
- Cài APK hằng đêm (`scripts/download-latest-apk.ps1`), dùng thử, ghi lỗi bằng mẫu Bug.
- Đổi yêu cầu: sửa `docs/` rồi push, BA tự tạo/cập nhật ticket.
- Phát hành: merge `dev` → `main`, gắn tag, build APK ký bằng keystore cá nhân, đăng GitHub Releases.
- Dừng khẩn cấp: đặt `FACTORY_ENABLED=false`.

## Rào chắn

- **Mỗi Dev một ticket tại một thời điểm**; tối đa 3 Dev song song.
- **Giới hạn trong `.github/factory.env`**: vòng review (3), lần sửa CI (3), lần rebase (3), lần agent lỗi liên tiếp (2), ticket BA mỗi lần, ticket triage mỗi lượt, số Dev song song, số lượt chạy mỗi Dev mỗi ngày, số turn và mô hình từng agent. Vượt thì `needs-human`.
- **Golden test cố định** (`tests/golden/`): giữ đoạn kỹ thuật, thuật ngữ, prompt, giới hạn 18/phút, ngày UTC, gộp câu 3 giây, fallback. Agent không được sửa.
- **Không secret trong repo**: API key người dùng nhập trong app và nằm trong Android Keystore; secret của factory chỉ ở GitHub secrets. Hook chặn agent đọc/ghi `.env`, keystore, `keystore.properties`.
- **Hook bảo vệ** (`.claude/settings.json`): agent không được sửa `docs/`, `tests/golden/` (người dùng Claude ở máy mình có thể tạm mở bằng `FACTORY_HUMAN_OVERRIDE=1` trong `.claude/settings.local.json`; CI luôn bỏ qua biến này); trong CI không được sửa `.github/`, `.claude/`; không push thẳng vào `dev`/`main`; agent trong CI không tự merge hay đổi label trạng thái.
- **Không để lại dấu AI**: commit không có `Co-Authored-By`, PR không có "Generated with Claude Code". Hook và CI cùng kiểm tra.
- **Định dạng code**: Spotless + ktfmt cho Kotlin, Prettier cho file factory.

## Dùng gói Claude Pro: hết limit thì dừng, reset thì chạy tiếp

- Agent dùng `CLAUDE_CODE_OAUTH_TOKEN` của gói Pro, không phát sinh phí API; hạn mức **dùng chung** với claude.ai và Claude Code trên máy.
- **Hết hạn mức:** lần chạy kết thúc "tạm dừng", ticket giữ nguyên trạng thái, không tính là thất bại.
- **Hạn mức reset:** lượt quét 30 phút (bước "resume") kích hoạt lại đúng agent cho việc đang dở.
- 3 Dev song song chạm hạn mức nhanh hơn; factory chạy theo đợt. Muốn chậm và đều hơn thì giảm `MAX_PARALLEL_DEVS`.

## Chi phí

Agent dùng hạn mức gói Claude Pro. Ngoài ra tốn phút GitHub Actions: build Gradle và E2E trên emulator tốn nhất (repo public thì miễn phí). Một ticket thường qua 4–6 lần chạy (Dev, review, sửa, review lại, test).

## Quyết định đã chốt

- [x] 3 Dev đều fullstack (`dev-1`, `dev-2`, `dev-3`); ticket được giao liên tục vào hàng đợi từng Dev, Dev xong ticket nào tự nhận ticket kế tiếp.
- [x] Khu vực code `area:ui` / `area:core` / `area:infra`, chỉ để định cỡ và tránh trùng module.
- [x] Chia việc theo interface + bản giả để UI và lõi làm song song.
- [x] Test: unit + golden + Room + E2E Maestro trên emulator; mọi dịch vụ ngoài đều giả lập trong CI.
- [x] Ticket, PR, commit viết bằng tiếng Anh; chuỗi giao diện tiếng Việt.
- [x] BA kiểm tra ticket cha từ đầu đến cuối.
- [x] Phát hành `dev` → `main` và APK ký: người tự làm.
- [ ] Ruleset cho `dev`/`main`: cần GitHub Pro nếu repo private.
