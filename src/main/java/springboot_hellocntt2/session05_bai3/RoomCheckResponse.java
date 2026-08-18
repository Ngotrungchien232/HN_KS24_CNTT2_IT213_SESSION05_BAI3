package springboot_hellocntt2.session05_bai3;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Record đóng gói kết quả trả về của Tool kiểm tra phòng trống.
 * Cung cấp thông tin có cấu trúc cho LLM Agent, không ném Exception làm sập ứng dụng.
 */
public record RoomCheckResponse(
        @JsonPropertyDescription("Cờ đánh dấu tool đã xử lý và kiểm chứng tham số thành công hay thất bại do dữ liệu sai")
        @JsonProperty("isSuccess")
        boolean isSuccess,

        @JsonPropertyDescription("Cờ thể hiện trạng thái phòng còn trống hay đã hết")
        @JsonProperty("isAvailable")
        boolean isAvailable,

        @JsonPropertyDescription("Đơn giá mỗi đêm cho loại phòng yêu cầu (VNĐ), null nếu hết phòng hoặc lỗi tham số")
        @JsonProperty("pricePerNight")
        Double pricePerNight,

        @JsonPropertyDescription("Thông điệp giải thích chi tiết trạng thái, lý do lỗi hoặc chỉ dẫn để AI hỏi lại người dùng")
        @JsonProperty("message")
        String message
) {
    /**
     * Tạo response thành công khi phòng còn trống
     */
    public static RoomCheckResponse available(Double pricePerNight, String message) {
        return new RoomCheckResponse(true, true, pricePerNight, message);
    }

    /**
     * Tạo response thành công khi kiểm tra nhưng hết phòng
     */
    public static RoomCheckResponse unavailable(String message) {
        return new RoomCheckResponse(true, false, null, message);
    }

    /**
     * Tạo response thất bại do lỗi validate/tham số không hợp lệ (Không làm crash ứng dụng)
     */
    public static RoomCheckResponse error(String errorMessage) {
        return new RoomCheckResponse(false, false, null, errorMessage);
    }
}
