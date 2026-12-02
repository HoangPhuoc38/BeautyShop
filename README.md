# BeautyShop - Nail & Spa Management System

BeautyShop là ứng dụng web quản lý cửa hàng Nail & Spa: đặt lịch hẹn, lập hóa đơn, thanh toán, tích điểm khách hàng thân thiết, thống kê và sao lưu dữ liệu. Dự án tách Frontend và Backend, dùng **Apache CouchDB** (NoSQL hướng tài liệu) làm cơ sở dữ liệu.

## Mục lục

1. [Công nghệ](#công-nghệ)
2. [Chức năng](#chức-năng)
3. [Cách hệ thống hoạt động](#cách-hệ-thống-hoạt-động)
4. [Các loại document trong CouchDB](#các-loại-document-trong-couchdb)
5. [Index và truy vấn Mango](#index-và-truy-vấn-mango)
6. [Phân quyền](#phân-quyền)
7. [REST API](#rest-api)
8. [Cấu trúc repository](#cấu-trúc-repository)
9. [Cài đặt và chạy](#cài-đặt-và-chạy)
10. [Dữ liệu mẫu](#dữ-liệu-mẫu)
11. [Kiểm tra](#kiểm-tra)
12. [Bảo mật và dữ liệu](#bảo-mật-và-dữ-liệu)
13. [Hạn chế đã biết](#hạn-chế-đã-biết)
14. [Tài liệu](#tài-liệu)

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 3.3.5 (Spring Web), spring-security-crypto (BCrypt), Maven Wrapper |
| Database | Apache CouchDB 3.x (bản Docker: 3.4.3), JSON document, Mango index |
| Frontend | HTML5, CSS3, JavaScript thuần (Fetch API) |
| Triển khai | Docker Compose: CouchDB, tiến trình khởi tạo, Backend, nginx |
| Kiểm thử / CI | JUnit 5, Mockito, GitHub Actions (`mvnw clean verify`) |

## Chức năng

| Nhóm | Chức năng |
|---|---|
| Xác thực | Đăng nhập, đăng xuất, xem thông tin phiên, đổi mật khẩu; tài khoản mới bắt buộc đổi mật khẩu ở lần đăng nhập đầu |
| Tài khoản, nhân viên | Tạo và sửa nhân viên; tạo tài khoản đăng nhập cho nhân viên; đặt lại mật khẩu; mã nhân viên tự sinh (`AD`, `NV01`, `NV02`...) |
| Khách hàng | Thêm, xem, sửa, xóa khách hàng; xem điểm, hạng và lịch sử điểm |
| Sản phẩm, dịch vụ | Thêm, xem, sửa, xóa sản phẩm (giá, tồn kho, danh mục) và dịch vụ (giá, thời lượng, danh mục) |
| Lịch hẹn | Tạo, xem, sửa, xóa lịch hẹn theo khách hàng, nhân viên phụ trách, chi nhánh, ngày giờ và danh sách dịch vụ |
| Hóa đơn | Lập hóa đơn từ dịch vụ và sản phẩm, giảm giá theo số tiền hoặc phần trăm, xem danh sách, chi tiết và thống kê |
| Thanh toán | Tiền mặt hoặc chuyển khoản (hiển thị QR), xác nhận, hủy thanh toán chưa hoàn tất, lịch sử giao dịch, thống kê doanh thu |
| Điểm thưởng | Tự động cộng điểm khi hóa đơn được thanh toán, xếp hạng khách hàng, thống kê, tính lại điểm |
| Tổng quan | Dashboard: số khách hàng, sản phẩm, lịch hẹn hôm nay, doanh thu, tình hình thanh toán |
| Dữ liệu | Sao lưu toàn hệ thống (JSON), khôi phục (`merge` hoặc `replace`), nhập và xuất từng phân hệ (CSV hoặc JSON, có chế độ chạy thử `dryRun`) |

## Cách hệ thống hoạt động

### Kiến trúc

```text
Trình duyệt (HTML / CSS / JS)
        |  HTTP + JSON + cookie phiên
        v
nginx (cổng 8081 khi chạy Docker)   -- phục vụ file tĩnh, chuyển tiếp /api/ -->
        v
Spring Boot REST API (cổng 8080)
   AuthInterceptor -> RoleAccessPolicy -> Controller -> Service -> CouchDbClient
        |  HTTP + JSON
        v
Apache CouchDB (database: beauty_shop)
```

- Frontend gọi API bằng Fetch kèm `credentials: "include"` để gửi cookie phiên.
- Backend giao tiếp CouchDB qua lớp `CouchDbClient` (`_find`, `_all_docs`, `_bulk_docs`, đọc ghi document theo `_id` và `_rev`).
- Khi chạy Docker, CouchDB nằm trong mạng nội bộ và không mở cổng ra máy chủ; chỉ nginx được mở.

### Các gói trong Backend

| Gói | Trách nhiệm |
|---|---|
| `auth` | Đăng nhập, đổi mật khẩu, quản lý tài khoản |
| `config` | CORS, interceptor, chính sách truy cập, cấu hình CouchDB, tạo tài khoản admin khởi tạo |
| `couchdb` | Client dùng chung đọc/ghi document |
| `customer`, `employee`, `product`, `service`, `appointment` | CRUD các thực thể tương ứng |
| `invoice` | Lập hóa đơn, truy vấn, thống kê |
| `payment` | Xác nhận, hủy, lịch sử và thống kê thanh toán |
| `loyalty` | Cộng điểm, xếp hạng, lịch sử điểm |
| `data` | Sao lưu, khôi phục, nhập và xuất dữ liệu |

### Xác thực và phiên

1. Người dùng gửi `POST /api/auth/login` với tên đăng nhập và mật khẩu.
2. `AuthService` tìm document `user` theo `username`, so sánh mật khẩu bằng BCrypt (`password_hash`).
3. Nếu hợp lệ, Backend lưu thông tin người dùng vào `HttpSession` và trả cookie `HttpOnly`, `SameSite=Lax` (thời gian sống 8 giờ; cờ `Secure` bật bằng `BEAUTYSHOP_COOKIE_SECURE`).
4. Nếu `must_change_password = true`, mọi API nghiệp vụ bị chặn cho tới khi gọi `POST /api/auth/change-password`; chỉ `/api/auth/*` được phép.
5. Mọi yêu cầu `/api/*` đi qua `AuthInterceptor` (kiểm tra phiên), sau đó `RoleAccessPolicy` (đường dẫn + phương thức + vai trò) và `RecordAccessPolicy` (chi nhánh + nhân viên được giao).

### Luồng lập hóa đơn, thanh toán và tích điểm

1. **Tạo hóa đơn** (`POST /api/invoices`): người dùng gửi khách hàng (hoặc mã lịch hẹn), danh sách mặt hàng (`itemType` là `product` hoặc `service`, `itemId`, `quantity`), loại giảm giá (`amount` hoặc `percent`) và phương thức thanh toán (`cash` hoặc `bank_transfer`). Backend không nhận giá từ trình duyệt: nó tra giá trong danh mục, tự tính tạm tính, giảm giá và tổng tiền, sinh mã `HD00001`, `HD00002`... rồi lưu 1 document `invoice` (trạng thái `pending`) và N document `invoice_item`.
   - Nếu người dùng là `staff`: chi nhánh và nhân viên bị ép theo tài khoản; lịch hẹn ngoài phạm vi bị từ chối (403).
   - Mặt hàng không tồn tại: 404. Giảm giá âm, phần trăm lớn hơn 100, phương thức thanh toán sai hoặc không có mặt hàng: 400.
2. **Xác nhận thanh toán** (`POST /api/payments/invoices/{id}/confirm`): hóa đơn chuyển sang `paid`, ghi `paid_at` và tạo `payment_transaction` có `_id = payment_{invoice_id}` (mỗi hóa đơn một giao dịch). Với `bank_transfer`, giao diện hiển thị mã QR để khách quét và chỉ admin xác nhận sau khi đối soát. Staff chỉ được xác nhận tiền mặt, bằng cách gọi `confirm?paymentMethod=cash` (chính sách truy cập đọc tham số `paymentMethod` trên chuỗi truy vấn).
3. **Tích điểm**: ngay sau khi thanh toán, `LoyaltyService` cộng điểm bằng phần nguyên của `total / 10.000` (1 điểm cho mỗi 10.000 đồng), lưu `loyalty_transaction` (`_id = loyalty_{invoice_id}`), cập nhật `points`, `rank` và `loyalty_processed_invoices` của khách hàng.
4. **Lũy đẳng**: xác nhận lại hóa đơn đã `paid` trả thành công nhưng không ghi thêm giao dịch và không cộng điểm lần hai. Hóa đơn đã thanh toán không thể hủy; hóa đơn đã hủy không thể thanh toán.

Hạng thành viên theo điểm: **Đồng** (dưới 500), **Bạc** (từ 500), **Vàng** (từ 1.000), **Bạch kim** (từ 2.500), **Kim cương** (từ 5.000).

### Kiểm soát đồng thời bằng `_rev`

Mỗi document có `_rev` do CouchDB cấp. Mọi thao tác sửa và xóa phải gửi `_rev` mới nhất; nếu document đã bị người khác sửa, CouchDB trả 409 Conflict và người dùng phải tải lại dữ liệu. Xóa tạo tombstone (document đánh dấu đã xóa), không xóa vật lý ngay. CouchDB không có transaction đa document, nên Backend tự kiểm tra tham chiếu và dùng `_id` xác định (`payment_HD...`, `loyalty_HD...`) để tránh ghi trùng.

### Sao lưu, khôi phục, nhập và xuất

- **Full Backup**: đọc toàn bộ document (trừ `_design/`) bằng `_all_docs`, xuất file JSON hoặc lưu snapshot vào `database/backups/`.
- **Restore**: khôi phục từ file hoặc snapshot ở chế độ `merge` (gộp) hoặc `replace` (thay thế), ghi bằng `_bulk_docs`.
- **Nhập / xuất từng phân hệ**: `products`, `services`, `customers`, `employees`, `appointments` (nhập); thêm `invoices`, `payments` (chỉ xuất). Chế độ nhập `upsert`, `skip_existing`, `update_only`; `dryRun=true` để xem trước kết quả.
- Toàn bộ nhóm `/api/data` chỉ dành cho admin.

## Các loại document trong CouchDB

Toàn bộ dữ liệu nằm trong một database `beauty_shop`. Trường `type` phân loại document; `_id` và `_rev` do CouchDB quản lý. Các document liên kết với nhau bằng **mã nghiệp vụ** (ví dụ `customer_id`), không dùng khóa ngoại. Dưới đây là các trường chính của từng loại.

| `type` | Ý nghĩa | `_id` điển hình | Trường chính |
|---|---|---|---|
| `user` | Tài khoản đăng nhập | `usr001`, `bootstrap_admin_<username>` | `user_id`, `username`, `employee_id`, `role`, `branch_id`, `status`, `password_hash` (BCrypt), `must_change_password`, `created_at`, `updated_at` |
| `employee` | Nhân viên | `nv02`, `bootstrap_employee_admin` | `employee_id` (`AD`, `NV01`...), `full_name`, `username`, `role` (`admin` hoặc `staff`), `phone`, `email`, `status`, `branch_id` |
| `customer` | Khách hàng | `cus001` | `customer_id` (`CUS001`...), `full_name`, `phone`, `email`, `membership` (`standard`, `silver`, `gold`, `platinum`), `points`, `rank`, `loyalty_paid_amount`, `loyalty_processed_invoices[]` |
| `product` | Sản phẩm bán kèm | `prd001` | `product_id`, `name`, `category` (`nail_polish`, `nail_care`, `skincare`, `makeup`...), `price`, `stock`, `status` (`active`/`inactive`) |
| `service` | Dịch vụ làm đẹp | `srv...` | `service_id`, `name`, `category`, `price`, `duration_minutes`, `status` |
| `appointment` | Lịch hẹn | `apt001` | `appointment_id`, `customer_id`, `employee_id`, `branch_id`, `appointment_date`, `start_time`, `service_ids[]`, `status` (`booked`, `confirmed`, `completed`, `cancelled`) |
| `invoice` | Hóa đơn | `invoice_HD00001` | `invoice_id`, `customer_id`, `appointment_id` (có thể rỗng), `employee_id`, `branch_id`, `subtotal`, `discount_type`, `discount_value`, `discount`, `total`, `payment_method`, `payment_status` (`pending`, `paid`, `cancelled`), `created_at`, `paid_at`, `note` |
| `invoice_item` | Dòng hóa đơn | `invoice_item_HD00003_1` | `invoice_id`, `item_type` (`product`/`service`), `item_id`, `item_name`, `quantity`, `unit_price`, `subtotal` |
| `payment_transaction` | Giao dịch thanh toán | `payment_HD00003` | `invoice_id`, `customer_id`, `appointment_id`, `payment_method`, `amount`, `status`, `transfer_reference`, `note`, `created_at`, `confirmed_at`, `paid_at` |
| `loyalty_transaction` | Giao dịch điểm thưởng | `loyalty_HD00001` | `customer_id`, `invoice_id`, `transaction_type` (`earn`), `points`, `amount_paid`, `description`, `created_at` |

Quan hệ giữa các document:

```text
employee 1 - 0..1 user              (employee_id)
employee 1 - N appointment          (employee_id)
customer 1 - N appointment          (customer_id)
customer 1 - N invoice              (customer_id)
appointment 1 - 0..1 invoice        (appointment_id)
invoice  1 - N invoice_item         (invoice_id)
invoice  1 - N payment_transaction  (invoice_id; _id xác định nên thực tế là một)
customer 1 - N loyalty_transaction  (customer_id)
service / product 1 - N invoice_item (item_id)
```

Ví dụ document hóa đơn và dòng hóa đơn:

```json
{
  "_id": "invoice_HD00003",
  "type": "invoice",
  "invoice_id": "HD00003",
  "customer_id": "CUS003",
  "appointment_id": "",
  "employee_id": "NV02",
  "branch_id": "BR-BOOTSTRAP",
  "subtotal": 520000,
  "discount_type": "amount",
  "discount_value": 0,
  "discount": 0,
  "total": 520000,
  "payment_method": "bank_transfer",
  "payment_status": "paid"
}
```

```json
{
  "_id": "invoice_item_HD00003_1",
  "type": "invoice_item",
  "invoice_id": "HD00003",
  "item_type": "service",
  "item_id": "SRV-004",
  "item_name": "Nối móng nghệ thuật",
  "quantity": 1,
  "unit_price": 350000.0,
  "subtotal": 350000
}
```

Đơn giá được lưu vào dòng hóa đơn nên đổi giá trong danh mục không làm thay đổi hóa đơn cũ.

## Index và truy vấn Mango

Backend dùng Mango `_find` cho các luồng nghiệp vụ và đọc kết quả theo trang 500 document bằng `bookmark`. `_all_docs` chỉ dùng cho sao lưu và khôi phục. Mọi truy vấn bắt đầu bằng điều kiện `type` để tận dụng index.

12 index JSON nằm trong `database/indexes/` và được tạo bằng `create-indexes.ps1` (hoặc tự động khi chạy Docker Compose):

| Index | Trường | Phục vụ |
|---|---|---|
| `idx_documents_type` | `type` | Danh sách theo loại document |
| `idx_documents_type_customer_id` | `type`, `customer_id` | Hóa đơn, lịch hẹn, điểm của một khách |
| `idx_documents_type_invoice_id` | `type`, `invoice_id` | Dòng hóa đơn, giao dịch thanh toán |
| `idx_employees_type_employee_id` | `type`, `employee_id` | Tìm nhân viên theo mã |
| `idx_employees_type_branch_status` | `type`, `branch_id`, `status` | Nhân viên theo chi nhánh, trạng thái |
| `idx_products_type_product_id` | `type`, `product_id` | Tìm sản phẩm khi lập hóa đơn |
| `idx_products_type_status_category` | `type`, `status`, `category` | Lọc sản phẩm |
| `idx_services_type_service_id` | `type`, `service_id` | Tìm dịch vụ khi lập hóa đơn |
| `idx_services_type_status_category` | `type`, `status`, `category` | Lọc dịch vụ |
| `idx_appointments_type_branch_employee` | `type`, `branch_id`, `employee_id` | Lịch hẹn của staff theo phạm vi |
| `idx_appointments_type_appointment_id` | `type`, `appointment_id` | Tìm lịch hẹn theo mã |
| `idx_customers_type_membership` | `type`, `membership` | Lọc khách hàng theo hạng |

Ví dụ truy vấn lịch hẹn của một nhân viên trong chi nhánh:

```json
{
  "selector": { "type": "appointment", "branch_id": "BR-BOOTSTRAP", "employee_id": "NV02" },
  "fields": ["appointment_id", "customer_id", "appointment_date", "start_time", "status"],
  "limit": 5
}
```

Thống kê doanh thu, thanh toán và điểm thưởng được Backend tính trong Java từ kết quả `_find` (chưa dùng view MapReduce). Có thể kiểm tra index được chọn bằng endpoint `_explain` và đo truy vấn bằng `database/scripts/benchmark-mango.ps1`.

## Phân quyền

Hệ thống có hai vai trò `admin` và `staff`. Quyền được kiểm tra ở Backend (`RoleAccessPolicy`, `RecordAccessPolicy`); việc ẩn hiện nút ở Frontend chỉ để thuận tiện.

| Chức năng | Admin | Staff |
|---|---|---|
| Tài khoản (`/api/users`) | Toàn quyền | Không |
| Nhân viên | Toàn quyền | Chỉ xem |
| Sản phẩm, dịch vụ | Toàn quyền | Chỉ xem |
| Khách hàng | Xem, tạo, sửa, xóa | Xem, tạo, sửa (không xóa) |
| Lịch hẹn | Xem, tạo, sửa, xóa | Xem, tạo, sửa lịch được giao, cùng chi nhánh |
| Hóa đơn | Xem, tạo, thống kê | Xem, tạo (không xem thống kê) |
| Thanh toán | Xác nhận tiền mặt và chuyển khoản, hủy, thống kê | Chỉ xác nhận tiền mặt; xem danh sách |
| Điểm thưởng (`/api/loyalty`) | Toàn quyền | Không |
| Sao lưu, nhập, xuất (`/api/data`) | Toàn quyền | Không |

## REST API

Base URL mặc định `http://localhost:8080` (hoặc `/api/` qua nginx). Các nhóm chính:

| Nhóm | Đường dẫn |
|---|---|
| Xác thực | `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/change-password`, `POST /api/auth/logout` |
| Tài khoản | `GET/POST /api/users`, `PUT /api/users/{id}`, `POST /api/users/{id}/reset-password` |
| Nhân viên | `/api/employees` |
| Khách hàng | `/api/customers` |
| Sản phẩm, dịch vụ | `/api/products`, `/api/services` |
| Lịch hẹn | `/api/appointments` |
| Hóa đơn | `POST/GET /api/invoices`, `GET /api/invoices/statistics`, `GET /api/invoices/{id}` |
| Thanh toán | `GET /api/payments`, `GET /api/payments/statistics`, `POST /api/payments/invoices/{id}/confirm`, `GET /api/payments/invoices/{id}/history`, `POST /api/payments/invoices/{id}/cancel` |
| Điểm thưởng | `/api/loyalty/customers`, `/api/loyalty/history/{customerId}`, `/api/loyalty/statistics`, `POST /api/loyalty/recalculate` |
| Dữ liệu | `/api/data/overview`, `/api/data/backup`, `/api/data/backups`, `/api/data/restore`, `/api/data/export/{entity}`, `/api/data/template/{entity}`, `/api/data/import/{entity}` |

Chi tiết từng endpoint xem [docs/API.md](docs/API.md).

## Cấu trúc repository

```text
BeautyShop/
├── .github/                 # GitHub Actions, issue và PR templates
├── .vscode/                 # Cấu hình VS Code
├── backend/
│   ├── .env                 # Biến môi trường Backend local; không commit
│   └── beautyshop-backend/  # Spring Boot project (pom.xml ở đây)
├── database/
│   ├── indexes/             # Mango index definitions
│   ├── seed/                # Dữ liệu mẫu không chứa dữ liệu thật
│   ├── scripts/             # Tạo index, import mẫu, đo truy vấn
│   └── backups/             # Backup cục bộ, không commit
├── deploy/                  # nginx.conf, Dockerfile frontend, init-couchdb.py
├── docs/                    # Tài liệu kỹ thuật
├── frontend/                # HTML, CSS, JavaScript, assets
├── scripts/                 # Script chạy Backend và nạp .env
├── docker-compose.yml       # Chạy CouchDB, khởi tạo, Backend, nginx
├── .env.example             # Mẫu env chạy Backend local
├── compose.env.example      # Mẫu env chạy Docker Compose
└── README.md
```

Frontend gồm các trang: `login.html`, `index.html` (tổng quan), `customers.html`, `employees.html`, `products.html`, `services.html`, `appointments.html`, `orders.html` (hóa đơn), `payments.html`, `data-management.html`, `change-password.html`.

## Cài đặt và chạy

### Cách 1: Docker Compose (khuyến nghị)

Yêu cầu: Docker Desktop hoặc Docker Engine kèm Compose.

```powershell
Copy-Item compose.env.example .env
# Mở .env và thay mọi giá trị CHANGE_ME bằng giá trị riêng
docker compose up --build -d
```

Mở `http://localhost:8081`. Lần chạy đầu, `couchdb-init` tạo database, tài khoản ứng dụng CouchDB, 12 index và nạp dữ liệu mẫu. Backend tạo tài khoản admin khởi tạo (`BEAUTYSHOP_BOOTSTRAP_ADMIN_USERNAME` và `..._PASSWORD` trong `.env`) chỉ khi database chưa có tài khoản nào; đăng nhập và đổi mật khẩu ngay, sau đó đặt `BEAUTYSHOP_BOOTSTRAP_ADMIN_ENABLED=false` rồi chạy lại `docker compose up -d --force-recreate backend`.

Dữ liệu nằm trong volume `couchdb_data`: `docker compose down` giữ dữ liệu, `docker compose down -v` xóa toàn bộ. Chi tiết xem [docs/INSTALLATION.md](docs/INSTALLATION.md).

### Cách 2: Chạy từng phần trên máy

Yêu cầu: JDK 21, Apache CouchDB 3.x đang chạy, Git, VS Code (khuyến nghị Java Extension Pack và Live Server).

1. Tạo database `beauty_shop` trong Fauxton (`http://localhost:5984/_utils`).
2. Sao chép file mẫu và điền thông tin CouchDB:

   ```powershell
   Copy-Item .env.example backend\.env
   ```

3. Tạo index và nạp dữ liệu mẫu:

   ```powershell
   .\database\scripts\create-indexes.ps1
   .\database\scripts\import-samples.ps1
   ```

4. Chạy Backend (script nạp `backend/.env` rồi chạy Maven Wrapper, mặc định `http://localhost:8080`):

   ```powershell
   .\scripts\run-backend.ps1
   ```

5. Mở thư mục `frontend` bằng VS Code, chạy `login.html` bằng Live Server tại `http://localhost:5500` hoặc `http://127.0.0.1:5500` (đúng với cấu hình CORS).

Tài khoản đăng nhập đầu tiên cần được tạo qua luồng quản lý tài khoản hoặc bằng cơ chế admin khởi tạo của Backend (xem [docs/USER_GUIDE.md](docs/USER_GUIDE.md)).

## Dữ liệu mẫu

Thư mục `database/seed/` chứa dữ liệu giả lập, không phải dữ liệu cửa hàng thật:

| File | Số document | Loại |
|---|---|---|
| `employees.sample.json` | 3 | `employee` |
| `customers.sample.json` | 5 | `customer` |
| `products.sample.json` | 6 | `product` |
| `services.sample.json` | 5 | `service` |
| `appointments.sample.json` | 9 | `appointment` |
| `invoices.sample.json` | 4 | `invoice` |
| `invoice-items.sample.json` | 6 | `invoice_item` |
| `payments.sample.json` | 4 | `payment_transaction` |

Document mẫu dùng tiền tố `sample_` (riêng giao dịch thanh toán dùng `payment_HD...`). Script nhập bỏ qua document đã tồn tại và không ghi đè dữ liệu. Tài khoản đăng nhập không có trong seed; `user-document.schema.example.json` chỉ là ví dụ cấu trúc. Xem thêm [database/README.md](database/README.md).

## Kiểm tra

```powershell
cd backend\beautyshop-backend
.\mvnw.cmd clean verify
```

Bộ unit test gồm 34 test (phân quyền, tài khoản, đăng nhập, client CouchDB, CSV, sao lưu, mã nhân viên, hạng thành viên). Các test dùng mock, chưa kết nối CouchDB thật. GitHub Actions chạy `clean verify` khi push hoặc mở Pull Request vào các nhánh `main` và `develop`.

## Bảo mật và dữ liệu

- Mật khẩu được băm BCrypt; cookie phiên `HttpOnly`, `SameSite=Lax`; tiền do Backend tính, không tin dữ liệu giá từ trình duyệt.
- Không commit `.env`, mật khẩu, token, file log hoặc database backup thật.
- Ảnh QR ngân hàng cá nhân nằm trong `frontend/assets/bank-qr.jpg` được Git ignore; mỗi người triển khai tự thêm ảnh của mình.
- Khi triển khai HTTPS, đặt `BEAUTYSHOP_COOKIE_SECURE=true`. Không mở cổng HTTP của bản demo trực tiếp ra Internet; dùng VPN hoặc reverse proxy HTTPS.
- Không dùng dữ liệu khách hàng thật trong seed hoặc demo công khai.

## Hạn chế đã biết

- Lập hóa đơn chưa tự trừ tồn kho sản phẩm.
- Thống kê tính ở tầng Java trên kết quả `_find`, chưa dùng view MapReduce.
- Chưa có kiểm thử tích hợp với CouchDB thật và kiểm thử giao diện tự động.
- Ngưỡng hạng thành viên được định nghĩa ở hai nơi (`LoyaltyMembershipPolicy` và `LoyaltyService.calculateRank`) với ngưỡng cao khác nhau, cần thống nhất.
- Chi nhánh chỉ là chuỗi `branch_id`, chưa có document quản lý chi nhánh.
- Dữ liệu cũ có vai trò `manager` hoặc mã nhân viên `EMP...` (trước khi đổi quy tắc) chưa có công cụ di trú.

## Tài liệu

- [Kiến trúc](docs/ARCHITECTURE.md)
- [REST API](docs/API.md)
- [Thiết kế CouchDB](docs/DATABASE.md)
- [Cài đặt chi tiết](docs/INSTALLATION.md)
- [Hướng dẫn sử dụng demo](docs/USER_GUIDE.md)
- [Cơ sở dữ liệu và dữ liệu mẫu](database/README.md)
