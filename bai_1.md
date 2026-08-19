# BÀI 1: Phân tích & Lựa chọn - Thiết kế mô tả Tool (Metadata Description) tối ưu

---

## Khung làm bài của sinh viên

### Phương án lựa chọn: **Phương án B (Mô tả chi tiết và tường minh)**

---

## 1. Phân tích phương án chọn (Phương án B)

Trong kiến trúc **Function Calling / Tool Calling** của Spring AI, `description` (trong `@Description` hoặc `@Tool(description = "...")`) đóng vai trò là **siêu dữ liệu nghiệp vụ (Semantic Metadata)** được gửi trực tiếp tới mô hình ngôn ngữ lớn (LLM) trong schema định nghĩa công cụ (Tools Prompt). LLM hoàn toàn dựa vào mô tả này để phân tích ngữ cảnh người dùng, quyết định kích hoạt công cụ (Tool Selection) và bóc tách dữ liệu từ văn bản tự nhiên sang các tham số đầu vào (Parameter Extraction).

**Phương án B là thiết kế tối ưu nhất vì đáp ứng trọn vẹn 4 tiêu chuẩn vàng trong thiết kế Tool Metadata:**

1. **Xác định rõ ràng mục đích nghiệp vụ (Business Intent Clarity):**
   - Phân định ranh giới chức năng rõ ràng giữa 2 công cụ: `getRoomAvailability` dùng để *kiểm tra trạng thái còn phòng và lấy đơn giá*, trong khi `calculateTotalPrice` dùng để *tính toán tổng chi phí lưu trú thực tế*.
   - Giúp LLM định tuyến chính xác (Accurate Routing), tránh tình trạng gọi nhầm hàm hoặc lưỡng lự khi người dùng hỏi các câu mang ý nghĩa kết hợp.

2. **Quy chuẩn hóa định dạng tham số (Explicit Parameter Formatting & Examples):**
   - Với `getRoomAvailability`, mô tả chỉ rõ định dạng thời gian `yyyy-MM-dd` cho `checkInDate` và `checkOutDate`. Điều này hướng dẫn LLM chuẩn hóa mọi dạng diễn đạt ngày của người dùng (ví dụ: *"ngày mai"*, *"18/08/2026"*, *"Aug 18, 2026"*) về đúng định dạng chuẩn hệ thống trước khi nạp vào DTO `RoomCheckRequest`, triệt tiêu hoàn toàn lỗi parse thời gian (`DateTimeParseException`).
   - Cung cấp ví dụ thực tế cho `roomType` (ví dụ: `Deluxe`, `Standard`), giúp LLM dễ dàng phân loại và ánh xạ từ khóa của người dùng vào danh mục phòng chuẩn của khách sạn.

3. **Thiết lập tiền điều kiện và ràng buộc logic (Preconditions & Constraints):**
   - Với `calculateTotalPrice`, mô tả thiết lập rõ ràng tiền điều kiện: *"chỉ được gọi sau khi đã xác định được loại phòng và tổng số ngày lưu trú thực tế của khách hàng (numberOfDays, phải lớn hơn 0)"*.
   - Ràng buộc này ngăn chặn LLM thực hiện hành vi gọi công cụ bừa bãi (Premature Tool Calling), tránh việc LLM tự suy diễn hoặc bịa đặt (Hallucination) số ngày ở khi khách hàng chưa cung cấp đầy đủ thông tin.

4. **Mô tả rõ ràng dữ liệu đầu ra (Output Specification):**
   - Mô tả nêu rõ: *"Trả về trạng thái và đơn giá mỗi đêm"*, giúp LLM hiểu được ngữ cảnh dữ liệu sẽ nhận được sau khi tool thực thi, từ đó tổng hợp câu trả lời mượt mà cho khách hàng hoặc tận dụng thông tin đơn giá để chuyển tiếp sang bước tính toán tiếp theo.

---

## 2. Phân tích các phương án loại trừ

### ❌ Phương án A (Mô tả tối giản)
```java
// getRoomAvailability: "Check phòng trống khách sạn"
// calculateTotalPrice: "Tính toán giá tiền phòng"
```

* **Mơ hồ ngữ nghĩa (Semantic Ambiguity & Intent Collision):** Cả hai mô tả đều quá ngắn và có vùng chồng lấn về ngữ nghĩa. Khi người dùng hỏi: *"Tôi muốn biết giá phòng Deluxe từ ngày 20/08 đến 25/08"*, LLM rất dễ nhầm lẫn không biết nên gọi `getRoomAvailability` (để xem có phòng không) hay `calculateTotalPrice` (để lấy giá), dẫn đến gọi sai công cụ.
* **Thiếu chỉ dẫn định dạng tham số (Parameter Format Inconsistency):** Không có hướng dẫn về định dạng ngày tháng hay loại phòng. LLM có thể truyền chuỗi ngày theo định dạng tự do (`20-08-2026`, `2026/08/20`, `20 tháng 8`), khiến tầng Controller/Service trong Spring Boot ném ngoại lệ khi parse dữ liệu vào `LocalDate`/`Date`.
* **Nguy cơ kích hoạt sai luồng và ảo giác (Tool Hallucination):** Không có ràng buộc thứ tự và giá trị tham số, LLM có thể tự ý gán `numberOfDays = 1` hoặc truyền giá trị rỗng/âm khi gọi `calculateTotalPrice`.

---

### ❌ Phương án C (Mô tả kỹ thuật nội bộ)
```java
// getRoomAvailability: "Thực thi phương thức getRoomAvailability từ class BookingService, kết nối tới bảng room_status trong MySQL DB qua JPA để đếm số bản ghi thỏa mãn điều kiện checkin và checkout."
// calculateTotalPrice: "Gọi hàm calculateTotalPrice nhận vào String roomType và int numberOfDays, trả về kiểu double đại diện cho tích của đơn giá phòng nhân với số ngày."
```

* **Rò rỉ chi tiết triển khai tầng Backend (Implementation Detail Leakage):** LLM là mô hình ngôn ngữ làm việc ở tầng giao tiếp logic (Semantic Layer). Nó không hề tương tác trực tiếp với `BookingService`, `JPA` hay `MySQL DB`. Việc đưa tên class, tên bảng CSDL vào mô tả tool là hoàn toàn vô nghĩa đối với LLM.
* **Lãng phí Context Window & Gây nhiễu thông tin (Token Bloat & Semantic Noise):** Những thông tin kỹ thuật nội bộ này chiếm dụng độ dài cửa sổ ngữ cảnh (Context Window) và làm loãng mục đích nghiệp vụ cốt lõi của công cụ. Thậm chí có thể khiến LLM hiểu nhầm rằng nó cần sinh câu lệnh SQL hoặc xử lý các logic hạ tầng.
* **Không giải quyết được bài toán chuẩn hóa dữ liệu đầu vào:** Mặc dù liệt kê kiểu dữ liệu Java (`String`, `int`, `double`), nhưng schema JSON đã tự động mô tả các kiểu này. Phương án C lại bỏ sót hoàn toàn các quy chuẩn nghiệp vụ thiết yếu (như định dạng chuỗi ngày `yyyy-MM-dd`, các giá trị enum hợp lệ, điều kiện `numberOfDays > 0`), khiến rủi ro trích xuất tham số sai lệch vẫn tồn tại nguyên vẹn.

---

## 3. Bảng tổng hợp so sánh

| Tiêu chí so sánh | Phương án A (Tối giản) | Phương án B (Tối ưu - ĐƯỢC CHỌN) | Phương án C (Kỹ thuật nội bộ) |
| :--- | :--- | :--- | :--- |
| **Độ rõ ràng nghiệp vụ** | ❌ Kém, dễ gây nhầm lẫn | ✅ Rõ ràng, phân tách ranh giới mạch lạc | ⚠️ Bị phân tán bởi chi tiết kỹ thuật |
| **Hướng dẫn định dạng tham số** | ❌ Không có (dễ lỗi format) | ✅ Đầy đủ format (`yyyy-MM-dd`), ví dụ cụ thể | ❌ Chỉ nêu kiểu dữ liệu Java thừa thãi |
| **Kiểm soát thứ tự & ràng buộc** | ❌ Không có ràng buộc | ✅ Có tiền điều kiện và ràng buộc logic | ❌ Không có ràng buộc nghiệp vụ |
| **Tối ưu Token & Context LLM** | ⚠️ Ngắn nhưng thiếu thông tin | ✅ Tối ưu, tập trung vào Semantic Metadata | ❌ Lãng phí Token cho chi tiết nội bộ |
| **Độ tin cậy khi thực thi Tool** | ❌ Thấp (Dễ lỗi runtime, sai intent) | ✅ Rất cao (Đúng intent, đúng schema) | ⚠️ Trung bình (Dễ lỗi format dữ liệu) |
