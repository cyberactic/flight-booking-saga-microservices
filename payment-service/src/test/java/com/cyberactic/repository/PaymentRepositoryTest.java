package com.cyberactic.repository;

import com.cyberactic.entity.Payment;
import com.cyberactic.utils.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class PaymentRepositoryTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void findByBookingCode_returnsSavedPayment() {
        Payment payment = Payment.builder()
                .bookingCode("BOOK_555")
                .transactionId("TXN-ABC")
                .amount(1500)
                .status(PaymentStatus.COMPLETED)
                .build();
        paymentRepository.save(payment);

        Optional<Payment> found = paymentRepository.findByBookingCode("BOOK_555");

        assertTrue(found.isPresent());
        assertEquals("TXN-ABC", found.get().getTransactionId());
        assertEquals(PaymentStatus.COMPLETED, found.get().getStatus());
    }
}
