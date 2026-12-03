package com.comicbook.service;

import com.comicbook.model.ChatMessage;
import com.comicbook.model.ChatRoom;
import com.comicbook.model.User;
import com.comicbook.repository.ChatMessageRepository;
import com.comicbook.repository.ChatRoomRepository;
import com.comicbook.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ChatService {

    private final ChatRoomRepository roomRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ChatService(ChatRoomRepository roomRepository,
                       ChatMessageRepository messageRepository,
                       UserRepository userRepository,
                       NotificationService notificationService) {
        this.roomRepository = roomRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    public List<ChatRoom> getUserRooms(String userId) {
        return roomRepository.findByUserAIdOrUserBIdOrderByUpdatedAtDesc(userId, userId);
    }

    @Transactional
    public ChatRoom getOrCreateRoom(User creator, String partnerUid, String title) {
        if (creator.getId().equals(partnerUid)) {
            throw new IllegalArgumentException("Bạn không thể tự nhắn tin cho chính mình.");
        }
        return roomRepository.findBetweenUsers(creator.getId(), partnerUid).orElseGet(() -> {
            User partner = userRepository.findById(partnerUid).orElse(null);
            ChatRoom room = new ChatRoom();
            room.setTitle(title != null && !title.isBlank() ? title.trim() : "Trao đổi trực tiếp");
            room.setUserAId(creator.getId());
            room.setUserAName(creator.getFullName());
            room.setUserBId(partnerUid);
            room.setUserBName(partner != null ? partner.getFullName() : "Người bán #" + partnerUid.substring(0, Math.min(6, partnerUid.length())));
            room.setLastMessage("Bắt đầu cuộc trò chuyện");
            return roomRepository.save(room);
        });
    }

    public ChatRoom getRoomForUser(String roomId, String userId) {
        ChatRoom room = roomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("Phòng chat không tồn tại."));
        if (!userId.equals(room.getUserAId()) && !userId.equals(room.getUserBId())) {
            throw new SecurityException("Bạn không có quyền truy cập phòng chat này.");
        }
        return room;
    }

    public List<ChatMessage> getMessages(String roomId) {
        return messageRepository.findByRoomIdOrderByCreatedAtAsc(roomId);
    }

    @Transactional
    public void sendMessage(String roomId, User sender, String content) {
        if (content == null || content.isBlank()) return;
        ChatRoom room = getRoomForUser(roomId, sender.getId());

        ChatMessage msg = new ChatMessage();
        msg.setRoomId(roomId);
        msg.setSenderId(sender.getId());
        msg.setSenderName(sender.getFullName());
        msg.setContent(content.trim());
        messageRepository.save(msg);

        room.setLastMessage(content.trim().length() > 120 ? content.trim().substring(0, 120) + "..." : content.trim());
        room.setLastSenderId(sender.getId());
        room.setUpdatedAt(LocalDateTime.now());
        roomRepository.save(room);

        String recipientId = sender.getId().equals(room.getUserAId()) ? room.getUserBId() : room.getUserAId();
        notificationService.notify(recipientId, "NEW_MESSAGE",
                "Tin nhắn mới từ " + sender.getFullName(),
                room.getLastMessage(),
                "/chat/" + roomId);
    }
}
