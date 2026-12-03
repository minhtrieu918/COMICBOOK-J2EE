package com.comicbook.service;

import com.comicbook.model.SellerFeedback;
import com.comicbook.model.SellerFollow;
import com.comicbook.model.SellerProfile;
import com.comicbook.model.User;
import com.comicbook.repository.SellerFeedbackRepository;
import com.comicbook.repository.SellerFollowRepository;
import com.comicbook.repository.SellerProfileRepository;
import com.comicbook.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SellerService {

    private final SellerProfileRepository sellerProfileRepository;
    private final SellerFollowRepository followRepository;
    private final SellerFeedbackRepository feedbackRepository;
    private final UserRepository userRepository;

    public SellerService(SellerProfileRepository sellerProfileRepository,
                         SellerFollowRepository followRepository,
                         SellerFeedbackRepository feedbackRepository,
                         UserRepository userRepository) {
        this.sellerProfileRepository = sellerProfileRepository;
        this.followRepository = followRepository;
        this.feedbackRepository = feedbackRepository;
        this.userRepository = userRepository;
    }

    public SellerProfile getOrCreateProfile(String sellerUid) {
        return sellerProfileRepository.findById(sellerUid).orElseGet(() -> {
            User u = userRepository.findById(sellerUid).orElse(null);
            SellerProfile sp = new SellerProfile();
            sp.setUserId(sellerUid);
            sp.setFullName(u != null ? u.getFullName() : "ComicBook Seller");
            sp.setBusinessName(u != null ? u.getFullName() : "ComicBook Seller");
            return sellerProfileRepository.save(sp);
        });
    }

    public boolean isFollowing(String userId, String sellerUid) {
        return userId != null && followRepository.existsByUserIdAndSellerUid(userId, sellerUid);
    }

    @Transactional
    public boolean toggleFollow(String userId, String sellerUid) {
        if (userId.equals(sellerUid)) {
            throw new IllegalArgumentException("Bạn không thể tự theo dõi shop của mình.");
        }
        boolean following;
        if (followRepository.existsByUserIdAndSellerUid(userId, sellerUid)) {
            followRepository.deleteByUserIdAndSellerUid(userId, sellerUid);
            following = false;
        } else {
            followRepository.save(new SellerFollow(userId, sellerUid));
            following = true;
        }
        SellerProfile sp = getOrCreateProfile(sellerUid);
        sp.setFollowerCount((int) followRepository.countBySellerUid(sellerUid));
        sellerProfileRepository.save(sp);
        return following;
    }

    public List<SellerFeedback> getApprovedFeedback(String sellerUid) {
        return feedbackRepository.findBySellerUidAndStatusOrderByCreatedAtDesc(sellerUid, "approved");
    }

    public List<SellerFeedback> getAllFeedbackForModeration() {
        return feedbackRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public void submitFeedback(String sellerUid, User author, int rating, String content, boolean isReport) {
        if (author.getId().equals(sellerUid)) {
            throw new IllegalArgumentException("Bạn không thể tự đánh giá shop của mình.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập nội dung đánh giá.");
        }
        SellerFeedback fb = new SellerFeedback();
        fb.setSellerUid(sellerUid);
        fb.setUserId(author.getId());
        fb.setUserName(author.getFullName());
        fb.setRating(Math.max(1, Math.min(5, rating)));
        fb.setContent(content.trim());
        fb.setType(isReport ? "report" : "feedback");
        fb.setStatus("pending");
        feedbackRepository.save(fb);
    }

    @Transactional
    public void reviewFeedback(String feedbackId, boolean approved) {
        SellerFeedback fb = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đánh giá."));
        fb.setStatus(approved ? "approved" : "rejected");
        fb.setReviewedAt(LocalDateTime.now());
        feedbackRepository.save(fb);

        List<SellerFeedback> approvedList = feedbackRepository
                .findBySellerUidAndStatusOrderByCreatedAtDesc(fb.getSellerUid(), "approved");
        List<SellerFeedback> ratingItems = approvedList.stream()
                .filter(item -> "feedback".equals(item.getType()) && item.getRating() > 0)
                .toList();
        double avg = ratingItems.isEmpty() ? 0.0 :
                ratingItems.stream().mapToInt(SellerFeedback::getRating).average().orElse(0.0);

        SellerProfile sp = getOrCreateProfile(fb.getSellerUid());
        sp.setRating(Math.round(avg * 10.0) / 10.0);
        sp.setFeedbackCount(ratingItems.size());
        sellerProfileRepository.save(sp);
    }
}
