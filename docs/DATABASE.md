# CouchDB Data Model

## Database

- Default database: `beauty_shop`
- Default CouchDB URL: `http://127.0.0.1:5984`
- Database type: non-relational document database.

## Document types hiện diện trong Backend

| `type` | Trường/ý nghĩa tiêu biểu |
|---|---|
| `product` | `product_id`, `name`, `category`, `price`, `stock`, `status` |
| `service` | `service_id`, `name`, `category`, `price`, `duration_minutes`, `status` |
| `customer` | `customer_id`, `full_name`, `phone`, `email`, `membership`, `points`, `rank` |
| `employee` | `employee_id`, `full_name`, `username`, `role`, `phone`, `email`, `status`, `branch_id` |
| `user` | `user_id`, `username`, `employee_id`, `role`, `branch_id`, `password_hash`, `must_change_password`, `status` |
| `appointment` | Lịch hẹn; xem payload trong AppointmentController và dữ liệu hiện có |
| `invoice` | Hóa đơn; `invoice_id`, `customer_id`, `appointment_id`, `total`, `payment_status` |
| `invoice_item` | Dòng chi tiết hóa đơn; `invoice_id`, `item_type`, `item_id`, `quantity`, `subtotal` |
| `payment_transaction` | Giao dịch thanh toán; `invoice_id`, `payment_method`, `amount`, `status` |

Các document có thể chứa thêm trường theo nghiệp vụ. Bảng này không phải schema bắt buộc đầy đủ cho mọi phiên bản.

Mã nhân viên lưu tại `employee.employee_id` và được các document nghiệp vụ
tham chiếu. Tài khoản admin khởi tạo dùng mã `AD`; nhân viên tạo mới nhận mã
`NV01`, `NV02`, ... theo thứ tự. Hệ thống có hai vai trò `admin` và `staff`.

## Revision

- CouchDB tạo `_rev` sau khi document được lưu.
- Khi cập nhật document, phải gửi `_rev` mới nhất.
- Nếu revision cũ, CouchDB có thể trả HTTP 409 Conflict.
- Xóa document cần revision và tạo tombstone; không đồng nghĩa file vật lý bị xóa ngay lập tức.

## Mango queries and indexes

Backend dùng Mango `_find` cho truy vấn theo `type` trong các luồng product,
service, customer, employee, appointment, invoice, payment, loyalty và user.
`CouchDbClient.findDocuments` đọc đủ các trang 500 document bằng bookmark,
không cắt kết quả ở trang đầu. Một số truy vấn dùng thêm selector theo
`customer_id`, `invoice_id`, `branch_id` và `employee_id`.

Các index JSON nằm trong `database/indexes/`. Tạo hoặc cập nhật index bằng:

```powershell
.\database\scripts\create-indexes.ps1
```

| Selector chính | Index |
|---|---|
| `{ "type": "product" }` và các loại document khác | `idx_documents_type` |
| `type` + `customer_id` | `idx_documents_type_customer_id` |
| `type` + `invoice_id` | `idx_documents_type_invoice_id` |
| `type` + `employee_id` | `idx_employees_type_employee_id` |
| `type` + `product_id` | `idx_products_type_product_id` |
| `type` + `service_id` | `idx_services_type_service_id` |
| `type` + `branch_id` + `employee_id` | `idx_appointments_type_branch_employee` |
| `type` + `appointment_id` | `idx_appointments_type_appointment_id` |

Truy vấn toàn bộ dữ liệu chỉ còn phù hợp cho backup/restore. Không nên dùng
`getAllDocuments()` cho màn hình danh sách nghiệp vụ khi có thể lọc bằng Mango.

Để xem index Mango chọn và benchmark luồng product so với cách đọc
`_all_docs?include_docs=true`, chạy:

```powershell
.\database\scripts\benchmark-mango.ps1
```

Script chạy warm-up, so sánh số lượng kết quả để đảm bảo tương đương, lấy median
của 5 lần đo và in index từ endpoint `_explain`. Thời gian là số đo local trên
dataset đang có; cần ghi lại kích thước dataset, phiên bản CouchDB và cấu hình
máy khi đưa số liệu vào báo cáo. Dữ liệu seed nhỏ chỉ kiểm chứng tính đúng, không
đủ để kết luận hiệu năng ở quy mô production.

Kiểm chứng local ngày 2026-12-02: `_explain` chọn `idx_documents_type` cho
selector `{ "type": "product" }`; Mango trả về cùng số lượng product với
`_all_docs`. Dataset local chỉ có 2 product nên thời gian đo gần như mức overhead
của HTTP, không dùng để kết luận Mango nhanh hơn. Cần tăng dataset trước khi đưa
so sánh hiệu năng vào kết luận báo cáo.

## Consistency and conflict handling

CouchDB dùng optimistic concurrency thông qua `_rev`. Khi hai client cập nhật
cùng revision, lần ghi sau có thể nhận `409 Conflict`; ứng dụng phải tải bản mới
và xử lý xung đột thay vì ghi đè mù. Bulk writes cũng cần kiểm tra từng kết quả
trả về vì một phần document có thể thất bại.

Hiện tại frontend gọi REST API và dùng session cookie; dự án **chưa triển khai
PouchDB, replication hoặc offline-first sync**. Không nên trình bày đồng bộ
offline là chức năng hiện có.

## Sample data

Các file `database/seed/*.sample.json` chỉ chứa dữ liệu giả lập. Import script chỉ tạo document thiếu và không cập nhật document đã tồn tại. Không import `user-document.schema.example.json`; đây là mẫu cấu trúc cần BCrypt hash hợp lệ và liên kết employee thực tế.
