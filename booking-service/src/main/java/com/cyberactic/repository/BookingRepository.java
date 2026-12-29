package com.cyberactic.repository;
import com.cyberactic.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Booking findByBookingCode(String bookingId);

    List<Booking> findByUserIdOrderByCreatedAtDesc(String userId);
}
