# VOIE Backend — API Inventory (`/api/v1`)

Toàn bộ API trả về wrapper chuẩn `BaseResponse<T>` (`success`, `error_code`, `message`, `data`, `field_errors`, `timestamp`) với JSON naming `snake_case`.

## 1) Security & Auth Baseline
- Public (`permitAll`):
  - `POST /api/v1/auth/login`, `POST /api/v1/auth/register`, `POST /api/v1/auth/refresh-token`
  - `GET /api/v1/health`
  - `GET /api/v1/catalog/**`, `GET /api/v1/posts/**`, `POST /api/v1/posts/*/comments`, `/api/v1/webhooks/facebook`, `GET /api/v1/samples`, `GET /api/v1/conversations`, `GET /api/v1/benchmarks`, `GET /api/v1/llm/status`
  - `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/health`, `/actuator/info`, `/actuator/prometheus`
- Các endpoint còn lại yêu cầu `Authorization: Bearer <access_token>` + `@PreAuthorize` tương ứng.

## 2) Endpoints by Module

### A. Authentication (`/api/v1/auth`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| POST | `/api/v1/auth/login` | Đăng nhập, trả access + refresh token | Public + `@RateLimit(IP, failClosed=true)` |
| POST | `/api/v1/auth/refresh-token` | Đổi refresh token lấy access token mới | Public + `@RateLimit(USER, failClosed=true)` |
| POST | `/api/v1/auth/register` | Đăng ký tài khoản operator (`ROLE_USER`) | Public + `@RateLimit(IP)` |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu tài khoản hiện tại | Authenticated |
| GET | `/api/v1/auth/my-permissions` | Lấy danh sách mã quyền hiệu lực | Authenticated |
| POST | `/api/v1/auth/check-permission` | Kiểm tra quyền theo `(resource, action)` | Authenticated |

### B. Health & Reference Data
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| GET | `/api/v1/health` | Kiểm tra trạng thái hệ thống, số SKU & LLM status | Public |
| GET | `/api/v1/samples` | Lấy 6 mẫu kiểm thử nhanh UC-01..UC-04 | Public |
| GET | `/api/v1/conversations` | Lấy 18 hội thoại mẫu đa lượt kiểu Pancake | Public |
| GET | `/api/v1/benchmarks` | Lấy bảng điểm thực nghiệm M1/M2/M3 trên val/test | Public |

### C. Catalog (`/api/v1/catalog`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| GET | `/api/v1/catalog` | Lấy toàn bộ categories, products, colors, sizes | Public |
| GET | `/api/v1/catalog/categories` | Danh sách 7 nhóm áo | Public |
| GET | `/api/v1/catalog/products` | Tìm kiếm & phân trang sản phẩm active | Public |
| GET | `/api/v1/catalog/products/{sku}` | Chi tiết sản phẩm theo mã SKU | Public |
| POST | `/api/v1/catalog/products` | Thêm mới hoặc cập nhật sản phẩm SKU | `PERM_CATALOG_UPDATE` |
| PUT | `/api/v1/catalog/products/{sku}` | Cập nhật sản phẩm theo SKU | `PERM_CATALOG_UPDATE` |
| POST | `/api/v1/catalog/colors` | Thêm mới hoặc cập nhật màu sắc | `PERM_CATALOG_UPDATE` |

### D. Extraction & Model Comparison (`/api/v1`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| POST | `/api/v1/extract` | Trích xuất thông tin đơn hàng từ 1 tin nhắn | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/extract-turns` | Gộp & trích xuất hội thoại đa lượt kiểu Pancake | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/compare` | Chạy đối chiếu song song M1, M2, M3 + đo latency | `PERM_ORDER_EXTRACT` |

### E. LLM Assistant (`/api/v1/llm`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| GET | `/api/v1/llm/status` | Trạng thái cấu hình Gemini/OpenAI & fallback | Public |
| POST | `/api/v1/llm/normalize` | Tiền chuẩn hóa câu pha tiếng Anh / tiếng bồi | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/llm/suggest-question` | Sinh câu hỏi CSKH tiếng Việt cho trường thiếu/mơ hồ | `PERM_ORDER_EXTRACT` |

### F. Draft Orders (`/api/v1/orders`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| POST | `/api/v1/orders` | Lưu đơn hàng nháp (`PENDING_REVIEW`) kèm evidence spans | `PERM_ORDER_CREATE` |
| GET | `/api/v1/orders` | Danh sách đơn nháp phân trang (lọc theo `status`) | `PERM_ORDER_READ` |
| GET | `/api/v1/orders/{id}` | Chi tiết đơn hàng nháp | `PERM_ORDER_READ` |
| PATCH | `/api/v1/orders/{id}/review` | Nhân viên xác nhận (`CONFIRMED`) hoặc từ chối (`REJECTED`) | `PERM_ORDER_REVIEW` |

### G. Sale Posts & AI Comment Auto-Reply (`/api/v1/posts`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| GET | `/api/v1/posts` | Danh sách bài đăng bán áo (lọc `status`, `platform`) | Public |
| GET | `/api/v1/posts/{id}` | Chi tiết bài đăng bán áo | Public |
| POST | `/api/v1/posts` | Tạo bài đăng bán áo mới | `PERM_POST_WRITE` |
| PATCH | `/api/v1/posts/{id}` | Cập nhật bài đăng / bật tắt auto-reply | `PERM_POST_WRITE` |
| GET | `/api/v1/posts/{postId}/comments` | Danh sách bình luận & câu trả lời AI dưới bài đăng | Public |
| POST | `/api/v1/posts/{postId}/comments` | Gửi bình luận khách hàng -> AI tự trả lời & tạo đơn nháp nếu đặt mua | Public + `@RateLimit(IP)` |
| POST | `/api/v1/posts/{postId}/comments/{commentId}/approve-reply` | Duyệt/sửa câu trả lời AI (hoặc đẩy lên Facebook Graph API) | `PERM_COMMENT_WRITE` |
| POST | `/api/v1/posts/{postId}/comments/{commentId}/regenerate-reply` | Tái trích xuất & sinh lại phản hồi AI | `PERM_COMMENT_WRITE` |

### H. Facebook Page Webhook (`/api/v1/webhooks/facebook`)
| Method | Path | Purpose | Auth / Permission |
|---|---|---|---|
| GET | `/api/v1/webhooks/facebook` | Xác thực `hub.verify_token` & trả về `hub.challenge` | Public (`FB_VERIFY_TOKEN`) |
| POST | `/api/v1/webhooks/facebook` | Nhận sự kiện bình luận từ Facebook Page -> AI tự động trả lời & tạo đơn nháp | Public (`X-Hub-Signature-256`) |
