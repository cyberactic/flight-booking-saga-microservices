package com.cyberactic.controller;

import com.cyberactic.entity.Payment;
import com.cyberactic.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * http://localhost:9393/payments/<YOUR_BOOKING_CODE>
     * @param bookingCode
     * @return
     */
    @GetMapping("/{bookingCode}")
    public ResponseEntity<Payment> getPaymentReceipt(@PathVariable String bookingCode) {
        return paymentService.getPaymentByBookingCode(bookingCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
