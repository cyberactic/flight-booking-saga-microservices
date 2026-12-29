package com.cyberactic.controller;

import com.cyberactic.entity.Booking;
import com.cyberactic.service.BookingService;
import com.cyberactic.utils.enums.BookingStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @Test
    void getBookingStatus_whenFound_returns200WithBookingJson() throws Exception {
        Booking booking = new Booking();
        booking.setBookingCode("BOOK_101");
        booking.setFlightId("FLIGHT_101");
        booking.setUserId("Basant");
        booking.setSeatIds(List.of("12A", "12B"));
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setAmount(1000);

        when(bookingService.getBookingByCode("BOOK_101")).thenReturn(booking);

        mockMvc.perform(get("/bookings/BOOK_101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingCode").value("BOOK_101"))
                .andExpect(jsonPath("$.flightId").value("FLIGHT_101"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void getBookingStatus_whenNotFound_returns404() throws Exception {
        when(bookingService.getBookingByCode("MISSING")).thenReturn(null);

        mockMvc.perform(get("/bookings/MISSING"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getUserBookings_whenBookingsExist_returns200List() throws Exception {
        Booking b1 = new Booking();
        b1.setBookingCode("BOOK_101");
        b1.setUserId("Basant");
        b1.setStatus(BookingStatus.CONFIRMED);

        when(bookingService.getBookingsByUserId("Basant")).thenReturn(List.of(b1));

        mockMvc.perform(get("/bookings/user/Basant"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookingCode").value("BOOK_101"))
                .andExpect(jsonPath("$[0].userId").value("Basant"));
    }
}
