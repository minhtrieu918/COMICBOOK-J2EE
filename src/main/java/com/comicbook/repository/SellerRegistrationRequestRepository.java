package com.comicbook.repository;

import com.comicbook.model.SellerRegistrationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SellerRegistrationRequestRepository extends JpaRepository<SellerRegistrationRequest, String> {
    List<SellerRegistrationRequest> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}
