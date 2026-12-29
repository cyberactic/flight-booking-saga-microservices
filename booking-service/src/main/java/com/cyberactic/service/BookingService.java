package com.cyberactic.service;

import com.cyberactic.entity.Booking;
import com.cyberactic.events.BookingCreatedEvent;
import com.cyberactic.events.FlightRescheduleEvent;
import com.cyberactic.events.SeatChangeEvent;
import com.cyberactic.repository.BookingRepository;
import com.cyberactic.utils.enums.BookingStatus;
import com.cyberactic.utils.mapper.BookingRequestToEntityMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
public class BookingService {

    private final BookingRepository bookingRepository;
    private final MeterRegistry meterRegistry;

    public BookingService(BookingRepository bookingRepository, MeterRegistry meterRegistry) {
        this.bookingRepository = bookingRepository;
        this.meterRegistry = meterRegistry;
    }

    @CacheEvict(value = "bookings", key = "#request.bookingId()")
    public void processBooking(BookingCreatedEvent request) {
        log.info("BookingService:: Processing booking for user {} for flight {}", request.userId(), request.flightId());
        Booking booking;
        Booking existingBooking = bookingRepository.findByBookingCode(request.bookingId());

        if (existingBooking == null) {
            log.info("BookingService:: Creating new booking for id {}", request.bookingId());
            booking = BookingRequestToEntityMapper.mapEvents(request);
            meterRegistry.counter("bookings.created", "flight", request.flightId()).increment();
        } else {
            booking = updateExistingBooking(existingBooking, request);
            log.info("BookingService:: Updating existing booking for id {}", request.bookingId());

            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                meterRegistry.counter("bookings.confirmed", "flight", booking.getFlightId()).increment();
            } else if (booking.getStatus() == BookingStatus.FAILED) {
                meterRegistry.counter("bookings.failed", "flight", booking.getFlightId()).increment();
            } else if (booking.getStatus() == BookingStatus.CANCELLED) {
                meterRegistry.counter("bookings.cancelled", "flight", booking.getFlightId()).increment();
            }
        }

        var saved = bookingRepository.save(booking);
        log.info("BookingService:: Booking saved: reservation id {} | status {}",
                saved.getBookingCode(), saved.getStatus());
    }

    private Booking updateExistingBooking(Booking existing, BookingCreatedEvent event) {
        BookingStatus incomingStatus = BookingStatus.valueOf(event.status());
        if (existing.getStatus() == BookingStatus.CONFIRMED && incomingStatus == BookingStatus.FAILED) {
            existing.setStatus(BookingStatus.CANCELLED);
            return existing;
        }
        existing.setStatus(incomingStatus);
        return existing;
    }

    @Cacheable(value = "bookings", key = "#bookingCode", unless = "#result == null")
    public Booking getBookingByCode(String bookingCode) {
        log.info("BookingService:: Fetching booking from DB for bookingCode: {}", bookingCode);
        Booking booking = bookingRepository.findByBookingCode(bookingCode);
        if (booking == null) {
            throw new RuntimeException("Booking not found: " + bookingCode);
        }
        return booking;
    }

    public List<Booking> getBookingsByUserId(String userId) {
        log.info("BookingService:: Fetching booking history for userId: {}", userId);
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    @CacheEvict(value = "bookings", key = "#event.bookingId()")
    public void updateBookingSeats(SeatChangeEvent event) {
        Booking existing = bookingRepository.findByBookingCode(event.bookingId());
        if (existing != null && event.success()) {
            existing.setSeatIds(new java.util.ArrayList<>(event.newSeatIds()));
            existing.setAmount(existing.getAmount() + event.fareDifference());
            bookingRepository.save(existing);
            log.info("BookingService:: Updated seats to {} and new total amount {} for bookingId: {}",
                    event.newSeatIds(), existing.getAmount(), event.bookingId());
        }
    }

    @Transactional
    @CacheEvict(value = "bookings", key = "#event.bookingId()")
    public void rescheduleBooking(FlightRescheduleEvent event) {
        Booking existing = bookingRepository.findByBookingCode(event.bookingId());
        if (existing != null && event.success()) {
            existing.setFlightId(event.newFlightId());
            existing.setSeatIds(new java.util.ArrayList<>(event.newSeatIds()));
            existing.setAmount(existing.getAmount() + event.fareDifference());
            bookingRepository.save(existing);
            log.info("BookingService:: Rescheduled bookingId {} to flight {} | seats {} | total amount {}",
                    event.bookingId(), event.newFlightId(), event.newSeatIds(), existing.getAmount());
        }
    }

}
