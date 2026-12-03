package com.comicbook.repository;

import com.comicbook.model.SellerFollow;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerFollowRepository extends JpaRepository<SellerFollow, String> {
    boolean existsByUserIdAndSellerUid(String userId, String sellerUid);
    void deleteByUserIdAndSellerUid(String userId, String sellerUid);
    long countBySellerUid(String sellerUid);
}
