# VOIE Backend — API Inventory (`/api/v1`)

Toàn bộ API trả về wrapper chuẩn `BaseResponse<T>` (`success`, `error_code`, `message`, `data`, `field_errors`, `timestamp`) với JSON naming `snake_case`.

## 1) Authentication & Health

| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/api/v1/auth/login` | Đăng nhập, trả access + refresh token | Public + `@RateLimit` |
| POST | `/api/v1/auth/logout` | Đăng xuất, blacklist access token trên Redis & xóa cache quyền | Authenticated |
| POST | `/api/v1/auth/refresh-token` | Đổi refresh token lấy access token mới | Public + `@RateLimit` |
| POST | `/api/v1/auth/register` | Đăng ký tài khoản operator (`ROLE_USER`) | Public + `@RateLimit` |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu tài khoản hiện tại | Authenticated |
| GET | `/api/v1/auth/my-permissions` | Lấy danh sách mã quyền hiệu lực | Authenticated |
| POST | `/api/v1/auth/check-permission` | Kiểm tra quyền `(resource, action)` | Authenticated |
| GET | `/api/v1/health` | Kiểm tra trạng thái service, Catalog & cấu hình LLM | Public |

---

## 2) Pancake AI Workspace: Hội thoại + Trợ lý LLM + Trích xuất M3

### Conversations Inbox (`/api/v1/conversations-inbox`)
| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/api/v1/conversations-inbox` | Danh sách phiên hội thoại (`status`, `keyword`, phân trang) kèm `unread_count` & `linked_draft_order_code` | `PERM_ORDER_READ` |
| POST | `/api/v1/conversations-inbox` | Tạo phiên hội thoại mới lưu DB thật | `PERM_ORDER_EXTRACT` |
| GET | `/api/v1/conversations-inbox/{id}` | Chi tiết hội thoại kèm danh sách tin nhắn theo thứ tự thời gian & snapshot AI | `PERM_ORDER_READ` |
| PATCH | `/api/v1/conversations-inbox/{id}/read` | Đặt `unread_count = 0` khi nhân viên mở hội thoại | `PERM_ORDER_READ` |
| PATCH | `/api/v1/conversations-inbox/{id}/status` | Đổi trạng thái (`OPEN`, `IN_PROGRESS`, `CONVERTED_TO_ORDER`, `CLOSED`) / gán nhân viên | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/conversations-inbox/{id}/messages` | Thêm tin nhắn `CUSTOMER` / `STAFF` / `SYSTEM` | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/conversations-inbox/{id}/ai-assist` | Chạy đồng thời **AI M3** + **Trợ lý LLM** trên các lượt chọn (lưu `ai_summary`, `ai_last_intent`, `ai_suggested_reply`, `last_extracted_json`) | `PERM_ORDER_EXTRACT` |

### LLM & CSKH Assistant (`/api/v1/llm`)
| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/api/v1/llm/status` | Kiểm tra cấu hình Gemini / OpenAI & fallback nội bộ | Public |
| POST | `/api/v1/llm/normalize` | Chuẩn hóa teencode/viết liền kèm Offset Alignment Map (`ORIGINAL` / `NORMALIZED`) & chống bịa SĐT | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/llm/suggest-question` | Sinh câu hỏi CSKH (khi `MISSING` / `AMBIGUOUS` / `OUT_OF_CATALOG`) hoặc câu xin chốt đơn (`ALL_FOUND`) kèm tổng tiền | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/llm/assist-conversation` | Phân tích ý định khách, tóm tắt hội thoại, tư vấn Catalog & gợi ý phản hồi cho khung chat | `PERM_ORDER_EXTRACT` |

### Extraction M3-Only (`/api/v1`)
| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/api/v1/extract` | Trích xuất đơn tin nhắn bằng engine duy nhất `M3_hybrid_ner_norm` | `PERM_ORDER_EXTRACT` |
| POST | `/api/v1/extract-turns` | Trích xuất hội thoại đa lượt bằng `M3_hybrid_ner_norm` (tách đa dòng, theo dõi `override_history`, `conflict_warnings`, `CANCEL_INTENT`) | `PERM_ORDER_EXTRACT` |

---

## 3) Đơn hàng nháp, Khách hàng CRM & Catalog

- **Draft Orders (`/api/v1/orders`)**:
  - `POST /api/v1/orders` (`PERM_ORDER_CREATE`): tạo đơn nháp từ Pancake AI (`source_conversation_id` tự động chuyển hội thoại sang `CONVERTED_TO_ORDER`).
  - `GET /api/v1/orders`, `GET /api/v1/orders/{id}` (`PERM_ORDER_READ`)
  - `PATCH /api/v1/orders/{id}/review` (`PERM_ORDER_REVIEW`): duyệt `CONFIRMED` (trừ tồn an toàn + gắn `[OUT_OF_STOCK_WARNING]` nếu hết tồn), `REJECTED`, hoặc `CANCELLED` (hoàn tồn nếu hủy sau khi đã chốt, kiểm soát `@Version`).
- **Customers CRM (`/api/v1/customers`)**: `GET /api/v1/customers`, `POST /api/v1/customers` (chuẩn hóa SĐT `+84 -> 0`, phân hạng `STANDARD` / `RETURNING` / `VIP`).
- **Catalog & Variants**: `/api/v1/catalog/**`, `/api/v1/catalog/variants/**`
- **Các module khác**: `/api/v1/samples`, `/api/v1/conversations`, `/api/v1/benchmarks`, `/api/v1/posts/**`, `/api/v1/webhooks/facebook`, `/api/v1/channels/**`, `/api/v1/users/**`, `/api/v1/rbac/**`, `/api/v1/reports/**`, `/api/v1/audit-logs/**`, `/api/v1/hitl-feedback/**`
