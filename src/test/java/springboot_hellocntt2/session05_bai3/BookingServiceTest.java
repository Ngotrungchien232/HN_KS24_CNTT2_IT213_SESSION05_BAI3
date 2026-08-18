package springboot_hellocntt2.session05_bai3;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService();
    }

    @Nested
    @DisplayName("Kiểm thử Tầng 1 & 2: Null và Empty safety")
    class NullAndEmptyValidationTests {

        @Test
        @DisplayName("Request bị null hoàn toàn -> Không crash, trả về error")
        void testRequestNull() {
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(null));
            assertNotNull(response);
            assertFalse(response.isSuccess());
            assertFalse(response.isAvailable());
            assertNull(response.pricePerNight());
            assertTrue(response.message().contains("Dữ liệu yêu cầu bị trống"));
        }

        @Test
        @DisplayName("checkIn bị null -> Không crash, trả về error nhắc nhở checkIn")
        void testCheckInNull() {
            RoomCheckRequest request = new RoomCheckRequest(null, "2026-10-15", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("Thiếu thông tin ngày nhận phòng"));
        }

        @Test
        @DisplayName("checkOut bị rỗng (empty/blank) -> Không crash, trả về error nhắc nhở checkOut")
        void testCheckOutBlank() {
            RoomCheckRequest request = new RoomCheckRequest("2026-10-10", "   ", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("Thiếu thông tin ngày trả phòng"));
        }

        @Test
        @DisplayName("roomType bị null -> Không crash, trả về error nhắc nhở roomType")
        void testRoomTypeNull() {
            RoomCheckRequest request = new RoomCheckRequest("2026-10-10", "2026-10-15", null);
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("Thiếu thông tin loại phòng"));
        }
    }

    @Nested
    @DisplayName("Kiểm thử Tầng 3 & 4: Định dạng Regex và Tính hợp lệ lịch pháp")
    class FormatAndCalendarValidationTests {

        @Test
        @DisplayName("checkIn sai format (DD-MM-YYYY) -> Bị chặn bởi Regex, trả về hướng dẫn YYYY-MM-DD")
        void testCheckInInvalidRegexFormat() {
            RoomCheckRequest request = new RoomCheckRequest("15-10-2026", "2026-10-20", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("không đúng định dạng chuẩn YYYY-MM-DD"));
        }

        @Test
        @DisplayName("checkOut chứa chữ tự do 'ngày mai' -> Bị chặn bởi Regex an toàn")
        void testCheckOutTextString() {
            RoomCheckRequest request = new RoomCheckRequest("2026-10-10", "tomorrow", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("không đúng định dạng chuẩn YYYY-MM-DD"));
        }

        @Test
        @DisplayName("Ngày đúng regex YYYY-MM-DD nhưng không có thực (2026-02-30) -> Bắt DateTimeParseException an toàn")
        void testNonExistentCalendarDate() {
            RoomCheckRequest request = new RoomCheckRequest("2026-02-30", "2026-03-05", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("không tồn tại trên lịch thực tế"));
        }
    }

    @Nested
    @DisplayName("Kiểm thử Tầng 5: Logic nghiệp vụ thời gian")
    class BusinessDateLogicTests {

        @Test
        @DisplayName("Ngày nhận phòng trong quá khứ -> Báo lỗi nghiệp vụ")
        void testCheckInInPast() {
            RoomCheckRequest request = new RoomCheckRequest("2020-01-01", "2020-01-05", "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("quá khứ"));
        }

        @Test
        @DisplayName("Ngày nhận phòng sau ngày trả phòng (start > end) -> Báo lỗi nghiệp vụ, không văng Exception")
        void testCheckInAfterCheckOut() {
            String checkIn = LocalDate.now().plusDays(10).toString();
            String checkOut = LocalDate.now().plusDays(5).toString();

            RoomCheckRequest request = new RoomCheckRequest(checkIn, checkOut, "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("phải trước ngày trả phòng"));
        }

        @Test
        @DisplayName("Ngày nhận phòng trùng ngày trả phòng (start == end) -> Báo lỗi yêu cầu ít nhất 1 đêm")
        void testCheckInEqualsCheckOut() {
            String sameDay = LocalDate.now().plusDays(10).toString();

            RoomCheckRequest request = new RoomCheckRequest(sameDay, sameDay, "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("ít nhất 1 đêm"));
        }

        @Test
        @DisplayName("Thời gian lưu trú vượt quá 30 ngày -> Báo lỗi giới hạn")
        void testOver30DaysStay() {
            String checkIn = LocalDate.now().plusDays(1).toString();
            String checkOut = LocalDate.now().plusDays(35).toString();

            RoomCheckRequest request = new RoomCheckRequest(checkIn, checkOut, "Deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("vượt quá quy định đặt phòng tối đa 30 đêm"));
        }
    }

    @Nested
    @DisplayName("Kiểm thử Tầng 6: Nghiệp vụ phòng và giá")
    class RoomTypeAndAvailabilityTests {

        @Test
        @DisplayName("Loại phòng không hợp lệ -> Báo lỗi kèm danh sách phòng hỗ trợ")
        void testInvalidRoomType() {
            String checkIn = LocalDate.now().plusDays(5).toString();
            String checkOut = LocalDate.now().plusDays(7).toString();

            RoomCheckRequest request = new RoomCheckRequest(checkIn, checkOut, "PresidentialVilla");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertFalse(response.isSuccess());
            assertTrue(response.message().contains("không có loại phòng 'PresidentialVilla'"));
        }

        @Test
        @DisplayName("Phòng Deluxe còn trống -> isSuccess = true, isAvailable = true, có đơn giá")
        void testDeluxeAvailable() {
            String checkIn = LocalDate.now().plusDays(5).toString();
            String checkOut = LocalDate.now().plusDays(7).toString();

            RoomCheckRequest request = new RoomCheckRequest(checkIn, checkOut, "deluxe");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertTrue(response.isSuccess());
            assertTrue(response.isAvailable());
            assertEquals(1_500_000.0, response.pricePerNight());
            assertTrue(response.message().contains("còn trống"));
            assertTrue(response.message().contains("1,500,000"));
        }

        @Test
        @DisplayName("Phòng Standard hết phòng -> isSuccess = true, isAvailable = false, price = null, có gợi ý phòng khác")
        void testStandardUnavailable() {
            String checkIn = LocalDate.now().plusDays(5).toString();
            String checkOut = LocalDate.now().plusDays(7).toString();

            RoomCheckRequest request = new RoomCheckRequest(checkIn, checkOut, "Standard");
            RoomCheckResponse response = assertDoesNotThrow(() -> bookingService.getRoomAvailability(request));
            assertTrue(response.isSuccess());
            assertFalse(response.isAvailable());
            assertNull(response.pricePerNight());
            assertTrue(response.message().contains("đã hết phòng"));
            assertTrue(response.message().contains("Gợi ý"));
        }
    }
}
