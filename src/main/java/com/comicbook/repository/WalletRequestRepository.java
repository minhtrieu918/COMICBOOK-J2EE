package com.comicbook.repository;

import com.comicbook.model.WalletRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WalletRequestRepository extends JpaRepository<WalletRequest, String> {
    List<WalletRequest> findByUserIdOrderByCreatedAtDesc(String userId);
    List<WalletRequest> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}
