-- Seed RBAC Roles, Permissions, Default Accounts & Voie Catalog (Categories, SKUs, Colors, Sizes)

-- 1. Roles
INSERT INTO roles (id, code, name, description, is_default, created_by, updated_by)
VALUES ('10000000-0000-0000-0000-000000000001', 'ROLE_ADMIN', 'ADMIN', 'Quản trị viên hệ thống VOIE', FALSE, 'system', 'system'),
       ('10000000-0000-0000-0000-000000000002', 'ROLE_USER', 'USER', 'Nhân viên chốt đơn hàng VOIE', TRUE, 'system', 'system');

-- 2. Permissions (PERM_<RESOURCE>_<ACTION> aligned with WH-BE)
INSERT INTO permissions (id, code, name, resource, action, description, created_by, updated_by)
VALUES ('11000000-0000-0000-0000-000000000001', 'PERM_CATALOG_READ', 'Catalog Read', 'CATALOG', 'READ', 'Xem danh mục sản phẩm, màu sắc, kích cỡ', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000002', 'PERM_CATALOG_UPDATE', 'Catalog Update', 'CATALOG', 'UPDATE', 'Thêm mới hoặc cập nhật sản phẩm, màu sắc', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000003', 'PERM_ORDER_READ', 'Order Read', 'ORDER', 'READ', 'Xem danh sách và chi tiết đơn hàng nháp', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000004', 'PERM_ORDER_CREATE', 'Order Create', 'ORDER', 'CREATE', 'Tạo đơn hàng nháp từ kết quả trích xuất', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000005', 'PERM_ORDER_REVIEW', 'Order Review', 'ORDER', 'UPDATE', 'Duyệt xác nhận hoặc từ chối đơn hàng nháp', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000006', 'PERM_ORDER_EXTRACT', 'Order Extract', 'ORDER', 'WRITE', 'Chạy trích xuất NER, so sánh mô hình và trợ lý LLM', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000007', 'PERM_USER_READ', 'User Read', 'USER', 'READ', 'Xem thông tin tài khoản người dùng', 'system', 'system'),
       ('11000000-0000-0000-0000-000000000008', 'PERM_ADMIN_MANAGE', 'Admin Manage', 'ADMIN', 'UPDATE', 'Quản trị hệ thống VOIE', 'system', 'system');

-- 3. Role-Permission mappings
-- ADMIN receives all permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT '10000000-0000-0000-0000-000000000001', id
FROM permissions;

-- USER receives operator permissions
INSERT INTO role_permissions (role_id, permission_id)
VALUES ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000001'),
       ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000003'),
       ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000004'),
       ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000005'),
       ('10000000-0000-0000-0000-000000000002', '11000000-0000-0000-0000-000000000006');

-- 4. Default Seed Accounts (admin / Admin@123, staff / Staff@123)
INSERT INTO accounts (id, username, password, status, created_by, updated_by)
VALUES ('12000000-0000-0000-0000-000000000001', 'admin', '$2a$12$rM6lVriqA4aJcrw626T1zeIUWT5678rBv3MgE527vID29EvM28o3S', 'ACTIVE', 'system', 'system'),
       ('12000000-0000-0000-0000-000000000002', 'staff', '$2a$12$uzQzrxDuAky4lVupIktfTuIqg0lx4CIN7w4X98qzHSIeQhn5sQmpS', 'ACTIVE', 'system', 'system');

INSERT INTO account_roles (account_id, role_id)
VALUES ('12000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001'),
       ('12000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000002');

INSERT INTO user_profiles (id, account_id, first_name, last_name, email, phone_number, created_by, updated_by)
VALUES ('13000000-0000-0000-0000-000000000001', '12000000-0000-0000-0000-000000000001', 'System', 'Administrator', 'admin@voie.local', '0900000001', 'system', 'system'),
       ('13000000-0000-0000-0000-000000000002', '12000000-0000-0000-0000-000000000002', 'Voie', 'Operator', 'staff@voie.local', '0900000002', 'system', 'system');

-- 5. 7 Product Categories
INSERT INTO categories (id, category_code, category_name, aliases_json, created_by, updated_by)
VALUES ('20000000-0000-0000-0000-000000000001', 'CAT-AT', 'Áo thun', '["áo thun","áo phông","thun","phông","t-shirt","tshirt"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000002', 'CAT-SM', 'Áo sơ mi', '["áo sơ mi","sơ mi","somi"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000003', 'CAT-PL', 'Áo polo', '["áo polo","polo","áo có cổ polo"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000004', 'CAT-HD', 'Áo hoodie', '["áo hoodie","hoodie","hoddie"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000005', 'CAT-AK', 'Áo khoác', '["áo khoác","khoác","jacket"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000006', 'CAT-SW', 'Áo len / Sweater', '["áo len","áo sweater","sweater","cardigan","áo cardigan"]', 'system', 'system'),
       ('20000000-0000-0000-0000-000000000007', 'CAT-BL', 'Áo ba lỗ', '["áo ba lỗ","ba lỗ","tank top","tanktop","áo sát nách"]', 'system', 'system');

-- 6. 20 Voie Shirt SKUs
INSERT INTO products (id, sku, category_id, name, aliases_json, is_active, created_by, updated_by)
VALUES ('30000000-0000-0000-0000-000000000001', 'AT-01', '20000000-0000-0000-0000-000000000001', 'Áo thun cổ tròn basic', '["áo thun cổ tròn basic","áo thun cổ tròn","thun cổ tròn","áo phông cổ tròn"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000002', 'AT-02', '20000000-0000-0000-0000-000000000001', 'Áo thun form rộng unisex', '["áo thun form rộng unisex","áo thun form rộng","thun form rộng","áo thun oversize","phông form rộng"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000003', 'AT-03', '20000000-0000-0000-0000-000000000001', 'Áo thun tay lỡ graphic', '["áo thun tay lỡ graphic","áo thun tay lỡ","thun tay lỡ","áo phông tay lỡ"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000004', 'AT-04', '20000000-0000-0000-0000-000000000001', 'Áo thun cổ tim', '["áo thun cổ tim","thun cổ tim","áo phông cổ tim"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000005', 'SM-01', '20000000-0000-0000-0000-000000000002', 'Áo sơ mi tay dài công sở', '["áo sơ mi tay dài công sở","áo sơ mi tay dài","sơ mi tay dài","sơ mi dài tay"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000006', 'SM-02', '20000000-0000-0000-0000-000000000002', 'Áo sơ mi tay ngắn oxford', '["áo sơ mi tay ngắn oxford","áo sơ mi tay ngắn","sơ mi tay ngắn","sơ mi cộc tay","sơ mi oxford"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000007', 'SM-03', '20000000-0000-0000-0000-000000000002', 'Áo sơ mi đũi cổ tàu', '["áo sơ mi đũi cổ tàu","sơ mi đũi cổ tàu","áo sơ mi cổ tàu","sơ mi đũi"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000008', 'PL-01', '20000000-0000-0000-0000-000000000003', 'Áo polo cá sấu basic', '["áo polo cá sấu basic","áo polo cá sấu","polo cá sấu","áo polo basic"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000009', 'PL-02', '20000000-0000-0000-0000-000000000003', 'Áo polo phối cổ dệt', '["áo polo phối cổ dệt","áo polo cổ dệt","polo cổ dệt","polo phối cổ"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000010', 'PL-03', '20000000-0000-0000-0000-000000000003', 'Áo polo thể thao', '["áo polo thể thao","polo thể thao"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000011', 'HD-01', '20000000-0000-0000-0000-000000000004', 'Áo hoodie nỉ bông có mũ', '["áo hoodie nỉ bông có mũ","áo hoodie nỉ bông","hoodie nỉ bông","hoodie có mũ"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000012', 'HD-02', '20000000-0000-0000-0000-000000000004', 'Áo hoodie zip khóa kéo', '["áo hoodie zip khóa kéo","áo hoodie zip","hoodie zip","hoodie khóa kéo"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000013', 'AK-01', '20000000-0000-0000-0000-000000000005', 'Áo khoác dù gió 2 lớp', '["áo khoác dù gió 2 lớp","áo khoác dù","áo khoác gió","khoác gió 2 lớp"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000014', 'AK-02', '20000000-0000-0000-0000-000000000005', 'Áo khoác bomber kaki', '["áo khoác bomber kaki","áo khoác bomber","áo bomber","bomber kaki"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000015', 'AK-03', '20000000-0000-0000-0000-000000000005', 'Áo khoác denim', '["áo khoác denim","áo khoác jean","khoác jean","khoác bò"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000016', 'SW-01', '20000000-0000-0000-0000-000000000006', 'Áo sweater nỉ chui đầu', '["áo sweater nỉ chui đầu","áo sweater nỉ","sweater nỉ","áo nỉ chui đầu"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000017', 'SW-02', '20000000-0000-0000-0000-000000000006', 'Áo len cổ lọ', '["áo len cổ lọ","len cổ lọ"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000018', 'SW-03', '20000000-0000-0000-0000-000000000006', 'Áo cardigan len mỏng', '["áo cardigan len mỏng","áo cardigan len","áo cardigan","cardigan len"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000019', 'BL-01', '20000000-0000-0000-0000-000000000007', 'Áo ba lỗ cotton thể thao', '["áo ba lỗ cotton thể thao","áo ba lỗ thể thao","áo ba lỗ cotton"]', TRUE, 'system', 'system'),
       ('30000000-0000-0000-0000-000000000020', 'BL-02', '20000000-0000-0000-0000-000000000007', 'Áo ba lỗ gân ôm', '["áo ba lỗ gân ôm","áo ba lỗ gân","ba lỗ gân"]', TRUE, 'system', 'system');

-- 7. 11 Canonical Colors + 2 Ambiguous Color Groups
INSERT INTO catalog_colors (id, code, name, aliases_json, is_ambiguous, ambiguous_reason, created_by, updated_by)
VALUES ('40000000-0000-0000-0000-000000000001', 'BLACK', 'Đen', '["đen","màu đen","tuyền đen"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000002', 'WHITE', 'Trắng', '["trắng","màu trắng","trắng tinh"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000003', 'GRAY', 'Xám', '["xám","màu xám","ghi","xám tiêu"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000004', 'BEIGE', 'Be / Kem', '["be","kem","màu kem","màu be","trắng kem"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000005', 'NAVY', 'Xanh navy', '["xanh navy","navy","xanh than","tím than"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000006', 'BLUE', 'Xanh dương', '["xanh dương","xanh da trời","xanh biển"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000007', 'OLIVE', 'Xanh rêu', '["xanh rêu","rêu","xanh lá đậm"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000008', 'BURGUNDY', 'Đỏ đô', '["đỏ đô","đỏ rượu","mận"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000009', 'BROWN', 'Nâu', '["nâu","màu nâu","nâu tây","nâu đất","cafe"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000010', 'PINK', 'Hồng', '["hồng","màu hồng","hồng pastel","hồng phấn"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000011', 'YELLOW', 'Vàng', '["vàng","màu vàng","vàng bơ"]', FALSE, NULL, 'system', 'system'),
       ('40000000-0000-0000-0000-000000000091', 'AMBIGUOUS_GREEN', 'Mơ hồ (xanh)', '["xanh","màu xanh"]', TRUE, 'Chưa rõ xanh navy, xanh dương hay xanh rêu', 'system', 'system'),
       ('40000000-0000-0000-0000-000000000092', 'AMBIGUOUS_TONE', 'Mơ hồ (tông màu)', '["sáng màu","màu tối","tối màu"]', TRUE, 'Mô tả chung, chưa xác định màu cụ thể trong danh mục', 'system', 'system');

-- 8. 6 Canonical Sizes + 1 Ambiguous Size Group
INSERT INTO catalog_sizes (id, code, aliases_json, is_ambiguous, ambiguous_reason, created_by, updated_by)
VALUES ('50000000-0000-0000-0000-000000000001', 'S', '["s","size s","sz s","cỡ s"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000002', 'M', '["m","size m","sz m","cỡ m"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000003', 'L', '["l","size l","sz l","cỡ l"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000004', 'XL', '["xl","size xl","sz xl","cỡ xl"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000005', 'XXL', '["xxl","2xl","size xxl","sz xxl","size 2xl","sz 2xl"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000006', 'FREESIZE', '["freesize","free size","size freesize","sz freesize","fs"]', FALSE, NULL, 'system', 'system'),
       ('50000000-0000-0000-0000-000000000091', 'AMBIGUOUS_SIZE', '["size vừa","cỡ vừa","size lớn","cỡ lớn","form vừa","mặc vừa"]', TRUE, 'Mô tả tương đối, chưa quy đổi được sang S/M/L/XL/XXL/FREESIZE', 'system', 'system');
