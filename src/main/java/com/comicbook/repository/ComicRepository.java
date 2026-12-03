package com.comicbook.repository;

import com.comicbook.model.Comic;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ComicRepository extends JpaRepository<Comic, String> {
    List<Comic> findByDeletedFalseOrderByCreatedAtDesc();
    List<Comic> findByStatusAndDeletedFalseOrderByCreatedAtDesc(String status);
    List<Comic> findBySellerUidAndDeletedFalseOrderByCreatedAtDesc(String sellerUid);
    long countByStatusAndDeletedFalse(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Comic c WHERE c.id = :id")
    Optional<Comic> findByIdForUpdate(String id);
}
