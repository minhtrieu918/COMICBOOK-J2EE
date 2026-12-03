package com.comicbook.repository;

import com.comicbook.model.ExchangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, String> {
    List<ExchangeRequest> findByRequesterUidOrRecipientUidOrderByCreatedAtDesc(String requesterUid, String recipientUid);
    List<ExchangeRequest> findByPostIdOrderByCreatedAtDesc(String postId);
}
