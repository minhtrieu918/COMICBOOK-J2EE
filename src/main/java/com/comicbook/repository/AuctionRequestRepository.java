package com.comicbook.repository;

import com.comicbook.model.AuctionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuctionRequestRepository extends JpaRepository<AuctionRequest, String> {
    List<AuctionRequest> findAllByOrderByCreatedAtDesc();
    List<AuctionRequest> findBySellerUidOrderByCreatedAtDesc(String sellerUid);
    boolean existsByComicIdAndStatus(String comicId, String status);
    long countByStatus(String status);
}
