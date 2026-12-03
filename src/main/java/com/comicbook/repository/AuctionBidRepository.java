package com.comicbook.repository;

import com.comicbook.model.AuctionBid;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuctionBidRepository extends JpaRepository<AuctionBid, String> {
    List<AuctionBid> findByAuctionIdOrderByCreatedAtDesc(String auctionId);
    List<AuctionBid> findByUserIdOrderByCreatedAtDesc(String userId);
}
