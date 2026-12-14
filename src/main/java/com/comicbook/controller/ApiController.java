package com.comicbook.controller;

import com.comicbook.model.Auction;
import com.comicbook.model.AuctionBid;
import com.comicbook.model.ChatMessage;
import com.comicbook.model.Comic;
import com.comicbook.model.User;
import com.comicbook.security.CustomUserDetails;
import com.comicbook.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {

    private static final DateTimeFormatter BID_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter CHAT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private final CartService cartService;
    private final ComicService comicService;
    private final NotificationService notificationService;
    private final AuctionService auctionService;
    private final ChatService chatService;
    private final AuthService authService;

    public ApiController(CartService cartService,
                         ComicService comicService,
                         NotificationService notificationService,
                         AuctionService auctionService,
                         ChatService chatService,
                         AuthService authService) {
        this.cartService = cartService;
        this.comicService = comicService;
        this.notificationService = notificationService;
        this.auctionService = auctionService;
        this.chatService = chatService;
        this.authService = authService;
    }

    @PostMapping("/cart/add")
    public ResponseEntity<Map<String, Object>> addToCart(@RequestParam String comicId,
                                                         @RequestParam(defaultValue = "1") int quantity,
                                                         HttpSession session) {
        Map<String, Object> body = new LinkedHashMap<>();
        try {
            Comic comic = comicService.getComicById(comicId);
            cartService.addToCart(session, comic, quantity);
            body.put("success", true);
            body.put("message", "Đã thêm \"" + comic.getTitle() + "\" vào giỏ hàng.");
            body.put("cartCount", cartService.getTotalQuantity(session));
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            body.put("success", false);
            body.put("message", e.getMessage());
            body.put("cartCount", cartService.getTotalQuantity(session));
            return ResponseEntity.badRequest().body(body);
        }
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Object> unreadNotifications(@AuthenticationPrincipal CustomUserDetails principal) {
        long count = principal == null ? 0L : notificationService.countUnread(principal.getUserId());
        return Map.of("unreadCount", count);
    }

    @GetMapping("/auctions/{id}/state")
    public ResponseEntity<Map<String, Object>> auctionState(@PathVariable String id) {
        try {
            Auction auction = auctionService.getAuctionById(id);
            List<AuctionBid> bids = auctionService.getBidsOfAuction(id);
            List<Map<String, Object>> bidDtos = bids.stream().limit(20).map(b -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("bidderName", b.getBidderName());
                m.put("amount", b.getAmount());
                m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().format(BID_TIME_FMT) : "");
                return m;
            }).toList();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", auction.getStatus().name());
            res.put("statusLabel", auction.getStatus().getLabel());
            res.put("currentBid", auction.getCurrentBid());
            res.put("minimumNextBid", auction.getMinimumNextBid());
            res.put("bidCount", auction.getBidCount());
            res.put("highestBidderName", auction.getHighestBidderName());
            res.put("startAt", auction.getStartAt() != null ? auction.getStartAt().toString() : null);
            res.put("endAt", auction.getEndAt() != null ? auction.getEndAt().toString() : null);
            res.put("bids", bidDtos);
            return ResponseEntity.ok(res);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/chat/{roomId}/messages")
    public ResponseEntity<Map<String, Object>> chatMessages(@PathVariable String roomId,
                                                            @AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }
        try {
            chatService.getRoomForUser(roomId, principal.getUserId());
            List<ChatMessage> messages = chatService.getMessages(roomId);
            List<Map<String, Object>> dtos = messages.stream().map(m -> {
                Map<String, Object> dto = new LinkedHashMap<>();
                dto.put("id", m.getId());
                dto.put("senderId", m.getSenderId());
                dto.put("senderName", m.getSenderName());
                dto.put("content", m.getContent());
                dto.put("mine", principal.getUserId().equals(m.getSenderId()));
                dto.put("time", m.getCreatedAt() != null ? m.getCreatedAt().format(CHAT_TIME_FMT) : "");
                return dto;
            }).toList();
            return ResponseEntity.ok(Map.of("messages", dtos));
        } catch (SecurityException se) {
            return ResponseEntity.status(403).build();
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/chat/{roomId}/messages")
    public ResponseEntity<Map<String, Object>> sendChatMessage(@PathVariable String roomId,
                                                               @RequestParam String content,
                                                               @AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }
        try {
            User sender = authService.getById(principal.getUserId());
            chatService.sendMessage(roomId, sender, content);
            return chatMessages(roomId, principal);
        } catch (SecurityException se) {
            return ResponseEntity.status(403).build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
