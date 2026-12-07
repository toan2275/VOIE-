# Mẫu Kiểm Tra Dữ Liệu (Inspection Samples)

Tổng số mẫu kiểm tra đại diện: **32** mẫu (bao phủ đủ 8 nhóm tình huống và cả tập nội bộ lẫn tập kiểm thử độc lập).

## VOIE-0051 (train | SCN-006 | accented)
- **Văn bản gốc:** `Shop gửi giúp chị Lan bốn cái áo polo cá sấu basic đỏ đô, cỡ xl tới 19/4 Hoàng Hoa Thám, Bình Thạnh - 0912345678`
- **Spans (7):**
  - `[14, 21)` **NAME**: `"chị Lan"` -> `chị Lan` (FOUND)
  - `[22, 29)` **QTY**: `"bốn cái"` -> `4` (FOUND)
  - `[30, 50)` **ITEM**: `"áo polo cá sấu basic"` -> `PL-01 | Áo polo cá sấu basic` (FOUND)
  - `[51, 56)` **ATTR_COLOR**: `"đỏ đô"` -> `Đỏ đô` (FOUND)
  - `[58, 63)` **ATTR_SIZE**: `"cỡ xl"` -> `XL` (FOUND)
  - `[68, 99)` **ADDR**: `"19/4 Hoàng Hoa Thám, Bình Thạnh"` -> `19/4 Hoàng Hoa Thám, Bình Thạnh` (FOUND)
  - `[102, 112)` **PHONE**: `"0912345678"` -> `0912345678` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-0091 (train | SCN-010 | accented)
- **Văn bản gốc:** `Cho mình đặt 5 áo thun tay lỡ màu xanh dương size freesize, người nhận Bùi Minh Quân, sđt 0918 222 333, giao về 27 Tôn Đức Thắng, Đống Đa, giao cuối tuần này`
- **Spans (8):**
  - `[13, 14)` **QTY**: `"5"` -> `5` (FOUND)
  - `[15, 29)` **ITEM**: `"áo thun tay lỡ"` -> `AT-03 | Áo thun tay lỡ graphic` (FOUND)
  - `[34, 44)` **ATTR_COLOR**: `"xanh dương"` -> `Xanh dương` (FOUND)
  - `[45, 58)` **ATTR_SIZE**: `"size freesize"` -> `FREESIZE` (FOUND)
  - `[71, 84)` **NAME**: `"Bùi Minh Quân"` -> `Bùi Minh Quân` (FOUND)
  - `[90, 102)` **PHONE**: `"0918 222 333"` -> `0918222333` (FOUND)
  - `[112, 137)` **ADDR**: `"27 Tôn Đức Thắng, Đống Đa"` -> `27 Tôn Đức Thắng, Đống Đa` (FOUND)
  - `[144, 157)` **TIME**: `"cuối tuần này"` -> `cuối tuần này` (FOUND)
- **Trường MISSING:** PRICE_NOTE

## VOIE-IND-0001 (test_independent | IND-001 | accented)
- **Văn bản gốc:** `Em đặt hộ bạn Đặng Gia Bảo số 0703 998 877: áo ba lỗ cỡ s màu vàng, số lượng 4 cái nhận ở 21B Võ Văn Tần, Q3 (sáng mai), cái giá 185.000đ`
- **Spans (9):**
  - `[14, 26)` **NAME**: `"Đặng Gia Bảo"` -> `Đặng Gia Bảo` (FOUND)
  - `[30, 42)` **PHONE**: `"0703 998 877"` -> `0703998877` (FOUND)
  - `[44, 52)` **ITEM**: `"áo ba lỗ"` -> `CAT-BL | Áo ba lỗ` (FOUND)
  - `[53, 57)` **ATTR_SIZE**: `"cỡ s"` -> `S` (FOUND)
  - `[62, 66)` **ATTR_COLOR**: `"vàng"` -> `Vàng` (FOUND)
  - `[77, 82)` **QTY**: `"4 cái"` -> `4` (FOUND)
  - `[90, 108)` **ADDR**: `"21B Võ Văn Tần, Q3"` -> `21B Võ Văn Tần, Q3` (FOUND)
  - `[110, 118)` **TIME**: `"sáng mai"` -> `sáng mai` (FOUND)
  - `[129, 137)` **PRICE_NOTE**: `"185.000đ"` -> `185000 VND` (FOUND)
- **Trường MISSING:** Không có

## VOIE-IND-0024 (test_independent | IND-006 | accented)
- **Văn bản gốc:** `Alo shop ơi, gửi về 45 Nguyễn Thị Minh Khai, Nha Trang giúp em Phúc (0907.333.444) 3 chiếc hoodie zip navy, size freesize, cái giá 199k`
- **Spans (8):**
  - `[20, 54)` **ADDR**: `"45 Nguyễn Thị Minh Khai, Nha Trang"` -> `45 Nguyễn Thị Minh Khai, Nha Trang` (FOUND)
  - `[60, 67)` **NAME**: `"em Phúc"` -> `em Phúc` (FOUND)
  - `[69, 81)` **PHONE**: `"0907.333.444"` -> `0907333444` (FOUND)
  - `[83, 90)` **QTY**: `"3 chiếc"` -> `3` (FOUND)
  - `[91, 101)` **ITEM**: `"hoodie zip"` -> `HD-02 | Áo hoodie zip khóa kéo` (FOUND)
  - `[102, 106)` **ATTR_COLOR**: `"navy"` -> `Xanh navy` (FOUND)
  - `[108, 121)` **ATTR_SIZE**: `"size freesize"` -> `FREESIZE` (FOUND)
  - `[131, 135)` **PRICE_NOTE**: `"199k"` -> `199000 VND` (FOUND)
- **Trường MISSING:** TIME

## VOIE-0201 (train | SCN-021 | unaccented)
- **Văn bản gốc:** `dat 5 so mi mau xam size 2xl ve 248 Nguyen Trai, Thanh Xuan, HN, Tran Thi Mai`
- **Spans (6):**
  - `[4, 5)` **QTY**: `"5"` -> `5` (FOUND)
  - `[6, 11)` **ITEM**: `"so mi"` -> `CAT-SM | Áo sơ mi` (FOUND)
  - `[16, 19)` **ATTR_COLOR**: `"xam"` -> `Xám` (FOUND)
  - `[20, 28)` **ATTR_SIZE**: `"size 2xl"` -> `XXL` (FOUND)
  - `[32, 63)` **ADDR**: `"248 Nguyen Trai, Thanh Xuan, HN"` -> `248 Nguyen Trai, Thanh Xuan, HN` (FOUND)
  - `[65, 77)` **NAME**: `"Tran Thi Mai"` -> `Tran Thi Mai` (FOUND)
- **Trường MISSING:** PHONE, TIME, PRICE_NOTE

## VOIE-0146 (train | SCN-015 | unaccented)
- **Văn bản gốc:** `cho minh 1 chiec sweater xanh duong size xxl, giao 12A Phan Xich Long, Phu Nhuan, Tran Thi Mai, 0903.888.999`
- **Spans (7):**
  - `[9, 16)` **QTY**: `"1 chiec"` -> `1` (FOUND)
  - `[17, 24)` **ITEM**: `"sweater"` -> `CAT-SW | Áo len / Sweater` (FOUND)
  - `[25, 35)` **ATTR_COLOR**: `"xanh duong"` -> `Xanh dương` (FOUND)
  - `[36, 44)` **ATTR_SIZE**: `"size xxl"` -> `XXL` (FOUND)
  - `[51, 80)` **ADDR**: `"12A Phan Xich Long, Phu Nhuan"` -> `12A Phan Xich Long, Phu Nhuan` (FOUND)
  - `[82, 94)` **NAME**: `"Tran Thi Mai"` -> `Tran Thi Mai` (FOUND)
  - `[96, 108)` **PHONE**: `"0903.888.999"` -> `0903888999` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-IND-0025 (test_independent | IND-007 | unaccented)
- **Văn bản gốc:** `ad oi ship 11 Phan Chu Trinh, Da Lat dum chi Quynh 4 chiec khoac co l vang, lh 0703 998 877`
- **Spans (7):**
  - `[11, 36)` **ADDR**: `"11 Phan Chu Trinh, Da Lat"` -> `11 Phan Chu Trinh, Da Lat` (FOUND)
  - `[41, 50)` **NAME**: `"chi Quynh"` -> `chi Quynh` (FOUND)
  - `[51, 58)` **QTY**: `"4 chiec"` -> `4` (FOUND)
  - `[59, 64)` **ITEM**: `"khoac"` -> `CAT-AK | Áo khoác` (FOUND)
  - `[65, 69)` **ATTR_SIZE**: `"co l"` -> `L` (FOUND)
  - `[70, 74)` **ATTR_COLOR**: `"vang"` -> `Vàng` (FOUND)
  - `[79, 91)` **PHONE**: `"0703 998 877"` -> `0703998877` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-IND-0044 (test_independent | IND-011 | unaccented)
- **Văn bản gốc:** `ad oi ship 21B Vo Van Tan, Q3 dum Phan Thi Dieu 5 chiec ao so mi tay ngan size s hong, lh 0898 111 222`
- **Spans (7):**
  - `[11, 29)` **ADDR**: `"21B Vo Van Tan, Q3"` -> `21B Vo Van Tan, Q3` (FOUND)
  - `[34, 47)` **NAME**: `"Phan Thi Dieu"` -> `Phan Thi Dieu` (FOUND)
  - `[48, 55)` **QTY**: `"5 chiec"` -> `5` (FOUND)
  - `[56, 73)` **ITEM**: `"ao so mi tay ngan"` -> `SM-02 | Áo sơ mi tay ngắn oxford` (FOUND)
  - `[74, 80)` **ATTR_SIZE**: `"size s"` -> `S` (FOUND)
  - `[81, 85)` **ATTR_COLOR**: `"hong"` -> `Hồng` (FOUND)
  - `[90, 102)` **PHONE**: `"0898 111 222"` -> `0898111222` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-0251 (train | SCN-026 | abbreviation)
- **Văn bản gốc:** `ship 3c áo khoác gió fs trắng cho bạn Nam sđt 0388123987 dc 76 Lý Thường Kiệt, Hoàn Kiếm`
- **Spans (7):**
  - `[5, 7)` **QTY**: `"3c"` -> `3` (FOUND)
  - `[8, 20)` **ITEM**: `"áo khoác gió"` -> `AK-01 | Áo khoác dù gió 2 lớp` (FOUND)
  - `[21, 23)` **ATTR_SIZE**: `"fs"` -> `FREESIZE` (FOUND)
  - `[24, 29)` **ATTR_COLOR**: `"trắng"` -> `Trắng` (FOUND)
  - `[34, 41)` **NAME**: `"bạn Nam"` -> `bạn Nam` (FOUND)
  - `[46, 56)` **PHONE**: `"0388123987"` -> `0388123987` (FOUND)
  - `[60, 88)` **ADDR**: `"76 Lý Thường Kiệt, Hoàn Kiếm"` -> `76 Lý Thường Kiệt, Hoàn Kiếm` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-0301 (train | SCN-031 | abbreviation)
- **Văn bản gốc:** `ship 2c so mi sz s xanh la dam cho Tran Thi Mai sdt 0903.888.999 d/c 15 Le Loi Q1`
- **Spans (7):**
  - `[5, 7)` **QTY**: `"2c"` -> `2` (FOUND)
  - `[8, 13)` **ITEM**: `"so mi"` -> `CAT-SM | Áo sơ mi` (FOUND)
  - `[14, 18)` **ATTR_SIZE**: `"sz s"` -> `S` (FOUND)
  - `[19, 30)` **ATTR_COLOR**: `"xanh la dam"` -> `Xanh rêu` (FOUND)
  - `[35, 47)` **NAME**: `"Tran Thi Mai"` -> `Tran Thi Mai` (FOUND)
  - `[52, 64)` **PHONE**: `"0903.888.999"` -> `0903888999` (FOUND)
  - `[69, 81)` **ADDR**: `"15 Le Loi Q1"` -> `15 Le Loi Q1` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-IND-0045 (test_independent | IND-012 | abbreviation)
- **Văn bản gốc:** `ad len don 3c khoac jean mau vang sz xl, d/c 204 Su Van Hanh, Q10, sdt 0703 998 877, hnay`
- **Spans (7):**
  - `[11, 13)` **QTY**: `"3c"` -> `3` (FOUND)
  - `[14, 24)` **ITEM**: `"khoac jean"` -> `AK-03 | Áo khoác denim` (FOUND)
  - `[25, 33)` **ATTR_COLOR**: `"mau vang"` -> `Vàng` (FOUND)
  - `[34, 39)` **ATTR_SIZE**: `"sz xl"` -> `XL` (FOUND)
  - `[45, 65)` **ADDR**: `"204 Su Van Hanh, Q10"` -> `204 Su Van Hanh, Q10` (FOUND)
  - `[71, 83)` **PHONE**: `"0703 998 877"` -> `0703998877` (FOUND)
  - `[85, 89)` **TIME**: `"hnay"` -> `hôm nay` (FOUND)
- **Trường MISSING:** NAME, PRICE_NOTE

## VOIE-IND-0064 (test_independent | IND-016 | abbreviation)
- **Văn bản gốc:** `ad len don 1c polo tuyền đen sz xl, đ/c 72 Trần Phú, Hà Đông, sđt 0907.333.444, trc 5h ch`
- **Spans (7):**
  - `[11, 13)` **QTY**: `"1c"` -> `1` (FOUND)
  - `[14, 18)` **ITEM**: `"polo"` -> `CAT-PL | Áo polo` (FOUND)
  - `[19, 28)` **ATTR_COLOR**: `"tuyền đen"` -> `Đen` (FOUND)
  - `[29, 34)` **ATTR_SIZE**: `"sz xl"` -> `XL` (FOUND)
  - `[40, 60)` **ADDR**: `"72 Trần Phú, Hà Đông"` -> `72 Trần Phú, Hà Đông` (FOUND)
  - `[66, 78)` **PHONE**: `"0907.333.444"` -> `0907333444` (FOUND)
  - `[80, 89)` **TIME**: `"trc 5h ch"` -> `trước 5h chiều` (FOUND)
- **Trường MISSING:** NAME, PRICE_NOTE

## VOIE-0401 (train | SCN-041 | missing_fields)
- **Văn bản gốc:** `Minh dat 2 chiec ao thun tay lo graphic xanh da troi, size freesize cho anh Minh`
- **Spans (5):**
  - `[9, 16)` **QTY**: `"2 chiec"` -> `2` (FOUND)
  - `[17, 39)` **ITEM**: `"ao thun tay lo graphic"` -> `AT-03 | Áo thun tay lỡ graphic` (FOUND)
  - `[40, 52)` **ATTR_COLOR**: `"xanh da troi"` -> `Xanh dương` (FOUND)
  - `[54, 67)` **ATTR_SIZE**: `"size freesize"` -> `FREESIZE` (FOUND)
  - `[72, 80)` **NAME**: `"anh Minh"` -> `anh Minh` (FOUND)
- **Trường MISSING:** PHONE, ADDR, TIME, PRICE_NOTE

## VOIE-0356 (train | SCN-036 | missing_fields)
- **Văn bản gốc:** `Minh dat 3 polo the thao nau dat, size 2xl cho chi Lan`
- **Spans (5):**
  - `[9, 10)` **QTY**: `"3"` -> `3` (FOUND)
  - `[11, 24)` **ITEM**: `"polo the thao"` -> `PL-03 | Áo polo thể thao` (FOUND)
  - `[25, 32)` **ATTR_COLOR**: `"nau dat"` -> `Nâu` (FOUND)
  - `[34, 42)` **ATTR_SIZE**: `"size 2xl"` -> `XXL` (FOUND)
  - `[47, 54)` **NAME**: `"chi Lan"` -> `chi Lan` (FOUND)
- **Trường MISSING:** PHONE, ADDR, TIME, PRICE_NOTE

## VOIE-IND-0065 (test_independent | IND-017 | missing_fields)
- **Văn bản gốc:** `Ad ơi check giúp áo thun tay lỡ xanh biển size s ship 315 Điện Biên Phủ, Thanh Khê, Đà Nẵng`
- **Spans (4):**
  - `[17, 31)` **ITEM**: `"áo thun tay lỡ"` -> `AT-03 | Áo thun tay lỡ graphic` (FOUND)
  - `[32, 41)` **ATTR_COLOR**: `"xanh biển"` -> `Xanh dương` (FOUND)
  - `[42, 48)` **ATTR_SIZE**: `"size s"` -> `S` (FOUND)
  - `[54, 91)` **ADDR**: `"315 Điện Biên Phủ, Thanh Khê, Đà Nẵng"` -> `315 Điện Biên Phủ, Thanh Khê, Đà Nẵng` (FOUND)
- **Trường MISSING:** QTY, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-IND-0080 (test_independent | IND-020 | missing_fields)
- **Văn bản gốc:** `Ad ơi check giúp ba lỗ gân hồng pastel size freesize ship 18 Lê Duẩn, Hải Châu`
- **Spans (4):**
  - `[17, 26)` **ITEM**: `"ba lỗ gân"` -> `BL-02 | Áo ba lỗ gân ôm` (FOUND)
  - `[27, 38)` **ATTR_COLOR**: `"hồng pastel"` -> `Hồng` (FOUND)
  - `[39, 52)` **ATTR_SIZE**: `"size freesize"` -> `FREESIZE` (FOUND)
  - `[58, 78)` **ADDR**: `"18 Lê Duẩn, Hải Châu"` -> `18 Lê Duẩn, Hải Châu` (FOUND)
- **Trường MISSING:** QTY, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-0451 (train | SCN-046 | ambiguous)
- **Văn bản gốc:** `Cho mình 5 chiếc bomber kaki xanh size 2xl, Bùi Minh Quân 0909.123.456`
- **Spans (6):**
  - `[9, 16)` **QTY**: `"5 chiếc"` -> `5` (FOUND)
  - `[17, 28)` **ITEM**: `"bomber kaki"` -> `AK-02 | Áo khoác bomber kaki` (FOUND)
  - `[29, 33)` **ATTR_COLOR**: `"xanh"` -> `AMBIGUOUS_COLOR` (AMBIGUOUS)
  - `[34, 42)` **ATTR_SIZE**: `"size 2xl"` -> `XXL` (FOUND)
  - `[44, 57)` **NAME**: `"Bùi Minh Quân"` -> `Bùi Minh Quân` (FOUND)
  - `[58, 70)` **PHONE**: `"0909.123.456"` -> `0909123456` (FOUND)
- **Trường MISSING:** ADDR, TIME, PRICE_NOTE

## VOIE-0461 (train | SCN-047 | ambiguous)
- **Văn bản gốc:** `Dat 5 cai polo mau trang co vua toi 82 Tran Hung Dao, Q5`
- **Spans (5):**
  - `[4, 9)` **QTY**: `"5 cai"` -> `5` (FOUND)
  - `[10, 14)` **ITEM**: `"polo"` -> `CAT-PL | Áo polo` (FOUND)
  - `[15, 24)` **ATTR_COLOR**: `"mau trang"` -> `Trắng` (FOUND)
  - `[25, 31)` **ATTR_SIZE**: `"co vua"` -> `AMBIGUOUS_SIZE` (AMBIGUOUS)
  - `[36, 56)` **ADDR**: `"82 Tran Hung Dao, Q5"` -> `82 Tran Hung Dao, Q5` (FOUND)
- **Trường MISSING:** NAME, PHONE, TIME, PRICE_NOTE

## VOIE-IND-0081 (test_independent | IND-021 | ambiguous)
- **Văn bản gốc:** `Shop ơi gói giúp 4 cái áo xanh than giao 45 Nguyễn Thị Minh Khai, Nha Trang`
- **Spans (4):**
  - `[17, 18)` **QTY**: `"4"` -> `4` (FOUND)
  - `[19, 25)` **ITEM**: `"cái áo"` -> `AMBIGUOUS_ITEM` (AMBIGUOUS)
  - `[26, 35)` **ATTR_COLOR**: `"xanh than"` -> `Xanh navy` (FOUND)
  - `[41, 75)` **ADDR**: `"45 Nguyễn Thị Minh Khai, Nha Trang"` -> `45 Nguyễn Thị Minh Khai, Nha Trang` (FOUND)
- **Trường MISSING:** ATTR_SIZE, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-IND-0092 (test_independent | IND-023 | ambiguous)
- **Văn bản gốc:** `Shop ơi gói giúp bốn cái cái áo xanh navy giao 72 Trần Phú, Hà Đông`
- **Spans (4):**
  - `[17, 24)` **QTY**: `"bốn cái"` -> `4` (FOUND)
  - `[25, 31)` **ITEM**: `"cái áo"` -> `AMBIGUOUS_ITEM` (AMBIGUOUS)
  - `[32, 41)` **ATTR_COLOR**: `"xanh navy"` -> `Xanh navy` (FOUND)
  - `[47, 67)` **ADDR**: `"72 Trần Phú, Hà Đông"` -> `72 Trần Phú, Hà Đông` (FOUND)
- **Trường MISSING:** ATTR_SIZE, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-0511 (train | SCN-052 | out_of_catalog)
- **Văn bản gốc:** `Shop co ban 5 chiec chan vay mau nau co l giao 412 Cach Mang Thang 8, Q3 khong a?`
- **Spans (5):**
  - `[12, 19)` **QTY**: `"5 chiec"` -> `5` (FOUND)
  - `[20, 28)` **ITEM**: `"chan vay"` -> `OUT_OF_CATALOG` (OUT_OF_CATALOG)
  - `[29, 36)` **ATTR_COLOR**: `"mau nau"` -> `Nâu` (FOUND)
  - `[37, 41)` **ATTR_SIZE**: `"co l"` -> `L` (FOUND)
  - `[47, 72)` **ADDR**: `"412 Cach Mang Thang 8, Q3"` -> `412 Cach Mang Thang 8, Q3` (FOUND)
- **Trường MISSING:** NAME, PHONE, TIME, PRICE_NOTE

## VOIE-0481 (val | SCN-049 | out_of_catalog)
- **Văn bản gốc:** `Shop co ban 4 chiec tui tote mau trang co m giao 33 Nguyen Van Cu, Q1 khong a?`
- **Spans (5):**
  - `[12, 19)` **QTY**: `"4 chiec"` -> `4` (FOUND)
  - `[20, 28)` **ITEM**: `"tui tote"` -> `OUT_OF_CATALOG` (OUT_OF_CATALOG)
  - `[29, 38)` **ATTR_COLOR**: `"mau trang"` -> `Trắng` (FOUND)
  - `[39, 43)` **ATTR_SIZE**: `"co m"` -> `M` (FOUND)
  - `[49, 69)` **ADDR**: `"33 Nguyen Van Cu, Q1"` -> `33 Nguyen Van Cu, Q1` (FOUND)
- **Trường MISSING:** NAME, PHONE, TIME, PRICE_NOTE

## VOIE-IND-0093 (test_independent | IND-024 | out_of_catalog)
- **Văn bản gốc:** `Bên mình có ba cái giày thể thao màu hồng gửi 11 Phan Chu Trinh, Đà Lạt không?`
- **Spans (4):**
  - `[12, 18)` **QTY**: `"ba cái"` -> `3` (FOUND)
  - `[19, 32)` **ITEM**: `"giày thể thao"` -> `OUT_OF_CATALOG` (OUT_OF_CATALOG)
  - `[33, 41)` **ATTR_COLOR**: `"màu hồng"` -> `Hồng` (FOUND)
  - `[46, 71)` **ADDR**: `"11 Phan Chu Trinh, Đà Lạt"` -> `11 Phan Chu Trinh, Đà Lạt` (FOUND)
- **Trường MISSING:** ATTR_SIZE, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-IND-0104 (test_independent | IND-026 | out_of_catalog)
- **Văn bản gốc:** `Bên mình có hai cái balo tím than gửi 11 Phan Chu Trinh, Đà Lạt không?`
- **Spans (4):**
  - `[12, 19)` **QTY**: `"hai cái"` -> `2` (FOUND)
  - `[20, 24)` **ITEM**: `"balo"` -> `OUT_OF_CATALOG` (OUT_OF_CATALOG)
  - `[25, 33)` **ATTR_COLOR**: `"tím than"` -> `Xanh navy` (FOUND)
  - `[38, 63)` **ADDR**: `"11 Phan Chu Trinh, Đà Lạt"` -> `11 Phan Chu Trinh, Đà Lạt` (FOUND)
- **Trường MISSING:** ATTR_SIZE, NAME, PHONE, TIME, PRICE_NOTE

## VOIE-0551 (train | SCN-056 | typo)
- **Văn bản gốc:** `cho mh 5 chiếc áo có cổ poloo đenn cỡ m, em Hà 0918 222 333, 82 Trần Hưng Đạo, Q5`
- **Spans (7):**
  - `[7, 14)` **QTY**: `"5 chiếc"` -> `5` (FOUND)
  - `[15, 29)` **ITEM**: `"áo có cổ poloo"` -> `CAT-PL | Áo polo` (FOUND)
  - `[30, 34)` **ATTR_COLOR**: `"đenn"` -> `Đen` (FOUND)
  - `[35, 39)` **ATTR_SIZE**: `"cỡ m"` -> `M` (FOUND)
  - `[41, 46)` **NAME**: `"em Hà"` -> `em Hà` (FOUND)
  - `[47, 59)` **PHONE**: `"0918 222 333"` -> `0918222333` (FOUND)
  - `[61, 81)` **ADDR**: `"82 Trần Hưng Đạo, Q5"` -> `82 Trần Hưng Đạo, Q5` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-0531 (val | SCN-054 | typo)
- **Văn bản gốc:** `cho mh 1 hoddie kem sie m, Nguyen Van An 0912345678, 12A Phan Xich Long, Phu Nhuan`
- **Spans (7):**
  - `[7, 8)` **QTY**: `"1"` -> `1` (FOUND)
  - `[9, 15)` **ITEM**: `"hoddie"` -> `CAT-HD | Áo hoodie` (FOUND)
  - `[16, 19)` **ATTR_COLOR**: `"kem"` -> `Be / Kem` (FOUND)
  - `[20, 25)` **ATTR_SIZE**: `"sie m"` -> `M` (FOUND)
  - `[27, 40)` **NAME**: `"Nguyen Van An"` -> `Nguyen Van An` (FOUND)
  - `[41, 51)` **PHONE**: `"0912345678"` -> `0912345678` (FOUND)
  - `[53, 82)` **ADDR**: `"12A Phan Xich Long, Phu Nhuan"` -> `12A Phan Xich Long, Phu Nhuan` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-IND-0105 (test_independent | IND-027 | typo)
- **Văn bản gốc:** `gui cho em 4 lenn co lo mau denn size s, Phan Thi Dieu 0356-789-012 o 204 Su Van Hanh, Q10`
- **Spans (7):**
  - `[11, 12)` **QTY**: `"4"` -> `4` (FOUND)
  - `[13, 23)` **ITEM**: `"lenn co lo"` -> `SW-02 | Áo len cổ lọ` (FOUND)
  - `[24, 32)` **ATTR_COLOR**: `"mau denn"` -> `Đen` (FOUND)
  - `[33, 39)` **ATTR_SIZE**: `"size s"` -> `S` (FOUND)
  - `[41, 54)` **NAME**: `"Phan Thi Dieu"` -> `Phan Thi Dieu` (FOUND)
  - `[55, 67)` **PHONE**: `"0356-789-012"` -> `0356789012` (FOUND)
  - `[70, 90)` **ADDR**: `"204 Su Van Hanh, Q10"` -> `204 Su Van Hanh, Q10` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-IND-0112 (test_independent | IND-028 | typo)
- **Văn bản gốc:** `gui cho em 2 cai ao khaoac bomber mauu hong co m, em Phuc 0966554433 o 72 Tran Phu, Ha Dong`
- **Spans (7):**
  - `[11, 16)` **QTY**: `"2 cai"` -> `2` (FOUND)
  - `[17, 33)` **ITEM**: `"ao khaoac bomber"` -> `AK-02 | Áo khoác bomber kaki` (FOUND)
  - `[34, 43)` **ATTR_COLOR**: `"mauu hong"` -> `Hồng` (FOUND)
  - `[44, 48)` **ATTR_SIZE**: `"co m"` -> `M` (FOUND)
  - `[50, 57)` **NAME**: `"em Phuc"` -> `em Phuc` (FOUND)
  - `[58, 68)` **PHONE**: `"0966554433"` -> `0966554433` (FOUND)
  - `[71, 91)` **ADDR**: `"72 Tran Phu, Ha Dong"` -> `72 Tran Phu, Ha Dong` (FOUND)
- **Trường MISSING:** TIME, PRICE_NOTE

## VOIE-0561 (train | SCN-057 | price_note)
- **Văn bản gốc:** `Đặt năm cái hoddie loại 199k xanh da trời size s, Nguyễn Văn An 0987 654 321, 105 Cầu Giấy, Hà Nội`
- **Spans (8):**
  - `[4, 11)` **QTY**: `"năm cái"` -> `5` (FOUND)
  - `[12, 18)` **ITEM**: `"hoddie"` -> `CAT-HD | Áo hoodie` (FOUND)
  - `[24, 28)` **PRICE_NOTE**: `"199k"` -> `199000 VND` (FOUND)
  - `[29, 41)` **ATTR_COLOR**: `"xanh da trời"` -> `Xanh dương` (FOUND)
  - `[42, 48)` **ATTR_SIZE**: `"size s"` -> `S` (FOUND)
  - `[50, 63)` **NAME**: `"Nguyễn Văn An"` -> `Nguyễn Văn An` (FOUND)
  - `[64, 76)` **PHONE**: `"0987 654 321"` -> `0987654321` (FOUND)
  - `[78, 98)` **ADDR**: `"105 Cầu Giấy, Hà Nội"` -> `105 Cầu Giấy, Hà Nội` (FOUND)
- **Trường MISSING:** TIME

## VOIE-0571 (val | SCN-058 | price_note)
- **Văn bản gốc:** `Đặt ba cái áo khoác bomber kaki loại 185.000đ trắng size xl, Bùi Minh Quân 0903.888.999, 76 Lý Thường Kiệt, Hoàn Kiếm`
- **Spans (8):**
  - `[4, 10)` **QTY**: `"ba cái"` -> `3` (FOUND)
  - `[11, 31)` **ITEM**: `"áo khoác bomber kaki"` -> `AK-02 | Áo khoác bomber kaki` (FOUND)
  - `[37, 45)` **PRICE_NOTE**: `"185.000đ"` -> `185000 VND` (FOUND)
  - `[46, 51)` **ATTR_COLOR**: `"trắng"` -> `Trắng` (FOUND)
  - `[52, 59)` **ATTR_SIZE**: `"size xl"` -> `XL` (FOUND)
  - `[61, 74)` **NAME**: `"Bùi Minh Quân"` -> `Bùi Minh Quân` (FOUND)
  - `[75, 87)` **PHONE**: `"0903.888.999"` -> `0903888999` (FOUND)
  - `[89, 117)` **ADDR**: `"76 Lý Thường Kiệt, Hoàn Kiếm"` -> `76 Lý Thường Kiệt, Hoàn Kiếm` (FOUND)
- **Trường MISSING:** TIME

## VOIE-IND-0113 (test_independent | IND-029 | price_note)
- **Văn bản gốc:** `Cho chị lấy mẫu 250k: 5 áo sweater nỉ chui đầu màu đen size xxl, 21B Võ Văn Tần, Q3, 0907.333.444`
- **Spans (7):**
  - `[16, 20)` **PRICE_NOTE**: `"250k"` -> `250000 VND` (FOUND)
  - `[22, 23)` **QTY**: `"5"` -> `5` (FOUND)
  - `[24, 46)` **ITEM**: `"áo sweater nỉ chui đầu"` -> `SW-01 | Áo sweater nỉ chui đầu` (FOUND)
  - `[47, 54)` **ATTR_COLOR**: `"màu đen"` -> `Đen` (FOUND)
  - `[55, 63)` **ATTR_SIZE**: `"size xxl"` -> `XXL` (FOUND)
  - `[65, 83)` **ADDR**: `"21B Võ Văn Tần, Q3"` -> `21B Võ Văn Tần, Q3` (FOUND)
  - `[85, 97)` **PHONE**: `"0907.333.444"` -> `0907333444` (FOUND)
- **Trường MISSING:** NAME, TIME

## VOIE-IND-0120 (test_independent | IND-030 | price_note)
- **Văn bản gốc:** `Cho chị lấy mẫu 290k: 5 chiếc áo polo thể thao xanh da trời size l, 21B Võ Văn Tần, Q3, 0966554433`
- **Spans (7):**
  - `[16, 20)` **PRICE_NOTE**: `"290k"` -> `290000 VND` (FOUND)
  - `[22, 29)` **QTY**: `"5 chiếc"` -> `5` (FOUND)
  - `[30, 46)` **ITEM**: `"áo polo thể thao"` -> `PL-03 | Áo polo thể thao` (FOUND)
  - `[47, 59)` **ATTR_COLOR**: `"xanh da trời"` -> `Xanh dương` (FOUND)
  - `[60, 66)` **ATTR_SIZE**: `"size l"` -> `L` (FOUND)
  - `[68, 86)` **ADDR**: `"21B Võ Văn Tần, Q3"` -> `21B Võ Văn Tần, Q3` (FOUND)
  - `[88, 98)` **PHONE**: `"0966554433"` -> `0966554433` (FOUND)
- **Trường MISSING:** NAME, TIME
