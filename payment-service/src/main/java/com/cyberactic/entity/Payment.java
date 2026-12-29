package com.cyberactic.entity;

import com.cyberactic.utils.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String bookingCode;

    private String transactionId; // e.g., UUID from payment gateway
    private long amount;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status; // COMPLETED, FAILED, REFUNDED

    private String failureReason; // populated if status == FAILED
    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = Instant.now();
    }
}
