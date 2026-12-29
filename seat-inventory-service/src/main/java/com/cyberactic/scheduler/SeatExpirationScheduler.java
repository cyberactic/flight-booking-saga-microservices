package com.cyberactic.scheduler;

import com.cyberactic.entity.SeatInventory;
import com.cyberactic.repository.SeatInventoryRepository;
import com.cyberactic.utils.enums.SeatStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class SeatExpirationScheduler {

    private final SeatInventoryRepository seatInventoryRepository;

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void releaseAbandonedSeats() {
        LocalDateTime tenMinutesAgo = LocalDateTime.now().minusMinutes(10);

        List<SeatInventory> expiredSeats = seatInventoryRepository.findByStatusAndLastUpdatedBefore(
                SeatStatus.LOCKED, tenMinutesAgo
        );

        if (expiredSeats.isEmpty()) {
            return;
        }

        for (SeatInventory seat : expiredSeats) {
            log.info("Releasing expired LOCKED seat {} on flight {} for abandoned booking {}",
                    seat.getSeatNumber(), seat.getFlightId(), seat.getCurrentBookingId());

            seat.setStatus(SeatStatus.AVAILABLE);
            seat.setCurrentBookingId(null);
            seat.setLastUpdated(LocalDateTime.now());
        }

        seatInventoryRepository.saveAll(expiredSeats);
    }
}
