package com.showtime.booking;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A snack line on a booking. Name and price are copied, so later menu edits never rewrite history. */
@Entity
@Table(name = "booking_food_items")
@Getter
@Setter
@NoArgsConstructor
public class BookingFoodItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    public BookingFoodItem(Booking booking, String name, BigDecimal unitPrice, int quantity) {
        this.booking = booking;
        this.name = name;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }
}
