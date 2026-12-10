# Bài tập 3: Tự động phát hiện và gọi Service (`DiscoveryClient`)

## Điểm nổi bật
- Trong `order-service`:
  - Sử dụng `DiscoveryClient.getInstances("PRODUCT-SERVICE")` để hỏi Eureka địa chỉ thực tế của `PRODUCT-SERVICE` (không hardcode `http://localhost:8082`).
  - Nếu không tìm thấy instance nào (hoặc `PRODUCT-SERVICE` bị tắt), ném `ServiceUnavailableException` và `GlobalExceptionHandler` trả về `ApiResponseError` với HTTP **503 Service Unavailable**.
- Trong `product-service`:
  - Đã đổi `server.port=9090` để kiểm chứng `order-service` vẫn gọi thành công mà không cần sửa code.

## Cách kiểm thử thực tế
1. Khởi chạy `discovery-server` (Ex1, port `8761`).
2. Khởi chạy `order-service` (Ex3, port `8083`).
3. **Test trường hợp 503 (Product Service chưa bật):**
   ```bash
   curl -X POST http://localhost:8083/api/v1/orders ^
     -H "Content-Type: application/json" ^
     -d "{\"customerId\":1,\"productId\":1,\"quantity\":2}"
   ```
   -> Trả về `503 Service Unavailable` với `ApiResponseError`.
4. **Test trường hợp đổi port sang 9090:**
   - Khởi chạy `product-service` (Ex3, đang chạy port `9090`), tạo 1 sản phẩm (`POST http://localhost:9090/api/v1/products`).
   - Gọi lại `POST http://localhost:8083/api/v1/orders` -> `order-service` tự tìm thấy `PRODUCT-SERVICE` ở port `9090` qua Eureka và tạo đơn hàng thành công!
