package com.comicbook.repository;

import com.comicbook.model.ComicOrder;
import com.comicbook.model.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ComicOrderRepository extends JpaRepository<ComicOrder, String> {
    List<ComicOrder> findAllByOrderByCreatedAtDesc();
    List<ComicOrder> findByBuyerIdOrderByCreatedAtDesc(String buyerId);
    List<ComicOrder> findBySellerUidOrderByCreatedAtDesc(String sellerUid);
    List<ComicOrder> findBySellerUidAndStatus(String sellerUid, OrderStatus status);
    long countByStatus(OrderStatus status);
}
