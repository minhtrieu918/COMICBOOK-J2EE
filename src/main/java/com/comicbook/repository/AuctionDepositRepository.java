package com.comicbook.repository;

import com.comicbook.model.AuctionDeposit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AuctionDepositRepository extends JpaRepository<AuctionDeposit, String> {
    Optional<AuctionDeposit> findByAuctionIdAndUserId(String auctionId, String userId);
    List<AuctionDeposit> findByAuctionIdAndStatus(String auctionId, String status);
    List<AuctionDeposit> findByUserIdOrderByCreatedAtDesc(String userId);
}
