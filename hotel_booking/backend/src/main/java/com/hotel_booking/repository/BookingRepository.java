package com.hotel_booking.repository;

import com.hotel_booking.model.Booking;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserId(Long userId);
    List<Booking> findByRoomId(Long roomId);

    @Query("SELECT DISTINCT b.room.id FROM Booking b " +
            "WHERE b.status != 'CANCELLED' " +
            "AND b.checkInDate < :newCheckOut " +
            "AND b.checkOutDate > :newCheckIn")
    List<Long> findOccupiedRoomIds(@Param("newCheckIn") LocalDate newCheckIn,
                                   @Param("newCheckOut") LocalDate newCheckOut);
}
