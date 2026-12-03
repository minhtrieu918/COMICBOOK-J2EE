package com.comicbook.repository;

import com.comicbook.model.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, String> {
    List<ChatRoom> findByUserAIdOrUserBIdOrderByUpdatedAtDesc(String userAId, String userBId);

    @Query("SELECT r FROM ChatRoom r WHERE (r.userAId = :u1 AND r.userBId = :u2) OR (r.userAId = :u2 AND r.userBId = :u1)")
    Optional<ChatRoom> findBetweenUsers(String u1, String u2);
}
