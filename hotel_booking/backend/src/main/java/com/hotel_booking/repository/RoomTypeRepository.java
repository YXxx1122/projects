package com.hotel_booking.repository;

import com.hotel_booking.model.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {
    Optional<RoomType> findByRoomType(String roomType);

    List<RoomType> findByIsAvailableTrue();
}
