package com.cyberactic.controller;

import com.cyberactic.entity.Payment;
import com.cyberactic.service.PaymentService;
import com.cyberactic.utils.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @Test
    void getPaymentReceipt_whenExists_returns200WithPaymentJson() throws Exception {
        Payment payment = Payment.builder()
                .bookingCode("BOOK_101")
                .transactionId("TXN-9999")
                .amount(1000)
                .status(PaymentStatus.COMPLETED)
                .build();
        when(paymentService.getPaymentByBookingCode("BOOK_101")).thenReturn(Optional.of(payment));

        mockMvc.perform(get("/payments/BOOK_101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingCode").value("BOOK_101"))
                .andExpect(jsonPath("$.transactionId").value("TXN-9999"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void getPaymentReceipt_whenNotFound_returns404() throws Exception {
        when(paymentService.getPaymentByBookingCode("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/payments/UNKNOWN"))
                .andExpect(status().isNotFound());
    }
}
