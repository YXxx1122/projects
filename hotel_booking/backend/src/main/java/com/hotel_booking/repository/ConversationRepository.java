package com.hotel_booking.repository;

import com.hotel_booking.model.Conversation;
import com.hotel_booking.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, String> {
    List<Conversation> findByUserOrderByUpdatedAtDesc(User user);
    Optional<Conversation> findByIdAndUserId(String id, Long userId);
    void deleteByIdAndUser(String id, User user);
}