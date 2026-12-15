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
- **Bài đăng & Bình luận AI (`/api/v1/posts`)**:
  - `GET /api/v1/posts` (hỗ trợ `status`, `platform`, `queue = ALL|PENDING|HAS_ORDERS|PROCESSED`), `GET /api/v1/posts/{id}` (Public / `PERM_POST_READ`)
  - `GET /api/v1/posts/channel-status` (`PERM_POST_READ`): trạng thái kết nối Facebook an toàn cho header nhân viên.
  - `POST /api/v1/posts`, `PATCH /api/v1/posts/{id}`, `DELETE /api/v1/posts/{id}` (`PERM_POST_WRITE`): quản lý bài đăng bán áo gắn SKU Catalog (hỗ trợ `publish_to_facebook` đăng trực tiếp qua Graph API), giá, `auto_reply_enabled`, `auto_create_order_enabled` và xóa bài đăng.
  - `POST /api/v1/posts/sync-facebook` (`PERM_POST_WRITE` / `PERM_ADMIN_MANAGE`): đồng bộ bài viết & bình luận mới nhất từ các Fanpage Facebook đang kết nối.
  - `GET /api/v1/posts/{postId}/comments` (Public / `PERM_POST_READ`): danh sách bình luận lọc theo `reply_status`, `intent` (kèm dữ liệu M3 & đơn nháp cho hàng đợi nhân viên).
  - `GET /api/v1/posts/{postId}/public-comments` (Public): danh sách bình luận an toàn bảo mật cho trang khách hàng `/shop` (ẩn SĐT/địa chỉ/mã đơn nháp và chỉ hiển thị `shop_reply_text` sau khi duyệt `REPLIED`).
  - `POST /api/v1/posts/{postId}/comments` (Public + `@RateLimit`): tiếp nhận bình luận -> phân loại `CommentIntent` (BR-9.1), kế thừa SKU bài đăng (BR-9.2), gộp đơn nháp còn thiếu (BR-9.4), sinh `ai_reply_text` (BR-9.3).
  - `POST /api/v1/posts/{postId}/comments/{commentId}/approve-reply`, `POST /api/v1/posts/{postId}/comments/{commentId}/regenerate-reply` (`PERM_COMMENT_WRITE`).
  - `POST /api/v1/posts/{postId}/comments/{commentId}/draft-order` (`PERM_ORDER_CREATE`): tạo/liên kết đơn nháp M3 cho bình luận đang chọn.
  - `POST /api/v1/posts/{postId}/comments/{commentId}/escalate-inbox` (`PERM_ORDER_EXTRACT` / `PERM_COMMENT_WRITE`): chuyển bình luận sang hội thoại Pancake AI (`/workbench`) để hỏi thêm SĐT/địa chỉ và chốt đơn.
  - `GET/POST /api/v1/posts/{postId}/comments/{commentId}/shop-inbox`, `POST /api/v1/posts/{postId}/comments/{commentId}/shop-inbox/messages`, `GET/POST /api/v1/posts/{postId}/shop-inbox`, `POST /api/v1/posts/{postId}/shop-inbox/messages` (Public + `@RateLimit`): khách hàng trên `/shop` nhắn tin Inbox riêng trực tiếp với shop, đồng bộ hai chiều với Pancake AI `/workbench`.
- **Kênh bán hàng & Webhook Facebook (`/api/v1/channels`, `/api/v1/webhooks/facebook`)**:
  - `GET /api/v1/channels`, `POST /api/v1/channels`, `PATCH /api/v1/channels/{id}/webhook`, `POST /api/v1/channels/{id}/verify`, `POST /api/v1/channels/{id}/sync`, `DELETE /api/v1/channels/{id}` (`PERM_ADMIN_MANAGE`): danh sách kênh (che `access_token` dạng `EAAG...****7890`), upsert cấu hình Fanpage, bật/tắt webhook, xác thực token, kéo trực tiếp bài đăng + bình luận từ Facebook Graph API và xóa kênh.
  - `GET /api/v1/webhooks/facebook` (Public): xác minh `hub.verify_token` (`403 FB_002` nếu sai).
  - `POST /api/v1/webhooks/facebook` (Public + HMAC-SHA256 `X-Hub-Signature-256` + `@RateLimit`): nhận comment feed Meta Graph Webhook, idempotency theo `external_comment_id`, chuyển xử lý vào `SalePostService`.
- **Các module khác**: `/api/v1/samples`, `/api/v1/conversations`, `/api/v1/benchmarks`, `/api/v1/users/**`, `/api/v1/rbac/**`, `/api/v1/reports/**`, `/api/v1/audit-logs/**`, `/api/v1/hitl-feedback/**`
