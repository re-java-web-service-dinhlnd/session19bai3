# Phần 1 - Phân tích Logic: Tối ưu hóa quy trình Refresh Token

## 1. Phân tích các phương thức hiện có

### RefreshToken Entity (hiện tại)

| Trường       | Kiểu dữ liệu | Mô tả                                       |
|--------------|---------------|----------------------------------------------|
| `id`         | `Long`        | Khóa chính, tự tăng                         |
| `token`      | `String`      | Giá trị token (UUID), duy nhất              |
| `expiryDate` | `Instant`     | Thời điểm hết hạn của token                 |
| `user`       | `User`        | Quan hệ `@ManyToOne` tới entity `User`      |

### RefreshTokenRepository (hiện tại)

| Phương thức                           | Mô tả                                                  |
|---------------------------------------|---------------------------------------------------------|
| `findByToken(String token)`           | Tìm Refresh Token theo giá trị token                   |
| `deleteByUser(User user)`             | Xóa tất cả Refresh Token theo đối tượng User           |

### RefreshTokenService (hiện tại)

| Phương thức                                   | Mô tả                                                                                                   |
|-----------------------------------------------|----------------------------------------------------------------------------------------------------------|
| `createRefreshToken(Long userId)`             | Tạo Refresh Token mới cho user: sinh UUID, đặt thời hạn, lưu vào DB và trả về entity                   |
| `verifyExpiration(RefreshToken token)`         | Kiểm tra token đã hết hạn chưa. Nếu hết hạn → xóa khỏi DB và ném `TokenRefreshException`              |
| `deleteByUserId(Long userId)`                 | Xóa tất cả Refresh Token của user dựa trên userId (gọi `deleteByUser`)                                  |

---

## 2. Đánh giá tính hiệu quả của cơ chế thu hồi token hiện tại

### Cơ chế hiện tại

Khi người dùng đăng xuất, hệ thống thực hiện:
1. Nhận `refreshToken` từ request.
2. Tìm Refresh Token tương ứng trong DB qua `findByToken()`.
3. Xóa **chỉ token cụ thể đó** hoặc gọi `deleteByUser()` để xóa toàn bộ token của user.

### Vấn đề khi đăng xuất trên nhiều thiết bị

| Tình huống                                         | Hành vi hiện tại                                   | Rủi ro                                                                                      |
|----------------------------------------------------|-----------------------------------------------------|----------------------------------------------------------------------------------------------|
| User đăng nhập trên Thiết bị A và Thiết bị B       | Mỗi thiết bị có Refresh Token riêng                | Không có vấn đề                                                                              |
| User đăng xuất trên Thiết bị A                     | Chỉ xóa Refresh Token của Thiết bị A               | Refresh Token trên Thiết bị B **vẫn còn hiệu lực** → truy cập trái phép nếu B bị đánh cắp  |
| User muốn đăng xuất tất cả thiết bị               | Gọi `deleteByUser()` xóa toàn bộ                   | Thiếu sự linh hoạt: không phân biệt được thiết bị nào đang dùng token nào                   |
| Refresh Token hết hạn nhưng vẫn tồn tại trong DB  | Chỉ bị xóa khi `verifyExpiration()` được gọi       | Token hết hạn **tích tụ** trong DB → lãng phí tài nguyên, tiềm ẩn rủi ro bảo mật           |

### Kết luận đánh giá

Cơ chế hiện tại **không hiệu quả** trong các tình huống đa thiết bị vì:
- Không có trường `deviceId` để định danh thiết bị → không thể xác định token thuộc thiết bị nào.
- Chỉ có 2 lựa chọn: xóa 1 token cụ thể hoặc xóa toàn bộ → thiếu sự linh hoạt.
- Không có cơ chế tự động dọn dẹp token hết hạn → dữ liệu thừa tích tụ.

---

## 3. Hạn chế hiện có và Đề xuất cải tiến

### 3.1 Hạn chế

| #  | Hạn chế                                                | Tác động                                                        |
|----|--------------------------------------------------------|------------------------------------------------------------------|
| 1  | Không có trường `deviceId` trên entity `RefreshToken`  | Không thể xác định token thuộc thiết bị/phiên nào              |
| 2  | Logout chỉ xóa 1 token hoặc toàn bộ                  | Không linh hoạt, thiếu tùy chọn cho người dùng                  |
| 3  | Không có endpoint `/logoutAllDevices`                  | Không có cách nào để user chủ động thu hồi tất cả phiên        |
| 4  | Không có cơ chế tự động dọn dẹp token hết hạn         | Tích tụ dữ liệu thừa, lãng phí tài nguyên, rủi ro bảo mật    |
| 5  | `deleteByUser()` không có `@Transactional`             | Xóa nhiều bản ghi có thể không đảm bảo tính toàn vẹn dữ liệu  |

### 3.2 Đề xuất cải tiến chi tiết

#### Cải tiến 1: Bổ sung trường `deviceId` vào RefreshToken Entity

- Thêm trường `deviceId` kiểu `String` vào entity `RefreshToken`.
- Trường này lưu UUID đại diện cho thiết bị/phiên tạo ra token.
- `deviceId` được client gửi lên qua header `X-Device-Id` hoặc tự sinh UUID nếu không có.
- Cho phép định danh duy nhất từng phiên đăng nhập trên từng thiết bị.

#### Cải tiến 2: Cập nhật `createRefreshToken` nhận thêm `deviceId`

- Thay đổi method signature: `createRefreshToken(Long userId, String deviceId)`.
- Trước khi tạo token mới, xóa token cũ của cùng user trên cùng `deviceId` (nếu tồn tại) → tránh trùng lặp.
- Gán `deviceId` cho entity trước khi lưu.

#### Cải tiến 3: Cải tiến Logout API

- **`/api/auth/logout`**: Nhận `deviceId` từ request body, chỉ xóa Refresh Token ứng với `userId` + `deviceId` cụ thể → đăng xuất phiên hiện tại.
- **`/api/auth/logoutAllDevices`** (endpoint mới): Xóa TẤT CẢ Refresh Token liên quan đến `userId` → đăng xuất tất cả thiết bị.

#### Cải tiến 4: Bổ sung phương thức trong Repository

| Phương thức mới                                                       | Mô tả                                                    |
|------------------------------------------------------------------------|-----------------------------------------------------------|
| `deleteByUser_Id(Long userId)`                                         | Xóa tất cả token theo `userId`                           |
| `deleteByUser_IdAndDeviceId(Long userId, String deviceId)`             | Xóa token theo `userId` và `deviceId` cụ thể            |
| `deleteByExpiryDateBefore(Instant now)`                                | Xóa tất cả token đã hết hạn trước thời điểm hiện tại   |
| `findByUser_IdAndDeviceId(Long userId, String deviceId)`               | Tìm token theo `userId` và `deviceId`                    |

#### Cải tiến 5: Cơ chế tự động dọn dẹp token hết hạn

- Tạo method `purgeExpiredTokens()` trong `RefreshTokenCleanupService`.
- Sử dụng `@Scheduled(fixedRate = 86400000)` (hoặc cron expression) để chạy tự động mỗi 24 giờ.
- Bên trong gọi `refreshTokenRepository.deleteByExpiryDateBefore(Instant.now())`.
- Đánh dấu `@Transactional` để đảm bảo toàn vẹn dữ liệu khi xóa nhiều bản ghi.
- Kích hoạt Spring Scheduling bằng `@EnableScheduling` trên class Application.

---

## 4. Sơ đồ luồng cải tiến

### Luồng Đăng xuất thiết bị hiện tại (`/api/auth/logout`)

```
Client → POST /api/auth/logout (body: { refreshToken, deviceId })
       → AuthController.logout()
       → RefreshTokenService.deleteByUserIdAndDeviceId(userId, deviceId)
       → RefreshTokenRepository.deleteByUser_IdAndDeviceId(userId, deviceId)
       → Chỉ xóa token của thiết bị đó
       → Response: 200 OK
```

### Luồng Đăng xuất tất cả thiết bị (`/api/auth/logoutAllDevices`)

```
Client → POST /api/auth/logoutAllDevices (body: { refreshToken })
       → AuthController.logoutAllDevices()
       → RefreshTokenService.deleteAllByUserId(userId)
       → RefreshTokenRepository.deleteByUser_Id(userId)
       → Xóa TẤT CẢ token của user
       → Response: 200 OK
```

### Luồng Tự động dọn dẹp

```
@Scheduled (mỗi 24 giờ)
       → RefreshTokenCleanupService.purgeExpiredTokens()
       → RefreshTokenRepository.deleteByExpiryDateBefore(Instant.now())
       → Xóa tất cả token đã hết hạn
       → Log kết quả
```
