# StudySpace V4 — Personal Study Manager

StudySpace là ứng dụng quản lý học tập cá nhân chạy trên máy tính, xây dựng bằng **Java Swing**, dùng **SQLite** để lưu dữ liệu và **FlatLaf** để làm giao diện. Ứng dụng do **Phùng Bá Tâm** sáng lập và phát triển, với mục tiêu mang đến một không gian học tập gọn nhẹ, riêng tư và dễ dùng.

StudySpace không yêu cầu tài khoản, không đồng bộ đám mây và không gửi dữ liệu đi đâu khác. Mọi dữ liệu đều nằm trong thư mục người dùng trên chính máy bạn.

Phiên bản hiện tại được đọc từ `version.properties` do Maven tạo ra (hiện là **V4.0.3**) và hiển thị đồng nhất ở tiêu đề, Settings và JSON export. Dữ liệu và schema SQLite không đổi, nên có thể nâng cấp trực tiếp từ V1.1.0. Ứng dụng đã hỗ trợ tự kiểm tra và tự cập nhật từ GitHub Releases.

---

## Mục lục

1. [Giới thiệu nhanh](#1-giới-thiệu-nhanh)
2. [Tính năng chính](#2-tính-năng-chính)
3. [Yêu cầu, cài đặt và chạy](#3-yêu-cầu-cài-đặt-và-chạy)
4. [Làm quen giao diện](#4-làm-quen-giao-diện)
5. [Trang Home](#5-trang-home)
6. [Trang Calendar](#6-trang-calendar)
7. [Trang Study Manager](#7-trang-study-manager)
   1. [Tab Tags](#75-tab-tags)
   2. [Trang Focus](#76-trang-focus)
   3. [Trang Insights](#77-trang-insights)
8. [Trang Music](#8-trang-music)
9. [Các form và thao tác chung](#9-các-form-và-thao-tác-chung)
10. [Trang Settings](#10-trang-settings)
11. [Dữ liệu, sao lưu và khôi phục](#11-dữ-liệu-sao-lưu-và-khôi-phục)
12. [Phím tắt và thao tác nhanh](#12-phím-tắt-và-thao-tác-nhanh)
13. [Quy trình sử dụng phổ biến](#13-quy-trình-sử-dụng-phổ-biến)
14. [Giới hạn cần biết](#14-giới-hạn-cần-biết)
15. [Xử lý sự cố thường gặp](#15-xử-lý-sự-cố-thường-gặp)
16. [Thông tin cho nhà phát triển](#16-thông-tin-cho-nhà-phát-triển)

---

## 1. Giới thiệu nhanh

StudySpace giúp bạn gom toàn bộ hoạt động học tập vào một nơi:

- Lịch học và các buổi ôn tập, có lặp lại theo ngày/tuần/tháng/tùy chọn.
- Công việc, môn học, mục tiêu và tiến độ hoàn thành.
- Thư viện tài liệu với cây thư mục, tìm kiếm, lọc và kiểm tra link.
- Bảng điều khiển tổng quan theo ngày.
- Bộ đếm Pomodoro Focus / Short break / Long break, ghi thẳng thời gian học.
- Stopwatch và countdown riêng ở dạng `00:00:00`, có lap và lưu phiên focus.
- Tags dùng chung cho công việc và tài liệu, kèm thống kê theo tag và drill-down sang Tasks/Library.
- Thống kê nâng cao theo ngày, môn học và tag, kèm bản đồ nhiệt 52 tuần.
- Nhắc hạn công việc, có báo trong ứng dụng, snooze và dismiss.
- Lịch sử phiên focus có lọc, tìm kiếm, xuất CSV và xóa từng phiên.
- Xuất thống kê Insights thành file CSV.
- Lịch sử cập nhật gần đây.
- Quick Find (`Ctrl+K`) tìm nhanh môn học, công việc, lịch, mục tiêu, tag và tài liệu.
- Phím tắt `Ctrl+1`–`Ctrl+7` chuyển giữa bảy trang chính; `Ctrl+L` khóa cửa sổ ngay.
- Khóa ứng dụng bằng PIN 4–16 chữ số, lưu dưới dạng hash PBKDF2 có salt.
- Hợp nhất môn học theo transaction, chuyển toàn bộ dữ liệu liên quan sang môn đích.
- Sao lưu/khôi phục/xóa/xác minh bản sao lưu ngay trong phần mềm, có auto-backup khi thoát.
- Giao diện sáng/tối, lưu lại giữa các lần mở.
- V3: palette lệnh `Ctrl+K` vừa tìm dữ liệu vừa chạy hành động như thêm task, đổi theme, export JSON.
- V3: tùy chỉnh accent color, density và cỡ chữ; giao diện áp dụng ngay.
- V3: Focus mode trên Home, preset Pomodoro, đồng bộ tiến độ goal từ task và Focus score trong Insights.
- V3: xuất toàn bộ workspace thành JSON từ Settings → Storage; kèm đường kẻ giờ hiện tại trong Calendar day view.
- V4: trang Music với thư viện nhạc nội bộ, phát WAV/AIFF/AU bằng Java Sound và MP3/M4A/AAC/OGG/FLAC/WMA bằng ffmpeg ngay trong ứng dụng.
- V4: bảy focus sound tự tạo, sleep timer, shuffle/repeat, volume và tự bật âm thanh khi bắt đầu Pomodoro.
- V4: đổi ngôn ngữ Vietnamese/English ngay trong Settings và icon dự phòng khi file SVG bị thiếu/hỏng.
- V4: tab YouTube trong trang Music để tìm nhạc và xem/phát video trực tiếp trong ứng dụng với giao diện chill, không cần thêm file địa phương.
- V4: làm mới hệ thống thị giác với hero gradient, card bo góc, icon tile, hiệu ứng hover và dial Pomodoro; đồng nhất ở cả chế độ sáng và tối.

Khi chạy lần đầu, ứng dụng tự tạo những thư mục và tệp cần thiết. Bạn chỉ cần bắt đầu tạo môn học, lịch hoặc công việc.

---

## 2. Tính năng chính

### 2.1 Trang Home

- Chào theo buổi sáng/chiều/tối và hiển thị tên người dùng.
- Ngày tháng theo tiếng Việt.
- Tóm tắt nhanh: số buổi học, số công việc đang mở, thời gian đã học hôm nay.
- Năm thẻ thống kê: thời gian học, số buổi hôm nay, việc đã xong, việc đang mở, tỷ lệ hoàn thành.
- Thêm công việc và mục tiêu ngay trên Home qua **Quick add** và **Add goal**.
- Today's schedule: các buổi học hôm nay xếp ngang theo thứ tự ưu tiên, tự xuống dòng khi hết chỗ.
- Today's tasks: công việc hôm nay, có thể tick hoàn thành ngay.
- Upcoming deadlines: các việc đến hạn trong 7 ngày tới, tối đa 6 mục.
- Recent updates: thu gọn mặc định, chỉ hiện số lượng; bấm **Show history** để mở tối đa 4 dòng gần nhất, xóa từng dòng hoặc xóa toàn bộ.
- Nút **Focus mode** thu gọn Home còn overview và Today's tasks; trạng thái được lưu giữa các lần mở.

### 2.2 Trang Calendar

- Ba chế độ xem: Day view, Week view, Month view.
- Điều hướng Previous / Today / Next.
- Thêm lịch trực tiếp từ ngày đang chọn.
- Xem lịch theo khung giờ 07:00–22:00 ở chế độ ngày.
- Lịch lặp lại và xử lý từng buổi riêng lẻ: đổi status, ghi chú riêng hoặc reset về trạng thái tự động.
- Mở chi tiết buổi học bằng cách click vào sự kiện.

### 2.3 Trang Study Manager

Gồm năm tab:

- **Subjects**: quản lý môn học, màu sắc, thống kê công việc và thời gian học; có thể hợp nhất môn học.
- **Tasks**: quản lý công việc với bộ lọc theo môn, trạng thái, ưu tiên, hạn và tag; công việc có thể lặp ngày/tuần/tháng/tùy chọn.
- **Goals**: quản lý mục tiêu, tiến độ 0–100%, liên kết công việc.
- **Resource Library**: quản lý thư mục và tài liệu, có tag và bộ lọc tag.
- **Tags**: tạo, đổi tên, đổi màu và xóa tag; xem số công việc/tài liệu, thời gian học và mở danh sách đã lọc theo tag.

### 2.4 Trang Focus

- Pomodoro với ba chế độ: Focus, Short break, Long break.
- Stopwatch riêng: Start/Pause/Resume, Lap với Split/Total, Reset và Save focus nếu phiên ≥ 60 giây.
- Countdown riêng: đặt số phút, chạy dạng `00:00:00`, Pause/Resume, Reset và tự lưu phiên focus khi về 0.
- Mục tiêu focus mỗi ngày hiển thị kèm thanh tiến trình phần trăm ngay trên trang Focus.
- Chọn môn học hoặc công việc để gắn phiên học.
- Đếm ngược, tạm dừng/tiếp tục, reset và hoàn thành ngay.
- Tự động đổi sang Long break sau số phiên Focus cấu hình được.
- Ghi chú phiên; phiên Focus được cộng vào thời gian học và thống kê.
- Lịch sử 200 phiên gần nhất: lọc theo chế độ, tìm theo môn/công việc/ghi chú, xuất CSV hoặc xóa phiên đã chọn.

### 2.5 Trang Insights

- Chọn khoảng 7 / 14 / 30 / 90 ngày.
- Biểu đồ thời gian học mỗi ngày, tổng thời gian, số buổi, trung bình, streak và việc hoàn thành.
- Bản đồ nhiệt 52 tuần thể hiện mức độ học tập theo từng ngày, có tooltip chi tiết.
- Bảng thống kê theo môn học: thời gian, buổi học, việc, tỷ lệ hoàn thành.
- Bảng thống kê theo tag: số công việc, số tài liệu và phút focus.
- Nút **Export CSV**: gom summary, daily, subjects, tags và reminders vào `~/.studyspace/exports/insights-<timestamp>.csv`.
- Danh sách reminder, có snooze 15 phút hoặc dismiss.

### 2.6 Trang Music

- Quét thư mục nhạc, phát WAV/AIFF/AU, MP3/M4A/OGG/FLAC và các định dạng ffmpeg hỗ trợ ngay trong ứng dụng.
- Play/Pause/Stop, Previous/Next, seek, volume, shuffle và repeat OFF/ALL/ONE.
- Bảy focus sound tạo trực tiếp bằng PCM: mưa, sóng biển, gió, lửa, quán cà phê, white noise và brown noise.
- Sleep timer 15–90 phút và tùy chọn tự bật focus sound khi bắt đầu phiên Pomodoro.
- Tab **YouTube** tìm video theo từ khóa và phát audio của kết quả ngay trong ứng dụng.

### 2.7 Settings

Gồm sáu tab:

- **Appearance**: sáng/tối, accent color, density và cỡ chữ; áp dụng ngay.
- **General**: tên người dùng, ngôn ngữ, định dạng ngày, trang mở đầu, focus sound và tự bật âm thanh với Pomodoro.
- **Storage**: đường dẫn dữ liệu, trạng thái lưu trữ, kiểm tra tài liệu bị thiếu.
- **Backup & Restore**: tạo, xác minh, khôi phục, xóa bản sao lưu; bật auto-backup khi thoát và giới hạn số bản lưu giữ.
- **Security**: bật/đổi/tắt PIN, xem số vòng PBKDF2 và khóa cửa sổ ngay.
- **About**: giới thiệu, điều khoản sử dụng, thông tin người sáng lập **Phùng Bá Tâm** và thẻ **Updates** xem phiên bản/build, bật/tắt auto-check, chọn kênh Stable/Beta và cập nhật ngay. Khi có bản mới, một popup hiện trong ứng dụng với ghi chú release, kích thước, tiến trình tải và nút cài đặt; **Remind me later** ghi nhớ phiên bản đã tạm hoãn.

---

## 3. Yêu cầu, cài đặt và chạy

### 3.1 Yêu cầu

| Mục | Yêu cầu |
| --- | --- |
| JDK để build | JDK 25 trở lên, bắt buộc để dùng `jpackage` |
| Java để chạy fat jar | Java 8 trở lên (source đã tương thích Java 8); khuyến nghị Java 25 |
| Java khi dùng installer | Do installer bundle runtime, không cần cài Java riêng |
| Maven | Maven 3.9+ khi build từ source |
| Hệ điều hành | Bất kỳ nền tảng nào có Java; cập nhật tại chỗ hiện hỗ trợ Windows installer |

### 3.2 Build và chạy từ source

Từ thư mục gốc của dự án:

```bat
mvn clean package
java -jar target\study-manager.jar
```

Kết quả là `target\study-manager.jar` (fat jar gồm FlatLaf, FlatLaf Extras, Jsvg và SQLite JDBC, **chưa gồm JVM**) và `target\study-manager-updater.jar` (helper cập nhật độc lập). Fat jar chạy được với Java 8 trở lên. Metadata build nằm trong `target\classes\version.properties`.

Trong lúc phát triển cũng có thể chạy trực tiếp:

```bat
mvn exec:java
```

### 3.3 Chạy bằng `run.bat` trên Windows

```bat
run.bat
```

`run.bat` sẽ:

- Dùng `%JAVA_HOME%\bin\java.exe` nếu bạn đã đặt `JAVA_HOME`.
- Nếu không có `JAVA_HOME`, dùng `java.exe` trong PATH.
- Tự chạy `mvn -B -DskipTests package` trước khi chạy để dùng mã mới nhất.
- Nếu không tìm thấy Maven nhưng đã có `target\study-manager.jar`, chạy jar hiện có.
- Chuyển tiếp mọi tham số bạn truyền vào `run.bat` cho `java -jar`.
- Giữ nguyên mã thoát của ứng dụng.
- Báo lỗi rõ ràng nếu thiếu Java, thiếu Maven và chưa có jar, hoặc build thất bại.

### 3.4 Đóng gói thành `.exe` và gói cập nhật

Chỉ cần chạy một script; phiên bản không còn phải sửa tay ở nhiều nơi:

```bat
build-installer.bat
```

Script sẽ build Maven với metadata build, đọc phiên bản từ `target\classes\version.properties`, dùng `jpackage` tạo app image có runtime, rồi Inno Setup tạo installer cài theo từng người dùng vào `%LOCALAPPDATA%\StudySpace`. Kết quả trong `dist\`:

```text
StudySpace-Setup.exe      installer cố định cho mỗi release
StudySpace-Update.zip     gói tự cập nhật, KHÔNG chứa runtime/updater/dữ liệu người dùng
latest.json               manifest kèm SHA-256 và kích thước của file zip
```

Biến môi trường tùy chọn: `STUDYSPACE_JDK`, `JAVA_HOME`, `APP_BUILD_NUMBER`, `APP_BUILD_CHANNEL`, `APP_GIT_COMMIT`, `STUDYSPACE_VERSION` (dùng để kiểm tra tag CI khớp phiên bản build).

### 3.5 Cập nhật tự động

- Ứng dụng gọi GitHub Releases API (`/releases/latest` cho Stable, `/releases` cho Beta) tối đa sau mỗi 6 giờ hoặc khi bấm **Check for updates**.
- Release nên đính kèm `latest.json`; file này cung cấp `sha256`, `size` và URL tải đáng tin cậy. Nếu thiếu manifest, ứng dụng vẫn báo có bản mới nhưng từ chối cài để tránh tải file không xác thực.
- Khi người dùng xác nhận, `StudySpace-Update.zip` được tải vào `~/.studyspace/updates/downloads`, kiểm tra SHA-256/kích thước và quét path traversal.
- Tiến trình `updater.jar` chờ app đóng, backup các file replaceable vào `%LOCALAPPDATA%\.studyspace-updater\backup`, giải nén gói mới, thay file và khởi động lại StudySpace. Nếu lỗi, backup được khôi phục tự động.
- Dữ liệu người dùng trong `~/.studyspace` (DB, settings, documents, backups, exports, music) **không bao giờ** nằm trong gói cập nhật và không bị ghi đè.
- GitHub Actions trong `.github/workflows/release.yml` tự đóng gói và publish 3 asset trên khi push tag `v*`. Tag chứa `-` được đánh dấu prerelease/beta.

---

## 4. Làm quen giao diện

### 4.1 Cửa sổ chính

- Tiêu đề cửa sổ: `StudySpace V4 — Personal Study Workspace`.
- Kích thước mặc định: 1440×900.
- Kích thước tối thiểu: 1080×680.
- Trạng thái maximize được lưu lại lần sau khi mở.
- Cửa sổ luôn được căn giữa màn hình khi khởi động.

### 4.2 Thanh điều hướng bên trái

Có bảy trang chính:

| Biểu tượng | Trang | Mục đích |
| --- | --- | --- |
| Home | Home | Tổng quan ngày hôm nay: lịch, công việc và mục tiêu |
| Calendar | Calendar | Lịch ngày/tuần/tháng |
| Study Manager | Study Manager | Môn học, công việc, mục tiêu, tài liệu |
| Focus | Focus | Pomodoro, stopwatch, countdown và phiên học gần đây |
| Insights | Insights | Thống kê nâng cao và reminder |
| Music | Music | Nhạc nội bộ, YouTube, focus sound và sleep timer |
| Settings | Settings | Cấu hình và dữ liệu |

Ở cuối thanh điều hướng có nút đổi sáng/tối. Theme được áp dụng ngay và lưu lại.

### 4.3 Thông báo

Các thao tác thành công hoặc lỗi hiển thị thông báo dạng card ở góc dưới bên phải:

- Icon tile xanh: thành công.
- Icon tile đỏ: lỗi.
- Tự ẩn sau khoảng 3,6 giây.

### 4.4 Tự làm mới dữ liệu

Khi bạn thêm/sửa/xóa dữ liệu, các trang liên quan tự cập nhật qua event bus. Ví dụ: xóa môn học sẽ làm mới Home, Study Manager và các bảng liên quan mà không cần bấm F5.

### 4.5 Quick Find

- Bấm `Ctrl+K` từ cửa sổ chính để mở hộp tìm kiếm nhanh.
- Nhập tối thiểu 2 ký tự; kết quả hiện tối đa 60 dòng.
- Tìm theo tên/mô tả/ghi chú của môn học, công việc, mục tiêu, lịch, tên tag và theo tên/đường dẫn/tag của tài liệu.
- Enter hoặc double-click để đóng hộp tìm kiếm, chuyển tới đúng trang/tab rồi mở form hoặc dialog chi tiết tương ứng.
- Escape hoặc nút Close để đóng không thao tác.
- Ngoài dữ liệu, palette còn hiện kết quả **Command** và **Navigate**: thêm task/subject/goal/schedule, bắt đầu focus, bật/tắt âm thanh, bật Focus mode, đổi dark mode, export JSON hoặc chuyển cả sang trang Music.

### 4.6 Ngôn ngữ thị giác V4

- Card dùng bo góc lớn, viền mềm, gradient nhỏ theo accent và hiệu ứng hover; bảng, tab và nút dùng chung một bộ màu cho sáng/tối.
- Home có hero chào ngày mới, thanh tiến độ dạng pill và các metric có icon tile; Recent updates vẫn thu gọn mặc định.
- Focus dùng đồng hồ tròn cho Pomodoro; Insights dùng biểu đồ có gradient/tooltip và heatmap có highlight khi di chuột; Calendar day view có dải giờ và pill giờ hiện tại.
- Music có khung nghệ thuật cho bài/video đang phát, toast có icon tile theo trạng thái; toàn bộ hiệu ứng chỉ dùng Swing/FlatLaf, không thêm dependency.

---

## 5. Trang Home

### 5.1 Phần chào và tóm tắt

- Lời chào thay đổi theo giờ: Good morning / Good afternoon / Good evening.
- Tên hiển thị lấy từ Settings → General → Username.
- Dòng tóm tắt ví dụ: `3 sessions · 5 tasks open · 1h 30m studied today`.

### 5.2 Goals

- Hiện tối đa 6 mục tiêu đã tạo, ưu tiên mục tiêu còn mở và hạn gần nhất.
- Mỗi dòng có tên môn, hạn, thanh tiến độ và badge trạng thái.
- Click vào dòng hoặc nút sửa để mở form chỉnh mục tiêu.
- Nút **Add goal** tạo mục tiêu ngay trên Home; nút **All goals** sang tab Goals của Study Manager.

### 5.3 Study overview

| Thẻ | Ý nghĩa |
| --- | --- |
| Study time | Tổng thời gian học hôm nay |
| Sessions today | Số buổi học hôm nay |
| Tasks completed | Số việc đã hoàn thành hôm nay |
| Tasks open | Số việc còn mở hôm nay |
| Completion rate | Tỷ lệ hoàn thành, có thanh tiến trình |

Tỷ lệ hoàn thành được tính từ số việc hoàn thành chia cho tổng số việc hoàn thành + đang mở trong ngày.

### 5.4 Study goals

| Mục tiêu | Nguồn giá trị | Lối tắt |
| --- | --- | --- |
| Daily focus | `focus.dailyGoalMinutes` | Focus |
| Weekly focus | `home.weeklyGoalMinutes`, mặc định gấp 7 lần mục tiêu ngày | Study Manager |
| Tasks today | `home.dailyTaskGoal`, mặc định 5 | Calendar |

Nút **Edit goals** chỉnh cả ba mục tiêu. Mỗi dòng có thanh tiến trình và lối tắt chuyển trang ngay.

### 5.5 Today's schedule

- Các buổi học hôm nay hiển thị dưới dạng thẻ ngang.
- Thứ tự: **Urgent → High → Medium → Low**, cùng ưu tiên thì theo giờ bắt đầu.
- Khi hết chiều ngang, thẻ tự động xuống hàng tiếp theo.
- Mỗi thẻ có:
  - Màu theo schedule color.
  - Tên buổi học.
  - Môn học và khung giờ.
  - Badge ưu tiên.
  - Badge trạng thái (`Upcoming`, `In progress`, `Completed`).
  - Nút **Start focus** / **Continue focus** cho mục đang hoặc sắp diễn ra; chuyển sang trang Focus với môn học tương ứng và bắt đầu phiên ngay.
  - Nút tick để đánh dấu hoàn thành/chưa hoàn thành.
- Click vào thẻ để mở chi tiết buổi học.
- Trạng thái rỗng có nút **Add schedule**.

### 5.6 Today's tasks

- Checkbox bên trái để chuyển trạng thái hoàn thành.
- Hiện môn học, hạn, badge ưu tiên và trạng thái.
- Các nút: Edit, Delete, Details.
- Nút lọc nhanh ở header: `All → Open → Done`.
- Nút **Quick add** mở form ngắn (tiêu đề, hạn, ưu tiên) mà không rời Home.
- Trạng thái rỗng theo bộ lọc có nút **Add task**.

### 5.7 Upcoming deadlines

- Các công việc đến hạn trong 7 ngày tới, tối đa 6 mục.
- Badge đếm ngược theo phút/giờ/ngày, kèm mức độ `Due now`, `Overdue`, gấp hoặc xa.
- Click vào dòng để xem chi tiết công việc.
- Nút **Add deadline** ở header và trong trạng thái rỗng mở form nhanh có hạn mặc định ngày mai.

### 5.8 Recent updates

- Card lịch sử thu gọn mặc định để Home gọn hơn; dòng tóm tắt chỉ hiện `Updates: <n>`.
- Nút **Show history / Hide history** mở hoặc ẩn danh sách; khi mở chỉ hiện tối đa 4 hoạt động gần nhất trên một dòng mỗi mục.
- Mỗi dòng gồm biểu tượng theo loại, nội dung tóm tắt và thời gian; nút thùng rác xác nhận `Remove this recent update?`.
- Nút **Clear history**: xác nhận `Delete all recent updates? This cannot be undone.`

---

## 6. Trang Calendar

### 6.1 Chế độ xem

| Nút | Chế độ | Mô tả |
| --- | --- | --- |
| Day view | Ngày | Khung giờ 07:00–22:00, cao 64px/giờ |
| Week view | Tuần | 7 cột, bắt đầu từ Thứ Hai |
| Month view | Tháng | Lưới 42 ô |

### 6.2 Điều hướng

- **Previous**: lùi 1 ngày / 1 tuần / 1 tháng tùy chế độ.
- **Today**: quay về hôm nay.
- **Next**: tiến 1 ngày / 1 tuần / 1 tháng.
- **Add schedule**: thêm lịch cho ngày đang chọn.

### 6.3 Day view

- Click vào vùng lịch trống để thêm lịch vào ngày đó.
- Sự kiện chồng nhau được xếp thành nhiều cột.
- Sự kiện ngoài khung 07:00–22:00 bị cắt để hiển thị trong khung.
- Chiều cao tối thiểu của một sự kiện là 44px.
- Khi đang xem đúng hôm nay, đường kẻ đỏ thể hiện giờ hiện tại và tự cập nhật mỗi phút.
- Click vào sự kiện để mở chi tiết.

### 6.4 Week view

- Header mỗi ngày hiện thứ, ngày và số sự kiện.
- Click vào header ngày để chuyển sang Day view của ngày đó.
- Chip sự kiện hiện giờ, tên rút gọn, ưu tiên và trạng thái.
- Tooltip hiện tiêu đề, môn, thời gian, trạng thái và ưu tiên.

### 6.5 Month view

- Mỗi ô hiện tối đa 3 chip sự kiện.
- Nếu nhiều hơn 3, hiển thị `+N more`; click để sang Day view.
- Click vào ô/ngày/chip để chuyển sang Day view.

---

## 7. Trang Study Manager

### 7.1 Tab Subjects

**Thanh công cụ**

| Nút | Hành động |
| --- | --- |
| Add subject | Tạo môn học mới |
| Edit | Sửa môn đang chọn |
| Merge into… | Chuyển toàn bộ dữ liệu của môn đang chọn sang môn khác rồi xóa môn nguồn |
| Delete | Xóa môn đang chọn |
| Search | Tìm theo tên hoặc mô tả, không phân biệt hoa thường |

**Bảng hiển thị**

| Cột | Ý nghĩa |
| --- | --- |
| Subject | Tên môn |
| Color | Màu đại diện |
| Start Date | Ngày bắt đầu |
| Tasks | Tổng số công việc |
| Done | Số việc hoàn thành |
| Sessions | Số buổi học |
| Study Time | Tổng thời gian học |
| Progress | Thanh tiến trình 0–100% |

- Double-click một dòng để sửa môn học.
- **Merge into…** yêu cầu chọn môn đích khác môn nguồn, xác nhận trước khi chạy và cập nhật tasks/schedules/goals/documents/study sessions/pomodoro sessions trong cùng transaction.
- Khi chưa có dữ liệu: `No subjects yet`.
- Khi tìm kiếm không khớp: `No matching subjects`.
- Dòng trạng thái: `X of Y subjects`.

### 7.2 Tab Tasks

**Thanh công cụ**

| Nút | Hành động |
| --- | --- |
| Add task | Tạo công việc |
| Edit | Sửa công việc đang chọn |
| Delete | Xóa công việc đang chọn |
| Complete / Mark open | Đổi trạng thái hoàn thành |
| Detail | Mở chi tiết công việc |
| Search | Tìm theo tiêu đề, mô tả, ghi chú, tên môn hoặc chuỗi lặp |

**Bộ lọc**

| Bộ lọc | Giá trị |
| --- | --- |
| Subject | Tất cả môn hoặc từng môn cụ thể |
| Status | Tất cả trạng thái |
| Priority | Low / Medium / High / Urgent |
| Deadline | All deadlines, Today, Upcoming, Overdue, No deadline |
| Tags | All tags hoặc từng tag đã gắn |

`Overdue` là việc có hạn trước thời điểm hiện tại và chưa ở trạng thái Completed/Cancelled.

- Bảng có thêm cột Repeat: `—` hoặc `Daily/Weekly/Monthly/Custom · every N · until <ngày>`.
- Khi công việc lặp chuyển sang Completed, phiên kế tiếp được tạo tự động theo hạn hiện tại; tag và lead reminder được sao chép sang phiên mới.
- Bảng có thể sắp xếp bằng cách click header.
- Null due date luôn xếp cuối khi sắp theo hạn.
- Double-click dòng để mở chi tiết.
- Việc quá hạn được tô màu đỏ.
- Ghi chú dài bị rút gọn, tooltip hiện toàn bộ.
- Xóa việc sẽ hỏi: `Delete task '<title>'?`

### 7.3 Tab Goals

**Thanh công cụ**

| Nút | Hành động |
| --- | --- |
| Add goal | Tạo mục tiêu |
| Edit | Sửa mục tiêu đang chọn |
| Delete | Xóa mục tiêu đang chọn |
| Update progress | Cập nhật tiến độ 0–100 |

**Bảng hiển thị**

| Cột | Ý nghĩa |
| --- | --- |
| Goal | Tên mục tiêu |
| Subject | Môn liên quan |
| Start | Ngày bắt đầu |
| Deadline | Ngày kết thúc |
| Progress | Tiến độ |
| Status | Trạng thái |
| Linked tasks | Số công việc liên kết |

- Double-click dòng để sửa.
- Khi bấm Update progress, nhập số nguyên 0–100.
- Nhập sai sẽ báo: `Enter a whole number between 0 and 100.`
- Giá trị ngoài khoảng sẽ được tự kẹt về 0 hoặc 100.
- Mục tiêu có progress ≥ 100 và đang Active sẽ tự chuyển thành Completed khi lưu.
- Nút **Sync from tasks** tính lại tiến độ từ các công việc liên kết: phần trăm = số việc Completed / tổng việc còn tồn tại.

### 7.4 Tab Resource Library

Giao diện gồm cây thư mục bên trái và bảng tài liệu bên phải.

#### Cây thư mục

| Thao tác | Cách làm |
| --- | --- |
| Tạo thư mục gốc | Nút New folder |
| Tạo thư mục con | Chọn thư mục → New subfolder |
| Đổi tên | Chọn thư mục → Rename folder |
| Xóa | Chọn thư mục → Delete folder, right-click → Delete folder, hoặc phím Delete |
| Xem tất cả | Chọn All documents |
| Xem tài liệu chưa xếp | Chọn Unfiled |

Các nút thư mục chỉ bật khi bạn đang chọn một thư mục thật, không phải `All documents` hay `Unfiled`.

Xóa thư mục là xóa đệ quy cả thư mục con. Tài liệu bên trong không bị xóa, mà trở thành **unfiled**.

#### Bảng tài liệu

| Nút | Hành động |
| --- | --- |
| Add document | Thêm tài liệu vào thư mục đang chọn |
| Open | Mở tài liệu bằng ứng dụng mặc định của hệ điều hành |
| Copy path | Sao chép đường dẫn tuyệt đối vào clipboard |
| Move | Chuyển tài liệu sang thư mục khác hoặc Unfiled |
| Rename | Đổi tên hiển thị trong thư viện |
| Delete | Xóa bản ghi tài liệu |
| Details | Xem chi tiết |
| Check links | Kiểm tra các tệp có còn tồn tại không |

Bộ lọc:

- Search theo tên hoặc đường dẫn.
- Lọc theo format.
- Lọc theo subject.
- Sort theo Name / Date added / Size.
- Click header bảng cũng để sắp xếp.

Cột hiển thị: Name, Format, Size, Added, Updated, Subject, Folder, Path, Status, Tags. Có thêm bộ lọc Tags.

- Double-click tài liệu để mở; nếu tệp bị thiếu thì mở Details.
- Open bị vô hiệu hóa với tài liệu bị thiếu.
- Trạng thái hiển thị: `X of Y documents`, `Library size: ...`, `N missing`.

### 7.5 Tab Tags

**Thanh công cụ**

| Nút | Hành động |
| --- | --- |
| Add tag | Tạo tag mới, chọn màu có sẵn hoặc Custom… |
| Rename / color | Đổi tên và/hoặc đổi màu tag đang chọn |
| Delete | Xóa tag; tag sẽ được gỡ khỏi mọi công việc và tài liệu |
| Open tasks | Mở tab Tasks với bộ lọc theo tag đang chọn |
| Open documents | Mở tab Resource Library với bộ lọc theo tag đang chọn |

Bảng có các cột Name, Color, Tasks, Documents và Study time. `Tasks`/`Documents` là số mục dùng tag; `Study time` lấy từ thống kê 365 ngày gần nhất. Double-click dòng để mở form sửa.

Tag cũng có thể tạo nhanh từ TagPicker trong TaskDialog/DocumentDialog và tìm qua Quick Find (`Ctrl+K`).

### 7.6 Trang Focus

**Điều khiển**

| Thành phần | Hành động |
| --- | --- |
| Mode | Chọn Focus, Short break hoặc Long break |
| Preset | Chọn Custom, Classic 25/5, Deep 50/10 hoặc Extended 90/15; preset ghi đè thời lượng mặc định trong Settings |
| Linked to | Gắn phiên với None, một môn học hoặc một công việc |
| Start / Pause / Resume | Bắt đầu, tạm dừng hoặc tiếp tục đếm ngược |
| Reset | Dừng và đặt lại theo thời lượng của mode hiện tại |
| Complete now | Lưu phiên ngay cả khi chưa hết giờ |
| Session notes | Ghi chú kèm phiên |
| Stopwatch / Start | Bắt đầu stopwatch `00:00:00` |
| Stopwatch / Lap | Ghi lap kèm Split và Total |
| Stopwatch / Save focus | Lưu phiên nếu stopwatch chạy ít nhất 60 giây |
| Countdown / Minutes | Đặt thời lượng countdown, mặc định lấy từ Settings |
| Countdown / Start | Bắt đầu countdown `00:00:00` |
| Countdown / Save as focus | Tự lưu phiên focus khi countdown về 0 |
| Recent sessions / Mode filter | Lọc All modes, Focus, Short break hoặc Long break |
| Recent sessions / Search | Tìm theo chế độ, môn học, công việc hoặc ghi chú |
| Recent sessions / Export CSV | Ghi các dòng đang thấy vào `~/.studyspace/exports/focus-sessions-<timestamp>.csv` |
| Recent sessions / Delete selected | Xóa phiên được chọn, kèm study session tương ứng |

Ba đồng hồ chạy độc lập; mỗi đồng hồ có Stop/Reset riêng. `Today's focus` dùng mục tiêu ở Settings → General để so sánh tổng phút focus trong ngày và hiển thị thêm thanh phần trăm. Khi hết giờ, phiên được lưu tự động. Phiên Focus tạo thêm một study session nên thời gian xuất hiện ở Home và Insights. Xóa phiên Focus cũng xóa study session liên kết, nhưng không xóa file tài liệu hay dữ liệu khác. Sau số phiên Focus cấu hình được, ứng dụng tự chọn Long break.

### 7.7 Trang Insights

- Nút khoảng thời gian đổi lần lượt 7 → 14 → 30 → 90 ngày.
- Sáu thẻ tóm tắt: Study time, Sessions, Daily average, Streak, Tasks done và Focus score (0–100).
- Biểu đồ cột thể hiện phút học mỗi ngày theo khoảng đang chọn.
- Bản đồ nhiệt 52 tuần (364 ngày, căn theo tuần) trải ngang card, hiển thị đủ 7 hàng Mon/Tue/Wed/Thu/Fri/Sat/CN, tô 5 mức theo phút học; hover xem ngày, thời gian và số buổi.
- Bảng Subjects và Tags cập nhật theo event bus.
- **Export CSV** ghi file `~/.studyspace/exports/insights-<yyyyMMdd-HHmmss>.csv`, gồm summary, daily, subjects, tags và reminders của khoảng đang chọn.
- Bảng Reminders lấy tối đa 50 reminder gần nhất; chọn dòng rồi bấm Snooze 15m hoặc Dismiss.

Reminder cũng được kiểm tra tự động khoảng mỗi 30 giây khi ứng dụng mở. Khi đến giờ, thông báo hiển thị ở góc dưới bên phải và reminder được đánh dấu đã gửi.

---

## 8. Trang Music

### 8.1 Local library

- Trang Music có sẵn trong sidebar và mở bằng `Ctrl+7`.
- Chọn **Browse** để trỏ tới thư mục nhạc; mặc định là `~/.studyspace/music`, được tạo tự động lần đầu chạy.
- **Rescan** quét lại cả thư mục con và xếp theo tên tệp.
- Ứng dụng phát trực tiếp các định dạng `WAV`, `AIFF`, `AIF` và `AU` bằng Java Sound.
- Các định dạng `MP3`, `M4A`, `AAC`, `OGG`, `FLAC`, `WMA` được giải mã bằng `ffmpeg` và phát qua Java Sound trong ứng dụng; cần `ffmpeg` trong `PATH` hoặc `~/.studyspace/bin`.
- Double-click một track để phát; **Open externally** vẫn là tùy chọn mở riêng bằng trình phát hệ thống. Đường dẫn track cuối cùng được lưu lại giữa các lần mở.

### 8.2 Player

- Các nút Previous / Play-Pause / Stop / Next; double-click hoặc chọn track rồi bấm Play.
- Thanh seek theo phần trăm, hiển thị thời gian đã phát và tổng thời gian.
- Volume 0–100%, lưu trong SQLite và áp dụng cả cho file đang phát lẫn focus sound.
- Shuffle và ba chế độ Repeat (`OFF`, `ALL`, `ONE`) đều được lưu giữa các phiên.
- Khi một track kết thúc, ứng dụng tự chuyển bài theo Repeat/Shuffle hoặc dừng nếu đang `OFF`.

### 8.3 Focus sound generator

- Bảy âm thanh tạo bằng PCM ngay trên máy: Rain, Ocean waves, Night wind, Fireplace, Cafe hum, White noise và Brown noise.
- Không cần file nhạc, không tải xuống và không dùng mạng.
- **Use as focus sound** lưu preset đang chọn vào `music.focusSound`.
- Bật **Auto-start focus sound with Pomodoro** trong Settings → General để tự chạy preset đó khi bắt đầu phiên Focus; ứng dụng không ghi đè nhạc đang phát.
- **Sleep timer** hỗ trợ Off / 15 / 30 / 45 / 60 / 90 phút; khi hết giờ, mọi âm thanh dừng và có thông báo.

### 8.4 YouTube in-app playback

- Chuyển sang tab **YouTube** trong card **Music sources**, nhập từ khóa rồi bấm **Search YouTube** hoặc Enter.
- Kết quả gồm tiêu đề, kênh và thời lượng; double-click một kết quả hoặc bấm **Play in app** để xem hình ảnh và nghe audio ngay trong ứng dụng.
- Khu vực phát video dùng nền gradient tối, bo góc mềm, overlay thông tin bài hát và chip **Chill mode** để giữ cảm giác thư giãn.
- **Stop playback** hoặc nút Stop chung dừng phát; thanh Volume điều chỉnh audio YouTube. Khi phát nhạc địa phương hoặc focus sound, video YouTube tự dừng để tránh chồng tiếng.
- **Open on YouTube** là tùy chọn mở trang video trong trình duyệt; **Copy link** sao chép URL `https://www.youtube.com/watch?v=...` vào clipboard.
- Tìm kiếm và chuẩn bị phát đều chạy nền bằng `SwingWorker` nên giao diện không bị đơ; trạng thái `Preparing YouTube playback...` hiển thị trong lúc lấy stream.
- Stream URL được cache 30 phút nên bấm lại cùng một bài nhạc phát gần như ngay; phát media dùng `yt-dlp` và `ffmpeg` giải mã thành khung BGR24 plus PCM, rồi vẽ bằng Swing và phát qua Java Sound.
- Tính năng cần kết nối Internet và không dùng API key. `yt-dlp` và `ffmpeg` phải có trong `PATH` hoặc `~/.studyspace/bin`.

---

## 9. Các form và thao tác chung

### 9.1 Hành vi chung của form

- Form là dialog modal.
- **Enter** kích hoạt nút chính Save/OK/Close.
- **Escape** hủy hoặc đóng.
- Lỗi lưu hiển thị trong dialog `Error`.

### 9.2 SubjectDialog

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| Name | Có | Báo `Please enter a name for the subject.` nếu trống |
| Description | Không |  |
| Color | Không | Có bảng màu có sẵn và JColorChooser |
| Start date | Không | Theo định dạng ngày đã cấu hình |
| Goal | Không | Mục tiêu liên quan |
| Notes | Không |  |

### 9.3 ScheduleDialog

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| Title | Có | `Please enter a title for the schedule.` |
| Subject | Không |  |
| Description | Không |  |
| Start / End | Có | End phải sau Start |
| Color | Không |  |
| Priority | Không | Low / Medium / High / Urgent |
| Status | Không | Lưu cùng lịch và dùng làm mặc định cho buổi chưa override |
| Repeat | Không | Does not repeat, Daily, Weekly, Monthly, Custom days |
| Every | Có khi lặp | 1–365 |
| Repeat on | Khi Custom | T2=1 … CN=7 |
| Recurrence end | Không | Dừng lặp sau ngày này |
| Notes | Không |  |

Nếu Custom days không có ngày hợp lệ, ứng dụng sẽ rơi về lặp theo tuần.

### 9.4 TaskDialog

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| Title | Có | `Please enter a title for the task.` |
| Subject | Không |  |
| Description | Không |  |
| Due date-time | Không |  |
| Priority | Không |  |
| Status | Không | Not Started / In Progress / Completed / Cancelled |
| Repeat | Không | None / Daily / Weekly / Monthly / Custom |
| Every (interval) | Không | Khoảng cách giữa các lần lặp, 1–365 |
| Repeat on | Không | Chọn Thứ Hai–Chủ Nhật khi Repeat = Custom |
| Recurrence end | Không | Ngày kết thúc; không được trước due date |
| Reminder | Không | Checkbox bật nhắc trước hạn và số phút báo trước |
| Tags | Không | Chọn tag có sẵn hoặc gõ tên để tạo tag mới |
| Notes | Không |  |

Toggle hoàn thành ở Home/Tasks chuyển Completed ↔ Not Started và cập nhật thời điểm hoàn thành. Với công việc có Repeat, lần chuyển đầu tiên sang Completed sẽ tạo ngay phiên kế tiếp kèm tag và reminder; chuyển lại về Not Started rồi Completed lần sau tạo thêm một phiên nữa. Custom days không có ngày hợp lệ sẽ rơi về lặp theo tuần.

### 9.5 GoalDialog

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| Name | Có | `Please enter a name for the goal.` |
| Subject | Không |  |
| Description | Không |  |
| Start date | Không |  |
| Due date | Không |  |
| Progress | Không | Slider 0–100, mốc mỗi 25 |
| Status | Không | Active / Completed / Paused / Cancelled |
| Linked tasks | Không | Checkbox danh sách công việc |
| Notes | Không |  |

### 9.6 FolderDialog và FolderPickerDialog

- FolderDialog hỏi tên thư mục và thư mục cha.
- Danh sách cha loại trừ chính thư mục đang sửa và các con của nó, tránh tự lồng vào nhau.
- FolderPickerDialog dùng khi Move document:
  - Hiển thị thụt lề theo cấp.
  - Có lựa chọn Unfiled/root.
  - Double-click để xác nhận.
  - Escape để hủy.

### 9.7 DocumentDialog

| Trường | Ghi chú |
| --- | --- |
| Choose file… | Bắt buộc; nếu chưa chọn báo `Please choose a file.` |
| Display name | Mặc định là tên tệp |
| Folder | Thư mục đích |
| Subject | Môn liên quan |
| Storage mode | Reference hoặc Managed |
| Tags | Chọn tag có sẵn hoặc tạo tag mới |

**Reference (link to original)**:

- Chỉ lưu đường dẫn tới tệp gốc.
- Ứng dụng không di chuyển, không sao chép và không xóa tệp gốc.
- Xóa tài liệu chỉ xóa bản ghi trong thư viện.

**Managed (copy into library)**:

- Ứng dụng sao chép tệp vào thư mục lưu trữ tài liệu.
- Tên tệp được làm sạch; nếu trùng sẽ thêm `(1)`, `(2)`…
- Khi xóa, ứng dụng hỏi có xóa luôn bản sao trên đĩa không.

### 9.8 Detail dialogs

| Dialog | Các nút |
| --- | --- |
| Schedule detail | Edit, Edit status/notes, Toggle complete, Delete occurrence, Delete series, Close |
| Schedule occurrence | Status, Notes, Reset to automatic, Save, Cancel |
| Task detail | Edit, Toggle complete, Delete, Close |
| Document detail | Close |

Override theo buổi luôn thắng trạng thái suy từ thời gian và trạng thái mặc định của chuỗi lịch. Chọn **Reset to automatic** để xóa override và dùng lại ghi chú/status của lịch. Đánh dấu Completed tạo study session; đổi sang trạng thái khác hoặc reset sẽ xóa session đó nếu không còn phù hợp.

Tất cả đều có thể đóng bằng Escape.

---

## 10. Trang Settings

### 10.1 Appearance

- Chọn **Light** hoặc **Dark**.
- Accent color: Indigo, Ocean, Emerald, Violet, Rose hoặc Amber.
- Density: Compact, Comfortable hoặc Spacious; đổi chiều cao dòng của bảng, list và tree.
- Text size: 90%–120%, áp dụng cho button, label, table, field, combo và menu.
- Mọi thay đổi áp dụng ngay và lưu vào các khóa `appearance.*`; khôi phục backup cũng khôi phục các thiết lập này.

### 10.2 General

| Trường | Mặc định | Ghi chú |
| --- | --- | --- |
| Username | Tên user hệ điều hành hoặc `Student` | Dùng trong lời chào ở Home |
| Language | Vietnamese | Đổi ngay giữa `Vietnamese` và `English`; áp dụng cho label, button, tab, tooltip, tiêu đề bảng và combo renderer |
| Date format | `dd/MM/yyyy` | Dùng trong date spinner và detail dialog |
| Startup page | Home | Home / Calendar / Study Manager / Focus / Insights / Settings |
| Focus minutes | 25 | 1–180 phút cho mỗi phiên Focus |
| Short break (min) | 5 | 1–60 phút |
| Long break (min) | 15 | 1–90 phút |
| Long break every | 4 | Sau bao nhiêu phiên Focus thì nghỉ dài |
| Daily focus goal (min) | 120 | Mục tiêu phút focus mỗi ngày, hiển thị ở trang Focus (10–960) |
| Countdown default (min) | 10 | Thời lượng mặc định của countdown trên trang Focus (1–240) |
| Deadline reminders | Bật | Bật/tắt nhắc hạn công việc |
| Default lead (min) | 60 | Số phút báo trước mặc định khi thêm task có hạn |

Bấm **Save** để lưu. Thông báo: `Settings saved`.

### 10.3 Storage

**Đường dẫn chỉ đọc**

| Trường | Mặc định | Ghi chú |
| --- | --- | --- |
| Database path | `~/.studyspace/studyspace.db` | Cố định trong UI; có thể override bằng `-Dstudyspace.db` |
| Storage folder | `~/.studyspace/documents` | Có nút Browse |
| Backup folder | `~/.studyspace/backups` | Có nút Browse |

**Trạng thái lưu trữ**

| Mục | Ý nghĩa |
| --- | --- |
| Database size | Kích thước file SQLite hiện tại |
| Library size | Tổng kích thước tài liệu trong thư viện |
| Missing documents | Số tài liệu không tìm thấy file; ban đầu là `Not checked` |
| Schema version | Phiên bản cấu trúc DB hiện tại, hiện là 8 |
| Check links | Chạy kiểm tra lại tài liệu bị thiếu |
| Export workspace JSON | Ghi snapshot subjects/schedules/tasks/goals/folders/documents/tags/reminders/focus sessions vào `~/.studyspace/exports/studyspace-<timestamp>.json` |

### 10.4 Backup & Restore

| Nút | Hành động |
| --- | --- |
| Backup now | Tạo bản sao lưu mới |
| Restore selected | Khôi phục bản đang chọn |
| Verify selected | Kiểm tra header SQLite và `PRAGMA integrity_check` mà không sửa file |
| Delete selected | Xóa bản đang chọn |
| Backup automatically when exiting | Tự tạo backup khi đóng ứng dụng |
| Keep last | Số backup tự động được giữ lại (1–50) |

Khi auto-backup được bật, StudySpace tạo backup ngay trước khi thoát rồi tự xóa các backup cũ vượt quá số lượng cấu hình. Chỉ các file do ứng dụng tạo (`studyspace-*.db`) bị dọn; file `.db` khác trong thư mục backup được giữ nguyên.

**Backup now**

- Tạo file `studyspace-yyyyMMdd-HHmmss.db` trong backup folder.
- Kiểm tra integrity ngay sau khi sao chép.
- Cập nhật `backup.lastAt`.
- Thông báo: `Backup created: <tên file>`.

**Danh sách backup**

- Chọn một backup tại một thời điểm.
- Mục đầu tiên được chọn mặc định nếu có backup.
- Mỗi dòng hiện tên file, kích thước và thời gian; tooltip là đường dẫn đầy đủ.

**Verify selected**

- Mở backup ở chế độ read-only, bật `PRAGMA query_only = ON`.
- Kiểm tra header SQLite và `PRAGMA integrity_check`.
- Thông báo: `Backup verified: <tên file>`; không tạo `-journal` hay `-wal` cạnh bản backup.

**Restore selected**

- Xác nhận 1: `Restore from backup '<file>'?`
- Xác nhận 2: cảnh báo ghi đè DB hiện tại.
- Kiểm tra header SQLite và `PRAGMA integrity_check`.
- Nếu hợp lệ, sao chép đè lên DB đang chạy.
- Sau đó áp dụng lại theme và làm mới toàn bộ dữ liệu.

**Delete selected**

- Xác nhận: `Permanently delete backup '<file>'? This cannot be undone.`
- Chỉ xóa file `.db` nằm trong backup folder.
- Từ chối xóa DB đang chạy.
- Có thể dùng phím Delete khi đang chọn trong danh sách.
- Thông báo: `Backup deleted`.

### 10.5 Security

| Nút | Hành động |
| --- | --- |
| Set PIN | Bật khóa ứng dụng bằng PIN 4–16 chữ số |
| Change PIN | Đổi PIN sau khi nhập PIN hiện tại |
| Disable PIN | Tắt khóa sau khi nhập đúng PIN |
| Lock now | Khóa ngay cửa sổ đang dùng |

- PIN không lưu dạng plaintext: chỉ lưu salt ngẫu nhiên 16 byte và hash PBKDF2-HMAC-SHA256 120.000 vòng / 256 bit trong `settings`.
- Khi bật PIN, ứng dụng yêu cầu mở khóa trước khi hiển thị `MainFrame`.
- `Ctrl+L` khóa cửa sổ; bấm Cancel ở màn hình mở khóa sẽ hiện lại cửa sổ, còn khi startup thì ứng dụng thoát.
- PIN quên không thể khôi phục từ giao diện; chỉ có thể dùng backup DB cũ hoặc xóa cặp khóa `security.pin.*` trong SQLite.

### 10.6 About

- Thông tin ứng dụng, phiên bản, công nghệ: Java 25 (LTS), Swing, FlatLaf, SQLite/JDBC, Maven.
- **Giới thiệu**: StudySpace là không gian học tập cá nhân, dữ liệu lưu trên thiết bị, không cần tài khoản.
- **Điều khoản sử dụng**:
  1. Dùng cho mục đích học tập và quản lý cá nhân.
  2. Dữ liệu nằm trên thiết bị, không đồng bộ đám mây.
  3. Người dùng tự sao lưu và bảo mật tệp.
  4. Không lưu trữ nội dung trái phép hoặc vi phạm bản quyền.
  5. Ứng dụng cung cấp “như hiện tại”, không bảo đảm tuyệt đối.
  6. Tác giả không chịu trách nhiệm tổn thất dữ liệu do thiết bị hoặc người dùng gây ra.
- **Người sáng lập**: **Phùng Bá Tâm** — người sáng lập và phát triển StudySpace.

---

## 11. Dữ liệu, sao lưu và khôi phục

### 11.1 Vị trí dữ liệu

| Đường dẫn | Mục đích |
| --- | --- |
| `~/.studyspace/studyspace.db` | Cơ sở dữ liệu SQLite |
| `~/.studyspace/app.properties` | Bản sao của một số thiết lập quan trọng |
| `~/.studyspace/documents/` | Bản sao tài liệu ở chế độ Managed |
| `~/.studyspace/backups/` | Các backup do ứng dụng tạo |
| `~/.studyspace/exports/` | File CSV xuất từ trang Insights và lịch sử Focus |

Trên Windows, `~` thường là `C:\Users\<tên người dùng>`.

### 11.2 Khóa cấu hình

| Khóa | Mặc định | Ghi chú |
| --- | --- | --- |
| `appearance.theme` | `light` | Sáng/tối |
| `appearance.accent` | `Indigo` | Màu nhấn V3 |
| `appearance.density` | `Comfortable` | Compact/Comfortable/Spacious |
| `appearance.fontScale` | `100` | Cỡ chữ phần trăm, 90–120 |
| `home.focusMode` | `false` | Thu gọn dashboard Home |
| `focus.preset` | `Custom` | Preset Pomodoro đang dùng |
| `general.userName` | Tên user hệ điều hành hoặc `Student` | Tên hiển thị |
| `general.language` | `Vietnamese` | Chọn `Vietnamese` hoặc `English`; dịch UI ngay qua `i18n/messages_vi.properties` |
| `general.dateFormat` | `dd/MM/yyyy` | Định dạng ngày |
| `general.startupPage` | `home` | Trang mở đầu |
| `focus.minutes` | `25` | Thời lượng phiên Focus |
| `focus.shortBreakMinutes` | `5` | Thời lượng Short break |
| `focus.longBreakMinutes` | `15` | Thời lượng Long break |
| `focus.longBreakEvery` | `4` | Số phiên Focus trước Long break |
| `focus.dailyGoalMinutes` | `120` | Mục tiêu phút focus mỗi ngày |
| `focus.countdownMinutes` | `10` | Thời lượng mặc định của countdown |
| `music.folder` | `~/.studyspace/music` | Thư mục quét nhạc, có thể đổi trong trang Music |
| `music.volume` | `70` | Âm lượng 0–100 cho nhạc và focus sound |
| `music.shuffle` | `false` | Phát ngẫu nhiên |
| `music.repeat` | `OFF` | `OFF`, `ALL` hoặc `ONE` |
| `music.focusSound` | `Rain` | Preset được dùng khi tự bật cùng Pomodoro |
| `music.autoStartOnFocus` | `false` | Tự chạy focus sound khi bắt đầu phiên Focus |
| `music.lastTrack` | rỗng | Đường dẫn track cuối cùng được chọn |
| `reminders.enabled` | `true` | Bật/tắt nhắc hạn công việc |
| `reminders.leadMinutes` | `60` | Số phút báo trước mặc định |
| `backup.autoOnExit` | `false` | Tự backup khi thoát ứng dụng |
| `backup.retentionCount` | `5` | Số backup `studyspace-*.db` được giữ lại |
| `storage.path` | `~/.studyspace/documents` | Thư mục tài liệu Managed |
| `backup.path` | `~/.studyspace/backups` | Thư mục backup |
| `database.path` | `~/.studyspace/studyspace.db` | Override bằng `-Dstudyspace.db` |
| `backup.lastAt` | `Never` | Thời gian backup gần nhất |
| `window.maximized` | `false` | Trạng thái cửa sổ |

Một số khóa được đồng bộ giữa SQLite và `app.properties` khi khởi động.

### 11.3 Khuyến nghị sao lưu

- Bấm **Backup now** trước khi nâng cấp, cài lại Java hoặc chỉnh sửa cấu hình quan trọng.
- Giữ ít nhất một backup cũ bên ngoài thư mục `~/.studyspace`.
- Khôi phục sẽ ghi đè toàn bộ DB hiện tại; hãy backup hiện trạng trước khi restore.
- Không xóa tay các file `.db` trong backup folder nếu bạn còn cần chúng; giờ có thể xóa ngay trong Settings.

---

## 12. Phím tắt và thao tác nhanh

| Thao tác | Phím/chuột |
| --- | --- |
| Mở Quick Find | `Ctrl+K` |
| Sang Home / Calendar / Study Manager / Focus / Insights / Music / Settings | `Ctrl+1` … `Ctrl+7` |
| Khóa cửa sổ bằng PIN | `Ctrl+L` |
| Mở kết quả Quick Find | Enter hoặc double-click |
| Hủy form | Escape |
| Lưu/xác nhận form | Enter |
| Đóng detail dialog | Escape |
| Hủy folder picker | Escape |
| Chọn folder trong folder picker | Double-click |
| Sửa môn học | Double-click dòng trong Subjects |
| Mở chi tiết công việc | Double-click dòng trong Tasks |
| Sửa mục tiêu | Double-click dòng trong Goals |
| Mở tài liệu | Double-click dòng trong Library |
| Xóa folder đang chọn | Delete khi cây thư mục có focus |
| Mở menu folder | Right-click vào cây thư mục |
| Xóa backup đang chọn | Delete khi danh sách backup có focus |
| Thêm lịch từ Day view | Click vào khung giờ trống |
| Chuyển sang Day view | Click header ngày trong Week view hoặc ô trong Month view |
| Mở chi tiết sự kiện | Click vào chip/block sự kiện |
| Xóa nội dung SearchField | Click nút `x` trong ô tìm kiếm |
| Sắp xếp bảng | Click header cột, với bảng có hỗ trợ sort |

---

## 13. Quy trình sử dụng phổ biến

### 13.1 Bắt đầu với một môn học

1. Vào Study Manager → Subjects → **Add subject**.
2. Nhập Name, chọn Color, có thể thêm Description, Start date, Goal, Notes.
3. Bấm Save.
4. Môn học xuất hiện trong Subjects và có thể chọn ở các form Schedule/Task/Goal.

### 13.2 Tạo lịch học lặp lại

1. Vào Calendar → chọn ngày bắt đầu → **Add schedule**.
2. Nhập Title, chọn Subject, Start/End, Color, Priority.
3. Ở Repeat chọn:
   - Daily: lặp mỗi N ngày.
   - Weekly: lặp mỗi N tuần.
   - Monthly: lặp mỗi N tháng.
   - Custom days: chọn các thứ cụ thể, ví dụ T2/T4/T6.
4. Nếu cần, đặt Every và Recurrence end.
5. Bấm Save.
6. Các buổi lặp xuất hiện trong Calendar và Home.

### 13.3 Đánh dấu một buổi học hoàn thành

- Ở Home → Today's schedule: bấm nút tick trên thẻ.
- Hoặc ở Calendar: click sự kiện → Schedule detail → **Toggle complete**.
- Khi Completed, ứng dụng ghi nhận study session tương ứng để tính thống kê.

### 13.4 Xóa riêng một buổi trong chuỗi lặp

1. Click sự kiện trong Calendar hoặc thẻ trong Home.
2. Chọn **Delete occurrence**.
3. Chỉ buổi đó bị hủy; các buổi khác trong chuỗi vẫn giữ lại.

Nếu chọn **Delete series**, toàn bộ chuỗi bị xóa.

### 13.5 Tạo và quản lý công việc

1. Home → **Quick add** trong Today's tasks hoặc Study Manager → Tasks → **Add task**.
2. Nhập Title, Subject, Due date-time, Priority, Status, Notes.
3. Dùng filters để tìm việc theo hạn hoặc ưu tiên.
4. Tick checkbox ở Home/Tasks để hoàn thành.
5. Double-click dòng để xem chi tiết.

### 13.6 Tạo mục tiêu và cập nhật tiến độ

1. Study Manager → Goals → **Add goal**.
2. Nhập Name, Subject, Start/Due, Status.
3. Kéo slider Progress hoặc chọn các task liên kết.
4. Bấm Save.
5. Dùng **Update progress** để chỉnh tiến độ về sau.

### 13.7 Thêm tài liệu vào thư viện

1. Study Manager → Resource Library.
2. Chọn thư mục đích, hoặc để root nếu chưa có thư mục.
3. Bấm **Add document**.
4. Chọn file, đặt Display name, Subject và Storage mode.
5. Bấm Save.
6. Dùng **Check links** để kiểm tra file có còn tồn tại không.

### 13.8 Tạo thư mục và di chuyển tài liệu

1. Resource Library → **New folder** hoặc **New subfolder**.
2. Chọn tài liệu trong bảng.
3. Bấm **Move**.
4. Chọn thư mục mới hoặc Unfiled.
5. Xác nhận bằng OK hoặc double-click mục cần chọn.

### 13.9 Sao lưu, khôi phục và xóa backup

1. Settings → Backup & Restore.
2. Bấm **Backup now** để tạo bản mới.
3. Chọn một backup trong danh sách.
4. **Verify selected** để kiểm tra integrity trước khi dùng.
5. **Restore selected** để khôi phục; sẽ có hai bước xác nhận.
6. **Delete selected** hoặc phím Delete để xóa vĩnh viễn backup đang chọn.

### 13.10 Hợp nhất môn học

1. Study Manager → Subjects → chọn môn nguồn.
2. Bấm **Merge into…**.
3. Chọn môn đích trong combo; môn nguồn bị loại khỏi danh sách.
4. Xác nhận cảnh báo.
5. Mọi công việc, lịch, mục tiêu, tài liệu, study session và pomodoro session được chuyển sang môn đích; môn nguồn bị xóa và có một dòng activity `merged`.

### 13.11 Bật khóa PIN

1. Settings → Security → **Set PIN**.
2. Nhập PIN 4–16 chữ số và xác nhận lại.
3. Lần mở sau, nhập PIN để vào ứng dụng.
4. Dùng **Change PIN** để đổi, **Disable PIN** để tắt hoặc `Ctrl+L` để khóa ngay.

---

## 14. Giới hạn cần biết

- Không có tài khoản, đồng bộ đám mây hoặc đa thiết bị.
- Fat jar không kèm JVM; installer thì có. Tự cập nhật tại chỗ chỉ hỗ trợ bản cài Windows, không hỗ trợ chạy từ fat jar.
- Gói ngôn ngữ hiện phủ các nhãn, button, tab, tooltip và header bảng phổ biến; một số nội dung động hoặc tên do người dùng nhập giữ nguyên.
- Icon SVG thiếu hoặc lỗi sẽ rơi về icon dự phòng đơn sắc thay vì hiển thị dấu lỗi màu đỏ.
- Không gian làm việc chỉ lưu trong thư mục người dùng hiện tại.
- Đường dẫn DB cố định trong UI; chỉ có thể đổi khi chạy với `-Dstudyspace.db=...`.
- Day view chỉ hiển thị 07:00–22:00.
- Month view tối đa 3 sự kiện mỗi ngày.
- Home chỉ hiện tối đa 6 deadline và 8 cập nhật gần đây.
- Quick Find cần ít nhất 2 ký tự và chỉ trả tối đa 60 kết quả; lịch chỉ tìm trong khoảng 30 ngày quá khứ đến 180 ngày tương lai.
- Công việc lặp tạo phiên kế tiếp khi chuyển sang Completed; reminder được sao chép theo lead time đã thiết lập.
- PIN chỉ bảo vệ việc mở ứng dụng; không mã hóa file SQLite hay thư mục tài liệu. Quên PIN cần khôi phục từ backup DB cũ.
- Lịch lặp bị giới hạn tối đa 1000 lần mở rộng cho mỗi chuỗi.
- Custom days không có ngày hợp lệ sẽ rơi về lặp theo tuần.
- Trang Music phát WAV/AIFF/AU bằng Java Sound; MP3/M4A/AAC/OGG/FLAC/WMA cần `ffmpeg` để giải mã trong ứng dụng, nếu thiếu sẽ báo lỗi thay vì mở trình phát hệ thống.
- YouTube playback cần Internet, `yt-dlp`, `ffmpeg` và phụ thuộc cấu trúc HTML công khai của YouTube; video được giải mã và hiển thị trong app, không nhúng trình duyệt web.

- Xóa folder trong UI là xóa đệ quy; tài liệu bên trong trở thành unfiled, không bị xóa.
- Khôi phục backup ghi đè toàn bộ DB hiện tại.

---

## 15. Xử lý sự cố thường gặp

| Vấn đề | Cách xử lý |
| --- | --- |
| `Built jar not found. Run: mvn clean package` | Chạy `mvn clean package` trước khi dùng `run.bat` |
| Không chạy được jar | Kiểm tra `java -version`, cần Java 8 trở lên (khuyến nghị 25) |
| Báo "Updater component is missing" | Dùng installer chính thức; bản chạy từ fat jar không tự cập nhật được |
| Báo "Release metadata does not contain a valid SHA-256 checksum" | Release thiếu hoặc sai `latest.json`; hãy đăng bản vá kèm manifest |
| Update báo failed rồi app mở lại cũ | Kiểm tra `%LOCALAPPDATA%\.studyspace-updater\updater.log`; backup đã được tự khôi phục |
| Build báo jar bị khóa | Đóng mọi cửa sổ StudySpace đang chạy rồi build lại |
| Tài liệu báo missing | Kiểm tra đường dẫn gốc; với Managed có thể thêm lại từ file gốc |
| Không mở được tài liệu | Kiểm tra file có tồn tại và hệ điều hành có ứng dụng mở định dạng đó không |
| Restore báo file không hợp lệ | Chọn đúng file `.db` do StudySpace tạo; không chọn file đã sửa tay |
| Theme không đúng sau restore | Đóng/mở lại phần mềm hoặc đổi theme trong Settings → Appearance |
| Không thấy dữ liệu sau restore | Kiểm tra bạn đã chọn đúng backup và xác nhận ghi đè ở bước 2 chưa |
| Settings language đã đổi nhưng UI vẫn tiếng Anh | Chọn `Vietnamese` rồi Save; UI được dịch ngay. Nếu vẫn tiếng Anh, kiểm tra `i18n/messages_vi.properties` có nằm trong jar không |

---

## 16. Thông tin cho nhà phát triển

### 16.1 Cấu trúc dự án

```text
src/main/java/com/studyworkspace/
  app/          startup, context, theme, event bus
  config/       đường dẫn dữ liệu và cấu hình
  i18n/         dịch UI Vietnamese/English và apply tree Swing
  database/     kết nối SQLite, schema, migration
  controller/   điều phối action từ UI
  model/        các lớp dữ liệu
  repository/   JDBC repository
   service/      logic nghiệp vụ
   service/update/  version, GitHub check, checksum, download, installer
   updater/      helper Java độc lập chạy sau khi app đóng
   view/         frame, panel, dialog, component Swing
   utils/        helper định dạng, ngày, file
src/main/resources/version.properties  template metadata do Maven filter
src/main/resources/icons/  icon SVG
src/main/resources/i18n/   bảng dịch tiếng Việt
scripts/create-update-package.ps1  tạo zip + latest.json
.github/workflows/         CI và release tự động
src/test/java/             integration tests
```

Các file stub cũ `Main.java`, `win\win.java`, `win\Menu.java` chỉ là legacy sample và **không được dùng bởi build Maven**.

### 16.2 Lệnh hữu ích

```bat
mvn clean package
mvn test
mvn exec:java
```

Integration test dùng SQLite tạm và kiểm tra CRUD, lặp lịch/ghi study session, backup/restore, tag, thống kê, PIN, hợp nhất môn học, nhạc/YouTube và i18n. `UpdateSystemTest` kiểm tra so sánh SemVer, parse manifest/release GitHub, ưu tiên manifest có checksum, từ chối URL không đáng tin, chặn path traversal/runtime/updater/DB trong zip và xác minh SHA-256.

### 16.3 Kiến trúc ngắn

- `Application` nạp config, cài `Localization`, áp theme, tạo `AppContext` và `MainFrame` trên EDT.
- `AppContext` khởi tạo DB/migration và wire repository/service.
- `AppEventBus` phát sự kiện `subjects`, `schedules`, `tasks`, `goals`, `folders`, `documents`, `settings`, `activity`, `tags`, `pomodoro`, `reminders`, `music`, `updates`.
- Các panel đăng ký sự kiện và tự refresh bằng `SwingWorker` để tránh block UI.
- `MusicPanel` dùng `MusicService` cho nhạc địa phương/focus sound, `YouTubeSearchService` để tìm và `YouTubeAudioPlayer` để phát audio trực tuyến không API key.
- Schema hiện tại là migration version 8.

### 16.4 Người sáng lập

StudySpace được sáng lập và phát triển bởi **Phùng Bá Tâm**. Thông tin này cũng hiển thị trong Settings → About.
#
