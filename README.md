# Serein — Online Sales Manager

Ứng dụng quản lý và giới thiệu cửa hàng Serein, chuyên doll, đồ chơi và goods theo phim hoạt hình, tiểu thuyết, game; đồng thời nhận order artbook, standee và vật phẩm sưu tầm. Project viết bằng Java Servlet theo mô hình MVC, dùng JSP/Bootstrap và lưu dữ liệu trên MySQL qua JDBC/HikariCP.

## Công nghệ

- Java 17+
- Maven 3.9+, đóng gói WAR
- Jakarta Servlet 6 / JSP 3.1 / JSTL 3
- Apache Tomcat 10.1+
- MySQL 8+
- Bootstrap 5
- JUnit 5

## Chuẩn bị database

Tạo schema và dữ liệu sản phẩm mẫu:

```powershell
mysql -u root -p < database/schema.sql
mysql -u root -p online_store < database/seed.sql
```

`database/seed.sql` thêm 6 danh mục và 20 sản phẩm mẫu ACTIVE do **System** cung cấp, kèm giá VND, tồn kho và nhật ký tạo sản phẩm. Không cần có sẵn tài khoản ADMIN/AGENT. Chạy lại seed không thêm trùng, không ghi đè dữ liệu đã chỉnh sửa và không khôi phục bản ghi đã xóa mềm. Danh mục hiện không lưu tài khoản người tạo.

Tạo cấu hình local từ file mẫu rồi điền mật khẩu MySQL của máy bạn:

```powershell
Copy-Item .env.example .env
```

`.env` chỉ lưu cấu hình local và đã được `.gitignore`; code Java không trực tiếp đọc file này. IntelliJ sẽ đọc file rồi truyền các giá trị cho tiến trình Tomcat dưới dạng environment variable.

### Khai báo `.env` cho Tomcat trong IntelliJ

1. Chọn **Run → Edit Configurations…**.
2. Chọn cấu hình **Tomcat Server → Local** của project.
3. Mở tab **Startup/Connection** và chọn chế độ **Run**.
4. Bật **Pass environment variables**.
5. Trong trình chỉnh sửa environment variables, chọn **Browse for .env files and scripts** rồi chọn file `.env` ở root project.
6. Nếu phiên bản IntelliJ chỉ hiện bảng Name/Value, thêm thủ công các biến `DB_*`, `APP_BASE_URL` và `SMTP_*` từ `.env`.
7. Chuyển sang chế độ **Debug** trong cùng tab và cấu hình tương tự nếu bạn chạy bằng Debug.
8. Nhấn **Apply → OK**, dừng Tomcat cũ rồi chạy lại để biến mới có hiệu lực.

Project ưu tiên Java system property, sau đó đến environment variable do IntelliJ truyền vào, cuối cùng mới dùng giá trị mặc định. Khi chạy Tomcat ngoài IntelliJ, bạn phải tự khai báo các biến `DB_*`, `APP_BASE_URL` và `SMTP_*`; file `.env` sẽ không tự được nạp.

### Cấu hình gửi email xác minh

Điền các biến SMTP trong `.env` rồi nạp file này vào Tomcat Run/Debug Configuration như hướng dẫn trên:

- `APP_BASE_URL`: URL public đầy đủ của ứng dụng, bao gồm context path.
- `SMTP_HOST`, `SMTP_PORT`: máy chủ và cổng SMTP.
- `SMTP_USERNAME`, `SMTP_PASSWORD`: thông tin xác thực SMTP; nên dùng app password nếu nhà cung cấp hỗ trợ.
- `SMTP_FROM_EMAIL`, `SMTP_FROM_NAME`: địa chỉ và tên người gửi.
- `SMTP_STARTTLS=true`, `SMTP_SSL=false`: cấu hình thường dùng với cổng 587. Với SMTP SSL cổng 465, đặt STARTTLS thành `false` và SSL thành `true`.

Không commit `.env` hoặc mật khẩu SMTP.

## Đăng ký tài khoản khách hàng

Khách hàng có thể mở `/register`, nhập họ tên, email, mật khẩu và thông tin liên hệ tùy chọn. Ứng dụng chuẩn hóa email, kiểm tra dữ liệu ở server, hash mật khẩu bằng BCrypt và tạo tài khoản với:

- `role = CUSTOMER`
- `status = ACTIVE`
- `is_verified = FALSE`

Sau khi đăng ký, người dùng có thể đăng nhập ngay mà không cần xác minh email. Ứng dụng gửi liên kết xác minh có hiệu lực trong 24 giờ; token ngẫu nhiên chỉ xuất hiện trong email và database chỉ lưu SHA-256 của token. Service áp dụng thời gian chờ tối thiểu 60 giây khi gửi lại email.

Với database đã tồn tại từ trước, chạy migration một lần:

```powershell
mysql -u root -p online_store < database/migrations/001_add_user_verification_fields.sql
mysql -u root -p online_store < database/migrations/002_email_verification.sql
mysql -u root -p online_store < database/migrations/003_product_management.sql
mysql -u root -p online_store < database/migrations/004_product_ownership_audit.sql
mysql -u root -p online_store < database/migrations/005_rename_staff_to_agent.sql
mysql -u root -p online_store < database/migrations/006_product_soft_delete.sql
mysql -u root -p online_store < database/migrations/007_account_management.sql
mysql -u root -p online_store < database/migrations/008_category_soft_delete.sql
mysql -u root -p online_store < database/migrations/009_product_images.sql
mysql -u root -p online_store < database/migrations/010_single_product_image.sql
```

## Ảnh sản phẩm

Form quản lý sản phẩm nhận 1 ảnh JPEG, PNG hoặc WebP, tối đa 5 MB. Ảnh tải lên tự động là ảnh bìa và thay thế ảnh hiện tại. Không tải ảnh mới thì giữ nguyên ảnh hiện tại; có thể đánh dấu xóa ảnh khi sửa sản phẩm.

Metadata ảnh nằm trong bảng `product_images`, có unique constraint trên `product_id` để mỗi sản phẩm chỉ có một ảnh; không còn cột thứ tự hay cờ chọn bìa. File hiện được lưu ngoài web root qua abstraction `ProductImageStorage` để có thể thay implementation bằng cloud storage sau này. Có thể cấu hình thư mục local bằng system property `product.image.storage.dir` hoặc environment variable `PRODUCT_IMAGE_STORAGE_DIR`; mặc định ứng dụng dùng thư mục `serein-product-images` dưới `catalina.base` (hoặc thư mục tạm của JVM khi không chạy bằng Tomcat).

Database đã chạy migration `009` phải chạy tiếp `010_single_product_image.sql` trước khi dùng code này. Migration giữ ảnh bìa cũ (hoặc ảnh đầu tiên nếu chưa có ảnh bìa), xóa metadata ảnh dư rồi bỏ các cột gallery. Migration không tự xóa file dư trong storage. Database tạo mới bằng `schema.sql` đã có cấu trúc một ảnh, không chạy lại các migration cũ.

Nếu `/admin/products` trả HTTP 503 và log Tomcat báo `Table 'online_store.product_images' doesn't exist`, database chưa có bảng metadata ảnh. Chạy lần lượt migration `009` và `010` ở trên rồi tải lại trang; không cần tạo lại database hoặc nạp lại seed. Danh sách sản phẩm luôn dùng bảng này kể cả khi chưa có ảnh upload.

Cột `products.image_url` chỉ được giữ để hiển thị ảnh của dữ liệu cũ. Form không còn nhận đường dẫn ảnh từ người dùng; ảnh upload mới luôn dùng `product_images`.

## Tạo tài khoản quản trị đầu tiên

Ứng dụng không seed mật khẩu mặc định. Chạy CLI tương tác sau; bạn nhập mật khẩu thường hai lần, công cụ BCrypt hash trong bộ nhớ và tự sinh `database/create-user.local.sql`. Mật khẩu thường không xuất hiện trong command history hoặc file SQL:

```powershell
mvn -q -DskipTests compile dependency:build-classpath "-Dmdep.outputFile=target/runtime-classpath.txt"
$runtimeClasspath = Get-Content target/runtime-classpath.txt
```

Sau khi CLI báo thành công, chạy file local (file này đã được `.gitignore`):

   ```powershell
   mysql -u root -p online_store < database/create-user.local.sql
   ```

Tài khoản đăng nhập được khi `status = 'ACTIVE'`; `is_verified` không phải điều kiện đăng nhập.

## Phân quyền tài khoản và dashboard

Ứng dụng áp dụng ma trận quyền sau:

| Vai trò đang đăng nhập | Tạo ADMIN | Tạo AGENT | Tạo CUSTOMER | Khu quản trị | Phạm vi sản phẩm |
| --- | --- | --- | --- | --- | --- |
| `ADMIN` | Không | Có | Có | Có | Toàn bộ catalog và nhật ký |
| `AGENT` | Không | Không | Có | Có | Chỉ sản phẩm do mình tạo |
| `CUSTOMER` | Không | Không | Không | Không | Không có quyền quản trị |

Tài khoản `ADMIN` không được tạo từ giao diện hoặc API của ứng dụng; quản trị viên đầu tiên phải được cung cấp bằng quy trình SQL có BCrypt hash ở trên. Đăng ký công khai tại `/register` luôn tạo `CUSTOMER`.

Khu vực storefront/customer và khu vực quản trị dùng hai layout JSP riêng. `ADMIN` và `AGENT` cùng truy cập back-office qua các URL `/admin/*`; quyền trên dữ liệu vẫn được kiểm tra lại tại service.

Các URL quản trị chính:

- `/admin/dashboard`: `ADMIN` và `AGENT`.
- `/admin/account`: xem và chỉnh sửa thông tin của tài khoản đang đăng nhập ngay trong layout quản trị, giữ sidebar và thanh điều hướng. `/account` của ADMIN/AGENT chuyển về trang này.
- `/admin/accounts`: tìm theo tên, tự động lọc ngay khi chọn vai trò và có phân trang. `ADMIN` xem tất cả tài khoản chưa xóa và cột **Tạo bởi**. Tài khoản tự đăng ký hoặc dữ liệu cũ thiếu người tạo hiển thị **System**. `AGENT` chỉ xem tài khoản có `users.created_by` bằng ID của chính mình, kể cả khi đổi bộ lọc vai trò.
- `/admin/accounts/create`: `ADMIN` tạo `AGENT` hoặc `CUSTOMER`; `AGENT` chỉ tạo `CUSTOMER`.
- `/admin/accounts/edit?id=...`: xem/sửa họ tên, email, số điện thoại, địa chỉ, vai trò và trạng thái. ADMIN quản lý mọi tài khoản; AGENT chỉ sửa tài khoản mình tạo và giữ nguyên vai trò. Đổi email sẽ bỏ xác minh email và vô hiệu token xác minh cũ trong cùng transaction.
- `/admin/accounts/delete`: POST có CSRF, xóa mềm bằng `status = DELETED`, giữ người tạo và lịch sử giao dịch. ADMIN xóa mọi tài khoản khác, AGENT chỉ xóa tài khoản do mình tạo. Không cho tự xóa, khóa hoặc đổi vai trò tài khoản đang đăng nhập. Phiên quản trị/hồ sơ kiểm tra lại trạng thái và vai trò từ database ở mỗi request.
- `/admin/products`: `ADMIN` quản lý toàn bộ catalog; `AGENT` chỉ quản lý sản phẩm do mình tạo.
- `/admin/categories`: danh sách phân trang cho `ADMIN` và `AGENT`. `ADMIN` có thể thêm, sửa tên, slug, mô tả, trạng thái và xóa mềm danh mục. Danh mục ngừng hoạt động hoặc bị xóa sẽ ẩn sản phẩm liên quan khỏi cửa hàng. Xóa mềm giữ liên kết sản phẩm và giữ tên, slug đã dùng. Database hiện có cần migration `008_category_soft_delete.sql`.

Phân quyền được kiểm tra tại `RoleAuthorizationFilter`; quyền tạo role được kiểm tra lại tại `AccountService` để request thủ công không thể tạo role vượt quyền.

## Quản lý sản phẩm, landing page và giỏ hàng

- `ADMIN` quản lý toàn bộ catalog tại `/admin/products`; `AGENT` dùng cùng URL nhưng chỉ thấy sản phẩm do chính tài khoản đó tạo.
- `ADMIN` có thể sửa/ngừng bán mọi sản phẩm; `AGENT` chỉ có thể sửa/ngừng bán sản phẩm do mình tạo. Quyền sở hữu được kiểm tra lại tại service, không chỉ giới hạn trên giao diện.
- Sản phẩm tạo từ giao diện luôn lưu `products.created_by` là ID ADMIN/AGENT đang đăng nhập. Sản phẩm seed/import không có người tạo lưu `NULL`, được hiểu là **System**, không tạo tài khoản hoặc vai trò System riêng. Cột **Tạo bởi** hiển thị System khi không có tài khoản người tạo ADMIN/AGENT hoặc thiếu tên người tạo; vẫn giữ liên kết lịch sử trong database. ADMIN có thể quản lý sản phẩm System; AGENT chỉ quản lý sản phẩm do chính mình tạo. Chỉnh sửa sản phẩm System không đổi người tạo; nhật ký ghi tài khoản thực hiện chỉnh sửa.
- Mỗi thao tác tạo, cập nhật hoặc ngừng bán được ghi vào `product_audit_logs` trong cùng transaction; `ADMIN` xem tối đa 100 sự kiện mới nhất của từng sản phẩm qua dialog tại trang quản lý sản phẩm.
- Nút **Xóa** tại danh sách sản phẩm gửi POST có CSRF token, chuyển sản phẩm sang `DELETED`, bỏ đánh dấu tiêu biểu và ghi nhật ký `DELETE` trong cùng transaction. Sản phẩm biến mất khỏi danh sách quản trị/cửa hàng và không thể sửa hay thêm vào giỏ hàng; dữ liệu và lịch sử giao dịch được giữ lại. `ADMIN` xóa mọi sản phẩm, `AGENT` chỉ xóa sản phẩm do mình tạo. Database hiện có cần chạy thêm `database/migrations/006_product_soft_delete.sql` trước khi sử dụng.
- Có thể đánh dấu `is_featured`; landing page ưu tiên sản phẩm tiêu biểu, sau đó đến sản phẩm ACTIVE mới nhất, tối đa 12 sản phẩm trong carousel.
- Khách chọn sản phẩm ACTIVE còn tồn kho vào `/cart`. Giỏ hàng hiện lưu trong HTTP session, kiểm tra số lượng với tồn kho và chưa thực hiện checkout/trừ tồn.

Với database đã tồn tại, cần chạy lần lượt `database/migrations/003_product_management.sql`, `database/migrations/004_product_ownership_audit.sql` và `database/migrations/005_rename_staff_to_agent.sql` trước khi khởi động phiên bản này.

## Build và chạy

Chạy test và đóng gói WAR:

```powershell
mvn clean package
```

Deploy `target/online-sales-manager.war` lên Tomcat 10.1+, sau đó mở:

```text
http://localhost:8080/online-sales-manager/
```

Trong IntelliJ, thêm cấu hình Tomcat Local và deploy artifact `online-sales-manager:war exploded`. Đặt các biến `DB_*` trong Run Configuration của Tomcat.

Các URL chính:

- `/home`: landing page cửa hàng.
- `/products`: danh sách sản phẩm active.
- `/cart`: giỏ hàng trong session.
- `/admin/dashboard`: dashboard dùng chung cho `ADMIN` và `AGENT`.
- `/admin/products`: CRUD catalog theo vai trò.
- `/login`: đăng nhập bằng email/mật khẩu.
- `/register`: đăng ký tài khoản khách hàng.
- `/account`: khu vực yêu cầu đăng nhập.
- `/logout`: chỉ nhận `POST` có CSRF token.

## Luồng đăng nhập

```text
AuthenticateServlet (`/login`)
  -> AuthenticationService
  -> UserDao
  -> JdbcUserDao
  -> MySQL
```

Mật khẩu được so khớp bằng BCrypt. Sau đăng nhập thành công, ứng dụng đổi session ID, chỉ lưu thông tin người dùng an toàn trong session và xoay CSRF token. Tài khoản bị khóa hoặc không hoạt động bị từ chối; tài khoản chưa xác minh email vẫn có thể đăng nhập.

## Luồng đăng ký

```text
AuthenticateServlet (`/register`)
  -> AccountService
  -> UserDao + EmailVerificationTokenDao
  -> JDBC transaction
  -> MySQL
  -> SMTP EmailSender
```

Form đăng ký có CSRF token, không giữ lại mật khẩu khi validation thất bại và xử lý email trùng ở ràng buộc unique của database. Tạo user và token nằm trong cùng transaction; nếu gửi email xác minh thất bại, tài khoản vẫn có thể đăng nhập ngay.

## Luồng xác minh email

```text
AccountService (verify / resend)
  -> EmailVerificationTokenDao + UserDao
  -> MySQL
  -> SMTP EmailSender
```

Token hết hạn sau 24 giờ, chỉ dùng một lần và không được ghi log. Xác minh thành công cập nhật `users.is_verified = TRUE` để ghi nhận địa chỉ email đã được xác minh. Hai URL `/email-verifications/confirm` và `/email-verifications/resend` hiện thiếu servlet mapping.

## Chỉnh sửa tại chỗ

Trang thông tin tài khoản ADMIN/CUSTOMER chỉnh sửa trực tiếp tại các dòng họ tên, số điện thoại và địa chỉ. Danh sách sản phẩm quản trị cũng cho phép chuyển từng dòng sang ô nhập bằng nút **Sửa**. **Hủy** khôi phục dữ liệu đang lưu; lỗi validation giữ chế độ sửa và dữ liệu vừa nhập. Các form dùng lại POST có CSRF và quyền service hiện có.

## Log lỗi API

Các catch lỗi trong Servlet và filter dùng SLF4J với backend `slf4j-jdk14` sẵn có, ghi ra console Run/Debug của Tomcat qua Java logging. Lỗi hạ tầng ghi mức `ERROR` kèm HTTP method, servlet path, stack trace và nguyên nhân gốc; lỗi định dạng tham số và trùng email/SKU ghi mức `WARN`. Ví dụ: `Không thể tải danh sách tài khoản. [GET /admin/accounts]`.

Không ghi query string, request body, mật khẩu, token hoặc cookie vào thông điệp log. DAO chuyển lỗi lên boundary để tránh log lặp; các lỗi trùng dữ liệu đã được service xử lý được ghi tại service. Phản hồi trên giao diện vẫn dùng thông báo thân thiện.

## Cấu trúc chính

```text
src/main/java/com/onlinestore/
  controller/    Servlet xử lý HTTP
  service/       Một tệp service cho mỗi module nghiệp vụ account, auth, cart và product
  dao/           Interface truy cập dữ liệu
  dao/jdbc/      JDBC implementation
  model/         Domain model/DTO
  filter/        Encoding, flash message, CSRF và xác thực
  config/        Cấu hình ứng dụng
  listener/      Khởi tạo và hủy tài nguyên
src/main/webapp/
  assets/        CSS, JavaScript và ảnh cửa hàng
  WEB-INF/views/ JSP không truy cập trực tiếp
database/        Schema, seed data và SQL tạo user mẫu
document/        Tài liệu kỹ thuật và nguồn ERD
```

Quy ước kiến trúc, bảo mật, database, UI và kiểm thử được định nghĩa trong [AGENTS.md](AGENTS.md). Database vật lý chuẩn là `database/schema.sql`; ERD được đồng bộ tại `document/erd/online-sales.dbml`.

Ảnh trang trí tĩnh được đặt trong `src/main/webapp/assets/images/`; ảnh sản phẩm do người dùng upload được lưu qua `ProductImageStorage` như mô tả ở trên. Khi sản phẩm chưa có ảnh, giao diện chủ động hiển thị vùng trống; không dùng ảnh minh họa tự sinh.
