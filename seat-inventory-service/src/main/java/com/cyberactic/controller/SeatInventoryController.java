/**
http://localhost:9292/flights/FLIGHT_101/seats

 JSON list of all seats for FLIGHT_101 along with their cabinClass (ECONOMY / BUSINESS), status (AVAILABLE / LOCKED / RESERVED), and currentBookingId—which updates in real time whenever you run a booking or cancellation Saga!
**/

package com.cyberactic.controller;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.service.SeatInventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/flights")
@RequiredArgsConstructor
public class SeatInventoryController {

    private final SeatInventoryService seatInventoryService;

    @GetMapping("/{flightId}/seats")
    public ResponseEntity<List<SeatInventory>> getSeatMap(@PathVariable String flightId) {
        List<SeatInventory> seats = seatInventoryService.getSeatsByFlightId(flightId);
        if (seats.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(seats);
    }
}
