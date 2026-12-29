package com.cyberactic.controller;

import com.cyberactic.request.BookingRequest;
import com.cyberactic.response.BookingResponse;
import com.cyberactic.service.FlightBookingOrchestrator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orchestrator")
@RequiredArgsConstructor
public class FlightBookingOrchestratorController {

    private final FlightBookingOrchestrator orchestrator;

    @PostMapping("/bookings")
    public String startSaga(@Valid @RequestBody BookingRequest request) {

        return orchestrator.createBooking(request);
    }

    @PostMapping("/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(@Valid @RequestBody BookingRequest request) {
        if (request.reservationId() == null || request.reservationId().isBlank()) {
            throw new IllegalArgumentException("reservationId is required to cancel a booking");
        }

        orchestrator.cancelAndRefundBooking(
                request.reservationId(),
                request.flightId(),
                request.seatIds(),
                request.amount()
        );
        return ResponseEntity.ok(new BookingResponse(request.reservationId(), "CANCELLATION_INITIATED"));
    }

    /**
     * How to Test in Swagger (http://localhost:8181/swagger-ui/index.html)
     *
     * 1. Book "12A" (ECONOMY) on "FLIGHT_101" (amount: 500) and copy the reservationId.
     * 2. Call PUT /bookings/{bookingCode}/seats to swap to "12B" (ECONOMY) with "amount": 0:json
     * {
     *   "flightId": "FLIGHT_101",
     *   "seatIds": ["12B"],
     *   "userId": "Basant",
     *   "amount": 0
     * }
     * Use code with caution.
     * 3. Verify GET http://localhost:9292/flights/FLIGHT_101/seats (12A is back to AVAILABLE, 12B is LOCKED)
     * and GET http://localhost:9191/bookings/{bookingCode} (seatIds updated to ["12B"])!
     *
     * @param bookingCode
     * @param request
     * @return
     */
    @PutMapping("/{bookingCode}/seats")
    public ResponseEntity<BookingResponse> changeSeats(
            @PathVariable String bookingCode,
            @Valid @RequestBody BookingRequest request) {
        orchestrator.changeSeats(
                bookingCode,
                request.flightId(),
                request.seatIds(),
                request.amount() // pass fareDifference here (e.g., 0 for swap, 300 for upgrade)
        );
        return ResponseEntity.ok(new BookingResponse(bookingCode, "SEAT_CHANGE_INITIATED"));
    }

    /**
     *
     How to Test in Swagger (http://localhost:8181/swagger-ui/index.html)

     1. Book "12A" on "FLIGHT_101" (amount: 1000) and copy the returned reservationId.
     2. Call POST /bookings/{bookingCode}/reschedule to move to "14A" on "FLIGHT_202" with "amount": 0:json
     {
     "flightId": "FLIGHT_202",
     "seatIds": ["14A"],
     "userId": "Basant",
     "amount": 0
     }
     Use code with caution.
     3. Verify across your services:
     • GET http://localhost:9292/flights/FLIGHT_101/seats → 12A is back to AVAILABLE.
     • GET http://localhost:9292/flights/FLIGHT_202/seats → 14A is now LOCKED.
     • GET http://localhost:9191/bookings/{bookingCode} → flightId is now FLIGHT_202 and seatIds is ["14A"].

     * @param bookingCode
     * @param request
     * @return
     */
    @PostMapping("/{bookingCode}/reschedule")
    public ResponseEntity<BookingResponse> rescheduleFlight(
            @PathVariable String bookingCode,
            @Valid @RequestBody BookingRequest request) {
        orchestrator.rescheduleFlight(
                bookingCode,
                request.flightId(), // target new flightId (e.g., "FLIGHT_202")
                request.seatIds(),  // target new seatIds (e.g., ["14A"])
                request.amount()    // fareDifference (e.g., 0 or 200)
        );
        return ResponseEntity.ok(new BookingResponse(bookingCode, "RESCHEDULE_INITIATED"));
    }


}
