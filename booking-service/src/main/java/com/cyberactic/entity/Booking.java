package com.cyberactic.entity;

import com.cyberactic.utils.enums.BookingStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Booking {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String bookingCode;
  private String flightId;

  @ElementCollection
  private List<String> seatIds;

  private String userId;

  @Enumerated(EnumType.STRING)
  private BookingStatus status; // PENDING, CONFIRMED, FAILED, CANCELLED

  private Instant createdAt;
  private long amount;
}
