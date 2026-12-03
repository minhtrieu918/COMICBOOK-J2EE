package com.comicbook.service;

import com.comicbook.model.ExchangePost;
import com.comicbook.model.ExchangeRequest;
import com.comicbook.model.User;
import com.comicbook.repository.ExchangePostRepository;
import com.comicbook.repository.ExchangeRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ExchangeService {

    private final ExchangePostRepository postRepository;
    private final ExchangeRequestRepository requestRepository;
    private final NotificationService notificationService;

    public ExchangeService(ExchangePostRepository postRepository,
                           ExchangeRequestRepository requestRepository,
                           NotificationService notificationService) {
        this.postRepository = postRepository;
        this.requestRepository = requestRepository;
        this.notificationService = notificationService;
    }

    public List<ExchangePost> getAllPosts() {
        return postRepository.findAllByOrderByCreatedAtDesc();
    }

    public ExchangePost getPostById(String id) {
        return postRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bài trao đổi."));
    }

    @Transactional
    public ExchangePost createPost(User author, String title, String offeredComic, String wantedComic,
                                   String comicAuthor, String conditionName, String content, String contactDetails) {
        if (title == null || title.isBlank() || offeredComic == null || offeredComic.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập tiêu đề và tên truyện bạn muốn đem trao đổi.");
        }
        ExchangePost post = new ExchangePost();
        post.setUserId(author.getId());
        post.setUserName(author.getFullName());
        post.setTitle(title.trim());
        post.setOfferedComic(offeredComic.trim());
        post.setWantedComic(wantedComic == null ? "" : wantedComic.trim());
        post.setAuthor(comicAuthor == null ? "" : comicAuthor.trim());
        post.setConditionName(conditionName == null || conditionName.isBlank() ? "Tốt" : conditionName.trim());
        post.setContent(content == null ? "" : content.trim());
        post.setContactDetails(contactDetails == null || contactDetails.isBlank() ? author.getPhone() : contactDetails.trim());
        post.setStatus("active");
        return postRepository.save(post);
    }

    @Transactional
    public void createExchangeRequest(String postId, User requester, String offeredComic, String message) {
        ExchangePost post = getPostById(postId);
        if (!"active".equals(post.getStatus())) {
            throw new IllegalStateException("Bài trao đổi này đã đóng hoặc hoàn tất.");
        }
        if (requester.getId().equals(post.getUserId())) {
            throw new IllegalStateException("Bạn không thể gửi đề nghị trao đổi cho bài đăng của chính mình.");
        }
        if (offeredComic == null || offeredComic.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập tên truyện bạn đề nghị đổi.");
        }
        ExchangeRequest req = new ExchangeRequest();
        req.setPostId(post.getId());
        req.setPostTitle(post.getTitle());
        req.setRequesterUid(requester.getId());
        req.setRequesterName(requester.getFullName());
        req.setRecipientUid(post.getUserId());
        req.setRecipientName(post.getUserName());
        req.setOfferedComic(offeredComic.trim());
        req.setMessage(message == null ? "" : message.trim());
        req.setStatus("pending");
        requestRepository.save(req);

        notificationService.notify(post.getUserId(), "EXCHANGE_REQUEST",
                "Đề nghị trao đổi truyện mới",
                requester.getFullName() + " muốn đổi \"" + offeredComic.trim() + "\" cho bài \"" + post.getTitle() + "\".",
                "/exchange/requests");
    }

    public List<ExchangeRequest> getUserRequests(String userId) {
        return requestRepository.findByRequesterUidOrRecipientUidOrderByCreatedAtDesc(userId, userId);
    }

    @Transactional
    public void respondRequest(String requestId, String userId, boolean accepted) {
        ExchangeRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu trao đổi."));
        if (!userId.equals(req.getRecipientUid())) {
            throw new SecurityException("Chỉ chủ bài đăng mới có thể phản hồi yêu cầu này.");
        }
        if (!"pending".equals(req.getStatus())) {
            throw new IllegalStateException("Yêu cầu đã được phản hồi.");
        }
        req.setStatus(accepted ? "accepted" : "rejected");
        req.setRespondedAt(LocalDateTime.now());
        requestRepository.save(req);

        if (accepted) {
            postRepository.findById(req.getPostId()).ifPresent(post -> {
                post.setStatus("completed");
                postRepository.save(post);
            });
        }
        notificationService.notify(req.getRequesterUid(), "EXCHANGE_RESPONSE",
                accepted ? "Đề nghị trao đổi đã được chấp nhận!" : "Đề nghị trao đổi bị từ chối",
                "Bài đăng \"" + req.getPostTitle() + "\" - Trạng thái: " + req.getStatus(),
                "/exchange/requests");
    }
}
