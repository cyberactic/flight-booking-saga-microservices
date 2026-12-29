package com.cyberactic.repository;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.utils.enums.CabinClass;
import com.cyberactic.utils.enums.SeatStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class SeatInventoryRepositoryTest {

    @Autowired
    private SeatInventoryRepository seatInventoryRepository;

    @Test
    void findByFlightIdAndSeatNumberIn_returnsMatchingSeats() {
        SeatInventory s1 = SeatInventory.builder()
                .airlineCode("AC")
                .flightId("FLIGHT_900")
                .seatNumber("10A")
                .cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.AVAILABLE)
                .build();
        SeatInventory s2 = SeatInventory.builder()
                .airlineCode("AC")
                .flightId("FLIGHT_900")
                .seatNumber("10B")
                .cabinClass(CabinClass.ECONOMY)
                .status(SeatStatus.LOCKED)
                .currentBookingId("BOOK_900")
                .build();
        seatInventoryRepository.saveAll(List.of(s1, s2));

        List<SeatInventory> found = seatInventoryRepository
                .findByFlightIdAndSeatNumberIn("FLIGHT_900", List.of("10A", "10B"));

        assertEquals(2, found.size());
        assertEquals(1, seatInventoryRepository.findByCurrentBookingId("BOOK_900").size());
    }
}
