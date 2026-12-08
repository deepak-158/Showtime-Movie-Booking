package com.showtime.booking;

import com.showtime.show.ShowDtos.ShowDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public final class BookingDtos {
    private BookingDtos() {}

    public record HoldRequest(@NotNull Long showId, @NotEmpty List<Long> showSeatIds) {}

    public record PayRequest(@NotBlank String method) {}

    public record FoodSelection(@NotNull Long foodItemId, @Min(0) @Max(10) int quantity) {}

    public record FoodOrderRequest(@NotNull @Size(max = 20) List<@Valid FoodSelection> items) {}

    public record CheckInRequest(@NotBlank String reference) {}

    public record FoodLineDto(String name, BigDecimal unitPrice, int quantity) {}

    public record BookingDto(Long id, String reference, BookingStatus status, BigDecimal totalAmount,
                             BigDecimal ticketAmount, BigDecimal foodAmount, BigDecimal discountAmount,
                             String couponCode, Instant expiresAt, Instant createdAt, String paymentReference,
                             List<String> seats, List<FoodLineDto> food, Instant checkedInAt, String customerName,
                             ShowDto show) {
        public static BookingDto from(Booking b) {
            List<FoodLineDto> food = b.getFoodItems().stream()
                    .map(f -> new FoodLineDto(f.getName(), f.getUnitPrice(), f.getQuantity()))
                    .toList();
            return new BookingDto(b.getId(), b.getReference(), b.getStatus(), b.getTotalAmount(), b.getTicketAmount(),
                    b.getFoodAmount(), b.getDiscountAmount(), b.getCouponCode(), b.getExpiresAt(), b.getCreatedAt(),
                    b.getPaymentReference(), Arrays.asList(b.getSeatLabels().split(",")), food, b.getCheckedInAt(),
                    b.getUser().getName(), ShowDto.from(b.getShow(), null));
        }
    }
}
