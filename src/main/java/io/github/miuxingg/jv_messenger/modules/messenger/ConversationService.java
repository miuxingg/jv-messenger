package io.github.miuxingg.jv_messenger.modules.messenger;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.ConversationType;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationDetailResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationPageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationReadResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.DirectConversationResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.FindConversationRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MemberResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberId;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.github.miuxingg.jv_messenger.modules.users.dto.UserResponse;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ConversationService {
    private final ConversationMemberRepository conversationMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final MessageMapper messageMapper;
    private final ConversationEventPublisher conversationEventPublisher;

    @Transactional(readOnly = true)
    public DirectConversationResponse findDirect(UUID userId, UUID otherUserId) {
        if (!userRepository.existsById(otherUserId)) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }
        String directKey = ConversationEntity.directKey(userId, otherUserId);
        ConversationResponse conversation = conversationMemberRepository.findDirect(userId, directKey)
                .map(member -> toResponses(userId, List.of(member)).getFirst())
                .orElse(null);
        return new DirectConversationResponse(conversation);
    }

    @Transactional(readOnly = true)
    public ConversationPageResponse findMine(UUID userId, FindConversationRequest req) {
        List<ConversationMemberEntity> found = conversationMemberRepository
                .findMine(userId, req.before(), Limit.of(req.limit() + 1));
        boolean hasMore = found.size() > req.limit();
        List<ConversationMemberEntity> page = hasMore ? found.subList(0, req.limit()) : found;
        return new ConversationPageResponse(toResponses(userId, page), hasMore);
    }

    @Transactional
    public void markRead(UUID userId, UUID conversationId, long seq) {
        boolean advanced = conversationMemberRepository.markRead(userId, conversationId, seq) == 1;
        ConversationMemberEntity member = conversationMemberRepository
                .findByIdAndLeftAtIsNull(new ConversationMemberId(userId, conversationId))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));

        if (advanced) {
            conversationEventPublisher.publishToMembers(conversationId, "conversation:read",
                    new ConversationReadResponse(conversationId, userId, member.getLastReadSeq()));
        }
    }

    @Transactional(readOnly = true)
    public ConversationDetailResponse findDetail(UUID userId, UUID conversationId) {
        ConversationMemberEntity mine = conversationMemberRepository
                .findActiveWithConversation(new ConversationMemberId(userId, conversationId))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        List<MemberResponse> members = conversationMemberRepository
                .findActiveMembers(List.of(conversationId)).stream()
                .map(MemberResponse::from)
                .toList();
        return new ConversationDetailResponse(toResponses(userId, List.of(mine)).getFirst(), members);
    }

    // Tải tin cuối, file đính kèm và thành viên của mọi hội thoại trong 3 query,
    // tránh N+1
    private List<ConversationResponse> toResponses(UUID userId, List<ConversationMemberEntity> mine) {
        if (mine.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = mine.stream().map(m -> m.getConversation().getId()).toList();

        // Function.identity() giữ nguyên phần tử (giống m => m trong js)
        Map<UUID, MessageResponse> lastMessages = messageMapper
                .toResponses(messageRepository.findLastMessages(ids)).stream()
                .collect(Collectors.toMap(MessageResponse::conversationId, Function.identity()));

        Map<UUID, List<UserEntity>> others = conversationMemberRepository.findActiveMembers(ids).stream()
                .filter(m -> !m.getId().getUserId().equals(userId))
                .collect(Collectors.groupingBy(m -> m.getId().getConversationId(),
                        Collectors.mapping(ConversationMemberEntity::getUser, Collectors.toList())));

        return mine.stream().map(member -> {
            ConversationEntity c = member.getConversation();
            MessageResponse last = lastMessages.get(c.getId());
            List<UserEntity> otherUsers = others.getOrDefault(c.getId(), List.of());
            boolean direct = c.getType() == ConversationType.DIRECT;
            Instant lastActivityAt = c.getLastMessageAt() != null ? c.getLastMessageAt() : c.getCreatedAt();

            return new ConversationResponse(
                    c.getId(),
                    c.getType(),
                    c.getName(),
                    otherUsers.stream().limit(3).map(UserResponse::from).toList(),
                    otherUsers.size() + 1,
                    direct && !otherUsers.isEmpty() ? UserResponse.from(otherUsers.getFirst()) : null,
                    last,
                    member.getLastReadSeq(),
                    c.getLastSeq() - member.getLastReadSeq(),
                    lastActivityAt);
        }).toList();
    }

}