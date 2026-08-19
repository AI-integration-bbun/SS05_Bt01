package com.example.booking.config;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.util.function.Function;

/**
 * BÀI 1: Cấu hình đăng ký Tool với Metadata Description tối ưu (Phương án B)
 */
@Configuration
public class BookingToolConfig {

    // DTO Request kiểm tra phòng
    public record RoomCheckRequest(String checkInDate, String checkOutDate, String roomType) {}

    // DTO Response kiểm tra phòng
    public record RoomCheckResponse(boolean isAvailable, double pricePerNight, String message) {}

    /**
     * Đăng ký Tool getRoomAvailability qua Function Bean với @Description tường minh
     */
    @Bean
    @Description("Kiểm tra tính trạng còn phòng trống của khách sạn dựa trên ngày nhận phòng (checkInDate, định dạng yyyy-MM-dd), ngày trả phòng (checkOutDate, định dạng yyyy-MM-dd) và loại phòng (roomType, ví dụ: Deluxe, Standard). Trả về trạng thái và đơn giá mỗi đêm.")
    public Function<RoomCheckRequest, RoomCheckResponse> getRoomAvailability() {
        return request -> {
            boolean isAvailable = "Deluxe".equalsIgnoreCase(request.roomType()) || "Standard".equalsIgnoreCase(request.roomType());
            double price = "Deluxe".equalsIgnoreCase(request.roomType()) ? 1_500_000.0 : 800_000.0;
            return new RoomCheckResponse(isAvailable, price, isAvailable ? "Còn phòng trống" : "Hết phòng");
        };
    }

    /**
     * Đăng ký Tool calculateTotalPrice qua @Tool với tiền điều kiện và ràng buộc rõ ràng
     */
    @Tool(description = "Tính toán tổng chi phí lưu trú của khách hàng tại khách sạn. Công cụ này chỉ được gọi sau khi đã xác định được loại phòng (roomType) và tổng số ngày lưu trú thực tế của khách hàng (numberOfDays, phải lớn hơn 0).")
    public double calculateTotalPrice(String roomType, int numberOfDays) {
        if (numberOfDays <= 0) {
            return 0.0;
        }
        double pricePerNight = "Deluxe".equalsIgnoreCase(roomType) ? 1_500_000.0 : 800_000.0;
        return pricePerNight * numberOfDays;
    }
}
