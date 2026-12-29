package com.cyberactic.repository;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.utils.enums.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SeatInventoryRepository extends JpaRepository<SeatInventory, Long> {

    List<SeatInventory> findByFlightIdAndSeatNumberIn(String flightId, List<String> seatNumbers);

    List<SeatInventory> findByCurrentBookingId(String bookingId);

    List<SeatInventory> findByFlightId(String flightId);

    List<SeatInventory> findByStatusAndLastUpdatedBefore(SeatStatus status, LocalDateTime cutoffTime);
}
