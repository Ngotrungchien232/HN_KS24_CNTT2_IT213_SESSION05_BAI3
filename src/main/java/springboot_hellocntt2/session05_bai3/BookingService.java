package springboot_hellocntt2.session05_bai3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Service thực thi Function/Tool kiểm tra phòng trống cho AI Agent.
 * Áp dụng triệt để nguyên lý Defensive Programming (Lập trình phòng thủ):
 * - Không ném Exception làm crash luồng chat của Spring AI
 * - Validate chặt chẽ tham số đầu vào (Null, Blank, Regex, Logic ngày tháng, Domain logic)
 * - Trả về phản hồi có cấu trúc kèm thông điệp rõ ràng giúp LLM thực hiện Self-Correction
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    // Regex kiểm tra cấu trúc ngày YYYY-MM-DD trước khi parse
    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    // Bảng giá niêm yết giả lập cho các loại phòng (VNĐ/đêm)
    private static final Map<String, Double> ROOM_PRICING = Map.of(
            "STANDARD", 800_000.0,
            "SUPERIOR", 1_100_000.0,
            "DELUXE", 1_500_000.0,
            "SUITE", 2_500_000.0
    );

    /**
     * Tool kiểm tra phòng trống khách sạn theo loại phòng và khoảng thời gian.
     *
     * @param request Đối tượng đóng gói tham số đầu vào với JSON Schema do Spring AI tạo ra
     * @return RoomCheckResponse chứa cờ trạng thái, kết quả sẵn có, đơn giá và thông điệp chi tiết
     */
    @Tool(description = "Kiểm tra tình trạng phòng trống và đơn giá của khách sạn R-Hotels theo khoảng thời gian nhận/trả phòng và loại phòng.")
    public RoomCheckResponse getRoomAvailability(RoomCheckRequest request) {
        log.info("Nhận yêu cầu kiểm tra phòng trống từ AI Agent: {}", request);

        try {
            // TẦNG 1: Kiểm tra null đối tượng Request
            if (request == null) {
                log.warn("Lỗi dữ liệu: Đối tượng request truyền vào bị null");
                return RoomCheckResponse.error(
                        "Dữ liệu yêu cầu bị trống. Vui lòng cung cấp đầy đủ thông tin: ngày nhận phòng (checkIn), ngày trả phòng (checkOut) và loại phòng (roomType)."
                );
            }

            // TẦNG 2: Kiểm tra null / rỗng từng trường tham số
            String checkInRaw = request.checkIn();
            String checkOutRaw = request.checkOut();
            String roomTypeRaw = request.roomType();

            if (checkInRaw == null || checkInRaw.trim().isEmpty()) {
                log.warn("Lỗi tham số: checkIn bị null hoặc rỗng");
                return RoomCheckResponse.error(
                        "Thiếu thông tin ngày nhận phòng (checkIn). Vui lòng hỏi khách hàng ngày nhận phòng dự kiến theo định dạng YYYY-MM-DD (Ví dụ: 2026-08-20)."
                );
            }

            if (checkOutRaw == null || checkOutRaw.trim().isEmpty()) {
                log.warn("Lỗi tham số: checkOut bị null hoặc rỗng");
                return RoomCheckResponse.error(
                        "Thiếu thông tin ngày trả phòng (checkOut). Vui lòng hỏi khách hàng ngày trả phòng dự kiến theo định dạng YYYY-MM-DD (Ví dụ: 2026-08-25)."
                );
            }

            if (roomTypeRaw == null || roomTypeRaw.trim().isEmpty()) {
                log.warn("Lỗi tham số: roomType bị null hoặc rỗng");
                return RoomCheckResponse.error(
                        "Thiếu thông tin loại phòng (roomType). Vui lòng hỏi khách hàng loại phòng mong muốn (Các loại phòng hiện có: Standard, Superior, Deluxe, Suite)."
                );
            }

            String checkIn = checkInRaw.trim();
            String checkOut = checkOutRaw.trim();
            String roomType = roomTypeRaw.trim();

            // TẦNG 3: Kiểm tra định dạng ngày bằng Regex trước khi parse (tránh DateTimeParseException)
            if (!ISO_DATE_PATTERN.matcher(checkIn).matches()) {
                log.warn("Lỗi định dạng checkIn không khớp YYYY-MM-DD: {}", checkIn);
                return RoomCheckResponse.error(
                        String.format("Ngày nhận phòng '%s' không đúng định dạng chuẩn YYYY-MM-DD. Vui lòng chuyển đổi hoặc hỏi lại người dùng (Ví dụ đúng: '2026-08-20').", checkIn)
                );
            }

            if (!ISO_DATE_PATTERN.matcher(checkOut).matches()) {
                log.warn("Lỗi định dạng checkOut không khớp YYYY-MM-DD: {}", checkOut);
                return RoomCheckResponse.error(
                        String.format("Ngày trả phòng '%s' không đúng định dạng chuẩn YYYY-MM-DD. Vui lòng chuyển đổi hoặc hỏi lại người dùng (Ví dụ đúng: '2026-08-25').", checkOut)
                );
            }

            // TẦNG 4: Parse ngày an toàn và kiểm tra tính hợp lệ lịch pháp (Calendar Validity)
            LocalDate startDate;
            LocalDate endDate;

            try {
                startDate = LocalDate.parse(checkIn);
            } catch (DateTimeParseException ex) {
                log.warn("Lỗi parse ngày nhận phòng không tồn tại trên lịch: {}", checkIn, ex);
                return RoomCheckResponse.error(
                        String.format("Ngày nhận phòng '%s' không tồn tại trên lịch thực tế. Vui lòng kiểm tra lại ngày hợp lệ.", checkIn)
                );
            }

            try {
                endDate = LocalDate.parse(checkOut);
            } catch (DateTimeParseException ex) {
                log.warn("Lỗi parse ngày trả phòng không tồn tại trên lịch: {}", checkOut, ex);
                return RoomCheckResponse.error(
                        String.format("Ngày trả phòng '%s' không tồn tại trên lịch thực tế. Vui lòng kiểm tra lại ngày hợp lệ.", checkOut)
                );
            }

            // TẦNG 5: Kiểm tra logic nghiệp vụ thời gian (Business Rules Validation)
            LocalDate today = LocalDate.now();

            // 5.1. Ngày nhận phòng không thể ở trong quá khứ
            if (startDate.isBefore(today)) {
                log.warn("Lỗi nghiệp vụ: Ngày nhận phòng {} ở trong quá khứ so với hôm nay {}", startDate, today);
                return RoomCheckResponse.error(
                        String.format("Ngày nhận phòng (%s) không thể là ngày trong quá khứ (Hôm nay là %s). Vui lòng chọn ngày từ hôm nay trở đi.", startDate, today)
                );
            }

            // 5.2. Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 ngày
            if (!endDate.isAfter(startDate)) {
                log.warn("Lỗi nghiệp vụ: Ngày nhận phòng {} không trước ngày trả phòng {}", startDate, endDate);
                return RoomCheckResponse.error(
                        String.format("Ngày nhận phòng (%s) phải trước ngày trả phòng (%s) ít nhất 1 đêm. Vui lòng chọn lại khoảng thời gian nhận/trả phòng hợp lệ.", startDate, endDate)
                );
            }

            // 5.3. Thời gian lưu trú không vượt quá 30 ngày cho một lượt đặt phòng thông thường
            long nights = ChronoUnit.DAYS.between(startDate, endDate);
            if (nights > 30) {
                log.warn("Lỗi nghiệp vụ: Số đêm lưu trú ({}) vượt quá 30 ngày", nights);
                return RoomCheckResponse.error(
                        String.format("Thời gian đặt phòng (%d đêm) vượt quá quy định đặt phòng tối đa 30 đêm trên hệ thống trực tuyến. Vui lòng liên hệ hotline để đặt dài hạn.", nights)
                );
            }

            // TẦNG 6: Kiểm tra loại phòng và truy vấn database giả lập
            String normalizedRoomType = roomType.toUpperCase();
            Double pricePerNight = ROOM_PRICING.get(normalizedRoomType);

            if (pricePerNight == null) {
                log.warn("Lỗi loại phòng không tồn tại trong hệ thống: {}", roomType);
                return RoomCheckResponse.error(
                        String.format("Khách sạn R-Hotels không có loại phòng '%s'. Các loại phòng hiện có gồm: Standard, Superior, Deluxe, Suite. Vui lòng hỏi lại khách hàng.", roomType)
                );
            }

            // Giả lập logic kiểm tra phòng trống: Hiện tại phòng 'Deluxe' và 'Suite' còn trống
            boolean isAvailable = "DELUXE".equalsIgnoreCase(normalizedRoomType) || "SUITE".equalsIgnoreCase(normalizedRoomType);

            if (isAvailable) {
                String message = String.format("Phòng %s còn trống trong khoảng thời gian từ %s đến %s (%d đêm). Đơn giá: %,.0f VNĐ/đêm. Tổng tạm tính: %,.0f VNĐ.",
                        roomType, startDate, endDate, nights, pricePerNight, pricePerNight * nights);
                log.info("Kiểm tra phòng thành công: Còn phòng {}", roomType);
                return RoomCheckResponse.available(pricePerNight, message);
            } else {
                String message = String.format("Rất tiếc, loại phòng %s đã hết phòng trong khoảng thời gian từ %s đến %s. Gợi ý: Quý khách có thể tham khảo loại phòng Deluxe hoặc Suite hiện đang còn phòng trống.",
                        roomType, startDate, endDate);
                log.info("Kiểm tra phòng thành công: Hết phòng {}", roomType);
                return RoomCheckResponse.unavailable(message);
            }

        } catch (Exception ex) {
            // TẦNG PHÒNG THỦ CUỐI CÙNG (CATCH-ALL): Bắt mọi exception bất ngờ để không làm sập ứng dụng
            log.error("Lỗi hệ thống ngoài dự kiến khi thực thi tool kiểm tra phòng", ex);
            return RoomCheckResponse.error(
                    "Hệ thống tạm thời gặp trục trặc kỹ thuật khi kiểm tra phòng. Vui lòng thông báo xin lỗi khách hàng và thử lại sau ít phút."
            );
        }
    }
}
