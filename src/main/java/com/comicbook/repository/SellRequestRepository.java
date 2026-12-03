package com.comicbook.repository;

import com.comicbook.model.SellRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SellRequestRepository extends JpaRepository<SellRequest, String> {
    List<SellRequest> findAllByOrderByCreatedAtDesc();
    List<SellRequest> findByUserIdOrderByCreatedAtDesc(String userId);
    List<SellRequest> findByStatusOrderByCreatedAtDesc(String status);
    long countByStatus(String status);
}
