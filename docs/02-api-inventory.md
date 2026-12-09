# VOIE Backend — API Inventory (`/api/v1`)

Toàn bộ API trả về wrapper chuẩn `BaseResponse<T>` (`success`, `error_code`, `message`, `data`, `field_errors`, `timestamp`) với JSON naming `snake_case`.

## 1) Active Core Endpoints

### Authentication (`/api/v1/auth`)
| Method | Path | Purpose | Auth |
|---|---|---|---|
| POST | `/api/v1/auth/login` | Đăng nhập, trả access + refresh token | Public + `@RateLimit` |
| POST | `/api/v1/auth/logout` | Đăng xuất, blacklist access token trên Redis & xóa cache quyền | Authenticated |
| POST | `/api/v1/auth/refresh-token` | Đổi refresh token lấy access token mới | Public + `@RateLimit` |
| POST | `/api/v1/auth/register` | Đăng ký tài khoản operator (`ROLE_USER`) | Public + `@RateLimit` |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu tài khoản hiện tại | Authenticated |
| GET | `/api/v1/auth/my-permissions` | Lấy danh sách mã quyền hiệu lực | Authenticated |
| POST | `/api/v1/auth/check-permission` | Kiểm tra quyền `(resource, action)` | Authenticated |

### System Health (`/api/v1/health`)
| Method | Path | Purpose | Auth |
|---|---|---|---|
| GET | `/api/v1/health` | Kiểm tra trạng thái service, số lượng bảng catalog & cấu hình LLM | Public |

---

## 2) Domain Module Skeletons (đã định hình hợp đồng REST API)

- **Catalog & Variants**: `/api/v1/catalog/**`, `/api/v1/catalog/variants/**`
- **Extraction & LLM & Reference**: `/api/v1/extract`, `/api/v1/extract-turns`, `/api/v1/compare`, `/api/v1/llm/**`, `/api/v1/samples`, `/api/v1/conversations`, `/api/v1/benchmarks`
- **Draft Orders & Customers (CRM)**: `/api/v1/orders/**`, `/api/v1/customers/**`
- **Sale Posts, Channels, Inbox & Webhook**: `/api/v1/posts/**`, `/api/v1/webhooks/facebook`, `/api/v1/channels/**`, `/api/v1/conversations-inbox/**`
- **Users & RBAC Administration**: `/api/v1/users/**`, `/api/v1/rbac/**`
- **Reports, Audit Logs & HITL Dataset**: `/api/v1/reports/**`, `/api/v1/audit-logs/**`, `/api/v1/hitl-feedback/**`
