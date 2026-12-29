package com.cyberactic.controller;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.service.SeatInventoryService;
import com.cyberactic.utils.enums.CabinClass;
import com.cyberactic.utils.enums.SeatStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SeatInventoryController.class)
class SeatInventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SeatInventoryService seatInventoryService;

    @Test
    void getSeatMap_whenSeatsExist_returns200WithSeatList() throws Exception {
        SeatInventory seat = SeatInventory.builder()
                .flightId("FLIGHT_101")
                .seatNumber("12A")
                .cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.AVAILABLE)
                .build();
        when(seatInventoryService.getSeatsByFlightId("FLIGHT_101")).thenReturn(List.of(seat));

        mockMvc.perform(get("/flights/FLIGHT_101/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].flightId").value("FLIGHT_101"))
                .andExpect(jsonPath("$[0].seatNumber").value("12A"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    @Test
    void getSeatMap_whenNoSeatsFound_returns404() throws Exception {
        when(seatInventoryService.getSeatsByFlightId("UNKNOWN_FLIGHT")).thenReturn(List.of());

        mockMvc.perform(get("/flights/UNKNOWN_FLIGHT/seats"))
                .andExpect(status().isNotFound());
    }
}
