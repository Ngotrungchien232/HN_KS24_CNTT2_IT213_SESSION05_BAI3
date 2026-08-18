package springboot_hellocntt2.session05_bai3;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Record đóng gói tham số đầu vào cho Tool kiểm tra phòng trống.
 * Giúp Spring AI tự động sinh JSON Schema chặt chẽ với đầy đủ mô tả định dạng,
 * giảm thiểu tối đa hiện tượng LLM hallucination (ảo tưởng tham số).
 */
public record RoomCheckRequest(
        @JsonProperty(required = true)
        @JsonPropertyDescription("Ngày nhận phòng khách sạn, bắt buộc theo định dạng chuẩn ISO-8601: YYYY-MM-DD (Ví dụ: '2026-08-20'). Không được để trống.")
        String checkIn,

        @JsonProperty(required = true)
        @JsonPropertyDescription("Ngày trả phòng khách sạn, bắt buộc theo định dạng chuẩn ISO-8601: YYYY-MM-DD (Ví dụ: '2026-08-25'). Ngày trả phòng phải sau ngày nhận phòng.")
        String checkOut,

        @JsonProperty(required = true)
        @JsonPropertyDescription("Loại phòng khách muốn kiểm tra (Ví dụ: 'Standard', 'Superior', 'Deluxe', 'Suite').")
        String roomType
) {
}
