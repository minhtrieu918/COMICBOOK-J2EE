package com.comicbook.repository;

import com.comicbook.model.SellerFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SellerFeedbackRepository extends JpaRepository<SellerFeedback, String> {
    List<SellerFeedback> findBySellerUidAndStatusOrderByCreatedAtDesc(String sellerUid, String status);
    List<SellerFeedback> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}
