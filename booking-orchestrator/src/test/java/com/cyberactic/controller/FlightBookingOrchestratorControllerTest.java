package com.cyberactic.controller;

import com.cyberactic.request.BookingRequest;
import com.cyberactic.service.FlightBookingOrchestrator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FlightBookingOrchestratorController.class)
class FlightBookingOrchestratorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FlightBookingOrchestrator orchestrator;

    @Test
    void startSaga_returns200WithGeneratedBookingIdString() throws Exception {
        BookingRequest request = new BookingRequest(
                null, "FLIGHT_101", List.of("12A", "12B"), "Basant", Instant.now(), 1000
        );
        when(orchestrator.createBooking(any(BookingRequest.class))).thenReturn("BOOK_999");

        mockMvc.perform(post("/orchestrator/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().string("BOOK_999"));
    }

    @Test
    void cancelBooking_returns200AndTriggersCompensation() throws Exception {
        BookingRequest request = new BookingRequest(
                "BOOK_999", "FLIGHT_101", List.of("12A", "12B"), "Basant", Instant.now(), 1000
        );

        mockMvc.perform(post("/orchestrator/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value("BOOK_999"))
                .andExpect(jsonPath("$.status").value("CANCELLATION_INITIATED"));

        verify(orchestrator).cancelAndRefundBooking("BOOK_999", "FLIGHT_101", List.of("12A", "12B"), 1000);
    }

    @Test
    void changeSeats_returns200AndTriggersSeatChange() throws Exception {
        BookingRequest request = new BookingRequest(
                "BOOK_999", "FLIGHT_101", List.of("2B"), "Basant", Instant.now(), 300
        );

        mockMvc.perform(put("/orchestrator/BOOK_999/seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value("BOOK_999"))
                .andExpect(jsonPath("$.status").value("SEAT_CHANGE_INITIATED"));

        verify(orchestrator).changeSeats("BOOK_999", "FLIGHT_101", List.of("2B"), 300);
    }

    @Test
    void rescheduleFlight_returns200AndTriggersReschedule() throws Exception {
        BookingRequest request = new BookingRequest(
                "BOOK_999", "FLIGHT_202", List.of("14A"), "Basant", Instant.now(), 200
        );

        mockMvc.perform(post("/orchestrator/BOOK_999/reschedule")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value("BOOK_999"))
                .andExpect(jsonPath("$.status").value("RESCHEDULE_INITIATED"));

        verify(orchestrator).rescheduleFlight("BOOK_999", "FLIGHT_202", List.of("14A"), 200);
    }
}
