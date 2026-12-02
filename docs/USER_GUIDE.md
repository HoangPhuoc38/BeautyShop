# Demo User Guide

## 1. Khởi động

1. Khởi động CouchDB.
2. Tạo database `beauty_shop` và chạy `database/scripts/create-indexes.ps1` nếu
   chưa được khởi tạo.
3. Chạy Backend bằng `scripts/run-backend.ps1`.
4. Chạy Frontend qua Live Server.
5. Đăng nhập bằng tài khoản đã được tạo trong database.

## 2. Luồng tài khoản

- Nhân viên được tạo trong module Employees.
- Tài khoản đăng nhập được tạo qua module quản lý tài khoản.
- Backend lưu `password_hash` bằng BCrypt và đánh dấu `must_change_password` theo logic hiện tại.
- Người dùng đổi mật khẩu khi hệ thống yêu cầu.

Không tạo document user bằng mật khẩu dạng plaintext. Không sử dụng tài khoản hoặc dữ liệu cá nhân thật trong bản demo công khai.

## 3. Vai trò

- **Quản trị viên (`admin`):** quản lý tài khoản và nhân viên; thêm, sửa, xóa
  dữ liệu; truy cập báo cáo và sao lưu/khôi phục.
- **Nhân viên (`staff`):** xem sản phẩm/dịch vụ; quản lý khách hàng và lịch hẹn
  được phép; tạo hóa đơn và chỉ xác nhận thanh toán tiền mặt. Nhân viên không
  được xóa dữ liệu, xem báo cáo hoặc dùng chức năng sao lưu/khôi phục. Quyền
  truy cập lịch hẹn/hóa đơn còn phụ thuộc nhân viên và chi nhánh được gán.

## 4. Demo dữ liệu NoSQL

1. Tạo database `beauty_shop`.
2. Chạy script tạo Mango indexes.
3. Chạy `import-samples.ps1 -WhatIf` để xem trước.
4. Chạy script import để thêm sản phẩm, dịch vụ, khách hàng và nhân viên mẫu.
5. Mở Fauxton để quan sát JSON documents, `_id`, `_rev` và trường `type`.

## 5. Kiểm thử CRUD

- Admin: tạo, xem, sửa và xóa sản phẩm, khách hàng, nhân viên, dịch vụ.
- Staff: xem sản phẩm/dịch vụ; tạo, xem và cập nhật khách hàng/lịch hẹn theo
  quyền được cấp.

Sau thao tác cập nhật, kiểm tra `_rev` thay đổi trong CouchDB. Khi xóa, kiểm tra document tombstone theo công cụ CouchDB.
