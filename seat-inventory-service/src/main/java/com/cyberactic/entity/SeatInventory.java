package com.cyberactic.entity;

import com.cyberactic.utils.enums.CabinClass;
import com.cyberactic.utils.enums.SeatStatus;
import jakarta.persistence.*;

import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "seat_inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SeatInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String airlineCode;
    private String flightId;
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    private CabinClass cabinClass;  //  ECONOMY, BUSINESS

    @Enumerated(EnumType.STRING)
    private SeatStatus status; // AVAILABLE, LOCKED, RESERVED

    private String currentBookingId; // if seat is locked/reserved for booking

    private LocalDateTime lastUpdated;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        lastUpdated = LocalDateTime.now();
    }
}
