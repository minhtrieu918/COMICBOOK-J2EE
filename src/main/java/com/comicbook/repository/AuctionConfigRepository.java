package com.comicbook.repository;

import com.comicbook.model.AuctionConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AuctionConfigRepository extends JpaRepository<AuctionConfig, String> {
    Optional<AuctionConfig> findFirstByDeletedFalse();
}
