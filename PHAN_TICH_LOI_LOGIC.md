# BÀI 3: ĐỌC HIỂU & DÒ LỖI - PHÂN TÍCH TOÀN DIỆN CÁC LỖI LOGIC VÀ ĐIỂM YẾU DƯỚI GÓC NHÌN LẬP TRÌNH PHÒNG THỦ (DEFENSIVE PROGRAMMING)

---

## 1. Bối cảnh nghiệp vụ & Đoạn mã nguồn ban đầu

Trong kiến trúc ứng dụng tích hợp Trí tuệ nhân tạo (AI Agent / Function Calling) với Spring AI, lập trình viên tập sự tại **R-Hotels** đã triển khai phương thức Tool để AI tra cứu phòng trống như sau:

```java
@Service
public class BookingService {
 
    @Tool(description = "Kiểm tra phòng trống khách sạn")
    public String getRoomAvailability(String checkIn, String checkOut, String roomType) {
        // Thực thi kiểm tra database
        LocalDate start = LocalDate.parse(checkIn);
        LocalDate end = LocalDate.parse(checkOut);
 
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("Ngày nhận phòng không thể sau ngày trả phòng.");
        }
 
        // Logic giả lập truy vấn database
        boolean isAvailable = "Deluxe".equalsIgnoreCase(roomType);
        return isAvailable ? "Còn phòng trống" : "Hết phòng";
    }
}
```

### Hiện tượng lỗi thực tế:
Khi đưa vào vận hành thực tế, hệ thống liên tục gặp sự cố **HTTP 500 Internal Server Error**, làm gián đoạn toàn bộ phiên hội thoại giữa khách hàng và Chatbot AI.

---

## 2. Bảng tổng hợp ma trận lỗ hổng (Vulnerability Matrix)

| STT | Lỗ hổng / Điểm yếu | Tác nhân kích hoạt | Loại lỗi / Exception | Mức độ nghiêm trọng | Hậu quả hệ thống |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1** | **Unchecked Nullability** | Khách hàng cung cấp thiếu thông tin; LLM truyền `null` | `NullPointerException` | **CRITICAL** | Crash ngay lập tức tại tầng service, HTTP 500 |
| **2** | **Fragile Date Parsing** | Khách hàng chat ngày dạng tự do ("15-07-2026", "hôm nay"); LLM hallucination | `DateTimeParseException` | **CRITICAL** | Crash luồng xử lý do sai định dạng ISO-8601 |
| **3** | **Violating Tool Protocol** | LLM truyền `start > end`; code chủ động `throw Exception` | `IllegalArgumentException` | **CRITICAL** | Đứt gãy luồng Spring AI Agent, ngắt phiên hội thoại |
| **4** | **Weak Parameter Schema** | Dùng các tham số nguyên thủy `String` thô, không có mô tả định dạng | **Hallucination Trigger** | **HIGH** | Spring AI sinh JSON Schema lỏng lẻo, AI không biết format chuẩn |
| **5** | **Incomplete Business Logic** | Đặt phòng quá khứ, đặt `checkIn == checkOut`, đặt quá 30 ngày | **Business Rule Bypass** | **HIGH** | Lọt dữ liệu rác vào hệ thống hoặc từ chối sai nghiệp vụ |
| **6** | **Unstructured Response** | Trả về chuỗi String thô `"Còn phòng trống"` / `"Hết phòng"` | **Information Loss** | **MEDIUM** | AI không có dữ liệu có cấu trúc để tính giá tiền, gợi ý phòng |

---

## 3. Phân tích chuyên sâu từng lỗi logic & Điểm yếu chí tử

### 3.1. Lỗi 1: Nguy cơ `NullPointerException` (NPE) do thiếu kiểm soát Nullability
- **Nguyên nhân gốc rễ**: 
  - Khác với API REST truyền thống do Frontend có form validate gửi lên, tham số của Tool Calling được trích xuất bởi Mô hình ngôn ngữ lớn (LLM) từ câu chat phi cấu trúc của người dùng.
  - Khi khách hàng nhắn: *"Tôi muốn tìm phòng Deluxe từ ngày 20/08/2026"*, khách chưa cung cấp ngày trả phòng (`checkOut`). LLM khi ánh xạ vào Function Signature sẽ truyền `checkOut = null` (hoặc `checkIn = null`, `roomType = null` nếu khách chỉ hỏi chung chung).
- **Điểm phát nổ**:
  ```java
  LocalDate start = LocalDate.parse(checkIn);  // Bắn NullPointerException nếu checkIn == null
  LocalDate end = LocalDate.parse(checkOut);   // Bắn NullPointerException nếu checkOut == null
  ```
- **Hậu quả**: Phương thức `LocalDate.parse(null)` không chấp nhận tham số null, lập tức ném ra runtime exception chưa được kiểm soát, làm sập request.

---

### 3.2. Lỗi 2: Lỗi phân tích cú pháp ngày tháng (`DateTimeParseException`)
- **Nguyên nhân gốc rễ**:
  - `LocalDate.parse(CharSequence text)` mặc định trong Java chỉ chấp nhận chuỗi tuân thủ định dạng chuẩn **ISO-8601** (`YYYY-MM-DD`, ví dụ: `2026-08-20`).
  - Trong thực tế, LLM có thể truyền các chuỗi như:
    - Định dạng ngày Việt Nam: `"20/08/2026"` hoặc `"20-08-2026"`.
    - Định dạng Mỹ: `"08/20/2026"`.
    - Chuỗi ngôn ngữ tự nhiên: `"hôm nay"`, `"ngày mai"`, `"next Friday"`.
    - Ngày không có thực trên lịch: `"2026-02-30"`, `"2026-13-45"`.
- **Điểm phát nổ**:
  - Khi gặp chuỗi không khớp ISO-8601, `LocalDate.parse()` lập tức ném `DateTimeParseException`.
  - Đoạn code gốc **hoàn toàn không có tầng tiền kiểm tra (Pre-validation bằng Regex)** và **không có khối try-catch** để xử lý êm đẹp lỗi này.

---

### 3.3. Lỗi 3: Ngắt luồng hội thoại do ném Exception trực tiếp (Vi phạm nguyên lý Agentic Tool Protocol)
- **Nguyên nhân gốc rễ**:
  - Lập trình viên viết:
    ```java
    if (start.isAfter(end)) {
        throw new IllegalArgumentException("Ngày nhận phòng không thể sau ngày trả phòng.");
    }
    ```
- **Phân tích cơ chế hoạt động của Spring AI / ReAct Pattern**:
  1. **User Prompt** -> Gửi đến LLM.
  2. **LLM Reasoning** -> Quyết định gọi Tool `getRoomAvailability`.
  3. **Spring AI Engine Execution** -> Thực thi phương thức Java của Tool.
  4. **Tool Result (Observation)** -> Trả kết quả về cho LLM đọc để LLM suy luận bước tiếp theo.
- **Tại sao ném Exception là sai lầm nghiêm trọng?**:
  - Khi Tool ném `IllegalArgumentException`, ngoại lệ này không được chuyển hóa thành kết quả quan sát (Observation) cho AI, mà văng thẳng ra ngoài tầng điều khiển của Spring Boot, biến thành lỗi **HTTP 500**.
  - Luồng hội thoại bị hủy ngay lập tức. Người dùng nhìn thấy thông báo lỗi hệ thống chung chung ("Internal Server Error").
  - **Mất khả năng Tự phục hồi (Self-Correction)**: Đáng lẽ Tool phải trả về kết quả lỗi dạng dữ liệu `{ isSuccess: false, message: "Ngày nhận phòng phải trước ngày trả phòng" }`. Khi đó, AI đọc được thông báo này và sẽ tự động phản hồi lại người dùng: *"Dạ em thấy ngày nhận phòng đang muộn hơn ngày trả phòng, quý khách vui lòng kiểm tra lại giúp em ạ!"*.

---

### 3.4. Lỗi 4: Sử dụng tham số nguyên thủy (Raw Strings) dẫn đến JSON Schema lỏng lẻo
- **Nguyên nhân gốc rễ**:
  ```java
  @Tool(description = "Kiểm tra phòng trống khách sạn")
  public String getRoomAvailability(String checkIn, String checkOut, String roomType)
  ```
- **Hạn chế của việc dùng tham số String thô**:
  - Spring AI khi quét phương thức này sẽ tự động sinh một JSON Schema tối thiểu:
    ```json
    {
      "type": "object",
      "properties": {
        "checkIn": { "type": "string" },
        "checkOut": { "type": "string" },
        "roomType": { "type": "string" }
      },
      "required": ["checkIn", "checkOut", "roomType"]
    }
    ```
  - Schema này **không có mô tả chi tiết** (`description`), **không có định dạng mẫu** (`format: YYYY-MM-DD`), **không có danh sách gợi ý** (`Deluxe, Standard, Suite...`).
  - Hệ quả: LLM không có đủ context để biết định dạng ngày tháng mà backend kỳ vọng, làm tăng tỷ lệ **LLM Hallucination** (ảo tưởng định dạng tham số) lên rất cao.

---

### 3.5. Lỗi 5: Lỗ hổng logic nghiệp vụ ngày tháng & đặt phòng (Business Logic Flaws)
Đoạn mã chỉ kiểm tra duy nhất một điều kiện `if (start.isAfter(end))` và bỏ qua hàng loạt quy tắc nghiệp vụ khách sạn thiết yếu:
1. **Bỏ sót trường hợp `start.isEqual(end)`**:
   - Nếu khách nhận phòng ngày `2026-08-20` và trả phòng cùng ngày `2026-08-20`, `start.isAfter(end)` trả về `false`.
   - Hệ thống bỏ qua và tiếp tục kiểm tra phòng, mặc dù quy tắc đặt phòng khách sạn qua đêm bắt buộc thời gian lưu trú tối thiểu là 1 đêm (`end.isAfter(start)`).
2. **Không kiểm tra ngày trong quá khứ**:
   - Nếu khách hoặc AI vô tình truyền ngày `2020-01-01` đến `2020-01-05`, điều kiện `start.isAfter(end)` không bắt được.
   - Hệ thống vẫn báo "Còn phòng trống" cho một khoảng thời gian trong quá khứ.
3. **Không giới hạn khoảng thời gian lưu trú hợp lý**:
   - Cho phép đặt phòng với khoảng thời gian bất thường (ví dụ: 10 năm), gây sai lệch dữ liệu tính toán giá tiền.
4. **Không kiểm tra tính hợp lệ của `roomType`**:
   - Nếu khách truyền một loại phòng không tồn tại (ví dụ: `"PresidentialVilla"`), phương thức chỉ so sánh `"Deluxe".equalsIgnoreCase(roomType)` và trả về `"Hết phòng"`.
   - Điều này làm người dùng hiểu nhầm rằng khách sạn có loại phòng đó nhưng hiện tại đang hết, thay vì thông báo rằng khách sạn không cung cấp loại phòng này.

---

### 3.6. Lỗi 6: Dữ liệu trả về nghèo nàn, thiếu cấu trúc (Unstructured Raw String)
- **Vấn đề**: Phương thức trả về kiểu `String` thô (`"Còn phòng trống"` hoặc `"Hết phòng"`).
- **Hạn chế**:
  - LLM không nhận được các thông tin quan trọng có cấu trúc như: cờ thành công (`isSuccess`), đơn giá mỗi đêm (`pricePerNight`), tổng số đêm lưu trú, tổng tiền dự kiến, hoặc danh sách phòng thay thế khi hết phòng.
  - Không phân biệt được trạng thái **"Lỗi tham số đầu vào"** với trạng thái **"Truy vấn thành công nhưng hết phòng"**.

---

## 4. Kết luận

Đoạn mã của lập trình viên tập sự vi phạm nghiêm trọng các nguyên tắc cốt lõi của **Lập trình phòng thủ (Defensive Programming)** trong môi trường AI Tool Calling:
1. **Không tin tưởng dữ liệu đầu vào (Never Trust LLM Inputs)**: Dữ liệu từ AI luôn có nguy cơ bị `null`, sai format, hoặc sai logic.
2. **Không kiểm soát biên ngoại lệ (Failure to Contain Exceptions)**: Để ngoại lệ văng tự do làm sập toàn bộ hệ thống API.
3. **Thiếu phản hồi ngữ nghĩa có cấu trúc (Lack of Semantic Structured Feedback)**: Không hỗ trợ AI hiểu ngữ cảnh để thực hiện cơ chế tự sửa sai (Self-Correction).
