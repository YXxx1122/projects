package com.hotel_booking.repository;

import com.hotel_booking.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    boolean existsByRoomNum(String roomNum);

    /**
     * 原子抢房：仅当数据库里的 version 仍等于我读到的 expectedVersion 时才成功。
     * 返回 1 = 抢到；返回 0 = 被别人抢先，不是异常，可以继续试下一间。
     */
    @Modifying(flushAutomatically = true)
    @Query("update Room r set r.version = r.version + 1 " +
            "where r.id = :roomId and r.version = :expectedVersion")
    int claimRoom(@Param("roomId") Long roomId,
                  @Param("expectedVersion") Integer expectedVersion);
}
