package com.comicbook.repository;

import com.comicbook.model.Auction;
import com.comicbook.model.enums.AuctionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AuctionRepository extends JpaRepository<Auction, String> {
    List<Auction> findAllByOrderByEndAtAsc();
    List<Auction> findBySellerUidOrderByCreatedAtDesc(String sellerUid);
    List<Auction> findByStatusAndStartAtLessThanEqual(AuctionStatus status, LocalDateTime now);
    List<Auction> findByStatusAndEndAtLessThanEqual(AuctionStatus status, LocalDateTime now);
    List<Auction> findByStatusAndPaymentDeadlineLessThanEqual(AuctionStatus status, LocalDateTime now);
    boolean existsByComicIdAndStatusIn(String comicId, Collection<AuctionStatus> statuses);
    long countByStatus(AuctionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Auction a WHERE a.id = :id")
    Optional<Auction> findByIdForUpdate(String id);
}
