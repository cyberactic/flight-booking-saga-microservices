package com.cyberactic.service;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.events.SeatReservedEvent;
import com.cyberactic.messaging.SeatReserveProducer;
import com.cyberactic.repository.SeatInventoryRepository;
import com.cyberactic.utils.enums.SeatStatus;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class SeatInventoryService {

    private final SeatInventoryRepository seatInventoryRepository;
    private final SeatReserveProducer seatReserveProducer;
    private final MeterRegistry meterRegistry;

    public SeatInventoryService(SeatInventoryRepository seatInventoryRepository,
                                SeatReserveProducer seatReserveProducer,
                                MeterRegistry meterRegistry) {
        this.seatReserveProducer = seatReserveProducer;
        this.seatInventoryRepository = seatInventoryRepository;
        this.meterRegistry = meterRegistry;
    }

    @CacheEvict(value = "flightSeats", key = "#event.flightId()")
    public void reserveSeats(SeatReservedEvent event) {

        log.info("SeatInventoryService:: Processing bookingCreated for bookingId {}", event.bookingId());

        // Fetch seat inventories for the given flight and seat numbers
        List<SeatInventory> seats = seatInventoryRepository
                .findByFlightIdAndSeatNumberIn(event.flightId(), event.seatIds());

        // Check that all requested seats exist AND are available
        boolean allAvailable = !seats.isEmpty()
                && seats.size() == event.seatIds().size()
                && seats.stream().allMatch(s -> s.getStatus() == SeatStatus.AVAILABLE);

        if (allAvailable) {
            // Update seat status to LOCKED and set current booking ID
            seats.forEach(s -> {
                s.setStatus(SeatStatus.LOCKED);
                s.setCurrentBookingId(event.bookingId());
            });
            seatInventoryRepository.saveAll(seats);

            // Publish seat reserved event
            seatReserveProducer
                    .publishSeatReserveEvents(new SeatReservedEvent(event.bookingId(), event.flightId(), event.seatIds(), true, event.amount()));
            log.info("SeatInventoryService:: Seats locked successfully for bookingId {}", event.bookingId());
        } else {
            log.warn("SeatInventoryService:: Seat locking failed for bookingId {}. Some seats do not exist or are not available.", event.bookingId());
            // Publish seat reserved event with failure
            seatReserveProducer
                    .publishSeatReserveEvents(new SeatReservedEvent(event.bookingId(), event.flightId(), event.seatIds(), false, event.amount()));
        }
    }

    @CacheEvict(value = "flightSeats", allEntries = true)
    public void rollbackSeatReservationOnFailure(String bookingId) {
        log.info("SeatInventoryService:: Releasing seats for bookingId {}", bookingId);

        List<SeatInventory> bookingSeats = seatInventoryRepository.findByCurrentBookingId(bookingId);

        bookingSeats.forEach(s -> {
            s.setStatus(SeatStatus.AVAILABLE);
            s.setCurrentBookingId(null);
        });

        seatInventoryRepository.saveAll(bookingSeats);
        log.info("SeatInventoryService:: Seats released successfully for bookingId {}", bookingId);

        // Send failed event to downstream (booking-service)
        seatReserveProducer
                .publishSeatReserveEvents(new SeatReservedEvent(bookingId, null, null, false, 0));
    }

    @Cacheable(value = "flightSeats", key = "#flightId")
    public List<SeatInventory> getSeatsByFlightId(String flightId) {
        log.info("SeatInventoryService:: Fetching seat map for flightId: {}", flightId);
        return seatInventoryRepository.findByFlightId(flightId);
    }

    /**
     How to Test the Timeout Saga Live

     1. Restart seat-inventory-service (on port 9292).
     2. Stop payment-service temporarily in IntelliJ (to simulate a payment gateway outage/hang).
     3. Send a booking request in Swagger (POST /bookings on port 8181):
     • booking-service creates the booking as PENDING.
     • seat-inventory-service locks the requested seats (LOCKED).
     • Because payment-service is stopped, the Saga pauses mid-flight.
     4. Wait 2 minutes: releaseExpiredSeatLocks() triggers automatically, releases the seats back to AVAILABLE (GET http://localhost:9292/flights/FLIGHT_101/seats), and marks the abandoned booking FAILED (GET http://localhost:9191/bookings/{bookingCode})!
     */
    // Runs every 30 seconds to release seats locked for more than 2 minutes
    @CacheEvict(value = "flightSeats", allEntries = true)
    @Scheduled(fixedRate = 60000)
    public void releaseExpiredSeatLocks() {
        LocalDateTime cutoffTime = LocalDateTime.now().minusMinutes(10);
        List<SeatInventory> expiredSeats = seatInventoryRepository
                .findByStatusAndLastUpdatedBefore(SeatStatus.LOCKED, cutoffTime);

        if (expiredSeats.isEmpty()) {
            return;
        }

        log.warn("SeatInventoryService:: Found {} expired LOCKED seat(s). Releasing...", expiredSeats.size());

        // Group expired seats by bookingId so we notify the orchestrator once per booking
        expiredSeats.stream()
                .filter(s -> s.getCurrentBookingId() != null)
                .collect(Collectors.groupingBy(SeatInventory::getCurrentBookingId))
                .forEach((bookingId, seatsForBooking) -> {
                    String flightId = seatsForBooking.get(0).getFlightId();
                    List<String> seatNumbers = seatsForBooking.stream()
                            .map(SeatInventory::getSeatNumber)
                            .toList();

                    seatsForBooking.forEach(s -> {
                        s.setStatus(SeatStatus.AVAILABLE);
                        s.setCurrentBookingId(null);
                    });
                    seatInventoryRepository.saveAll(seatsForBooking);

                    meterRegistry.counter("seats.expired", "flight", flightId)
                            .increment(seatsForBooking.size());

                    log.info("SeatInventoryService:: Released expired seats {} for bookingId: {}", seatNumbers, bookingId);

                    // Notify orchestrator so PENDING booking is marked FAILED
                    seatReserveProducer.publishSeatReserveEvents(
                            new SeatReservedEvent(bookingId, flightId, seatNumbers, false, 0)
                    );
                });
    }

    // Step 1: Lock the newly requested seats without releasing old seats yet
    @CacheEvict(value = "flightSeats", key = "#event.flightId()")
    public void lockNewSeatsForChange(SeatChangeEvent event) {
        log.info("SeatInventoryService:: Locking new seats {} for bookingId: {}", event.newSeatIds(), event.bookingId());

        List<SeatInventory> newSeats = seatInventoryRepository
                .findByFlightIdAndSeatNumberIn(event.flightId(), event.newSeatIds());

        boolean allAvailable = !newSeats.isEmpty()
                && newSeats.size() == event.newSeatIds().size()
                && newSeats.stream().allMatch(s -> s.getStatus() == SeatStatus.AVAILABLE);

        if (allAvailable) {
            newSeats.forEach(s -> {
                s.setStatus(SeatStatus.LOCKED);
                s.setCurrentBookingId(event.bookingId());
            });
            seatInventoryRepository.saveAll(newSeats);
            seatReserveProducer.publishSeatChangeEvent(
                    new SeatChangeEvent(event.bookingId(), event.flightId(), event.newSeatIds(), event.fareDifference(), true)
            );
        } else {
            log.warn("SeatInventoryService:: New seats unavailable for bookingId: {}", event.bookingId());
            seatReserveProducer.publishSeatChangeEvent(
                    new SeatChangeEvent(event.bookingId(), event.flightId(), event.newSeatIds(), event.fareDifference(), false)
            );
        }
    }

    // Step 3: Release ONLY the old seats (or rollback only the new seats if upgrade payment failed)
    @CacheEvict(value = "flightSeats", allEntries = true)
    public void cleanupSeatsAfterChange(String bookingId, List<String> seatsToKeep) {
        List<SeatInventory> allBookingSeats = seatInventoryRepository.findByCurrentBookingId(bookingId);
        List<SeatInventory> seatsToRelease = allBookingSeats.stream()
                .filter(s -> !seatsToKeep.contains(s.getSeatNumber()))
                .toList();

        seatsToRelease.forEach(s -> {
            s.setStatus(SeatStatus.AVAILABLE);
            s.setCurrentBookingId(null);
        });
        seatInventoryRepository.saveAll(seatsToRelease);
        log.info("SeatInventoryService:: Released {} old/unconfirmed seats for bookingId: {}", seatsToRelease.size(), bookingId);
    }

    // Step 1: Lock seats on the NEW flight without touching the old flight yet
    @CacheEvict(value = "flightSeats", key = "#event.newFlightId()")
    public void lockNewFlightSeats(FlightRescheduleEvent event) {
        log.info("SeatInventoryService:: Locking seats {} on new flight {} for bookingId: {}",
                event.newSeatIds(), event.newFlightId(), event.bookingId());

        List<SeatInventory> newSeats = seatInventoryRepository
                .findByFlightIdAndSeatNumberIn(event.newFlightId(), event.newSeatIds());

        boolean allAvailable = !newSeats.isEmpty()
                && newSeats.size() == event.newSeatIds().size()
                && newSeats.stream().allMatch(s -> s.getStatus() == SeatStatus.AVAILABLE);

        if (allAvailable) {
            newSeats.forEach(s -> {
                s.setStatus(SeatStatus.LOCKED);
                s.setCurrentBookingId(event.bookingId());
            });
            seatInventoryRepository.saveAll(newSeats);
            seatReserveProducer.publishRescheduleEvent(
                    new FlightRescheduleEvent(event.bookingId(), event.newFlightId(), event.newSeatIds(), event.fareDifference(), true)
            );
        } else {
            log.warn("SeatInventoryService:: Reschedule failed—seats unavailable on {} for bookingId: {}",
                    event.newFlightId(), event.bookingId());
            seatReserveProducer.publishRescheduleEvent(
                    new FlightRescheduleEvent(event.bookingId(), event.newFlightId(), event.newSeatIds(), event.fareDifference(), false)
            );
        }
    }

    // Step 3: Release seats from the OLD flight once the new flight is confirmed
    @CacheEvict(value = "flightSeats", allEntries = true)
    public void releaseOldFlightSeats(String bookingId, String confirmedFlightId, List<String> confirmedSeatIds) {
        List<SeatInventory> allBookingSeats = seatInventoryRepository.findByCurrentBookingId(bookingId);
        List<SeatInventory> oldFlightSeats = allBookingSeats.stream()
                .filter(s -> !s.getFlightId().equalsIgnoreCase(confirmedFlightId)
                        || !confirmedSeatIds.contains(s.getSeatNumber()))
                .toList();

        oldFlightSeats.forEach(s -> {
            s.setStatus(SeatStatus.AVAILABLE);
            s.setCurrentBookingId(null);
        });
        seatInventoryRepository.saveAll(oldFlightSeats);
        log.info("SeatInventoryService:: Released {} old flight seat(s) for rescheduled bookingId: {}",
                oldFlightSeats.size(), bookingId);
    }

    /**
     * 1. Rebuild booking-commons (mvn clean install) and restart booking-orchestrator and seat-inventory-service.
     * 2. Book "2B" on "FLIGHT_101" (amount: 1000) via Swagger.
     * 3. Check GET http://localhost:9292/flights/FLIGHT_101/seats—seat 2B will now show "status": "RESERVED" instead of staying LOCKED!
     * Now that the full AVAILABLE → LOCKED → RESERVED lifecycle is complete, which service would you like to write JUnit 5 + Mockito unit tests for first—PaymentService, SeatInventoryService, BookingService, or FlightBookingOrchestrator?
     * @param bookingId
     */
    @CacheEvict(value = "flightSeats", allEntries = true)
    public void confirmSeatReservation(String bookingId) {
        log.info("SeatInventoryService:: Promoting seats from LOCKED to RESERVED for bookingId: {}", bookingId);

        List<SeatInventory> bookingSeats = seatInventoryRepository.findByCurrentBookingId(bookingId);
        if (bookingSeats.isEmpty()) {
            log.warn("SeatInventoryService:: No locked seats found to confirm for bookingId: {}", bookingId);
            return;
        }

        bookingSeats.forEach(s -> s.setStatus(SeatStatus.RESERVED));
        seatInventoryRepository.saveAll(bookingSeats);
        log.info("SeatInventoryService:: {} seat(s) confirmed as RESERVED for bookingId: {}", bookingSeats.size(), bookingId);
    }

}
