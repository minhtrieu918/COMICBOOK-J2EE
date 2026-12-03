package com.comicbook.repository;

import com.comicbook.model.ExchangePost;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExchangePostRepository extends JpaRepository<ExchangePost, String> {
    List<ExchangePost> findAllByOrderByCreatedAtDesc();
    List<ExchangePost> findByUserIdOrderByCreatedAtDesc(String userId);
}
