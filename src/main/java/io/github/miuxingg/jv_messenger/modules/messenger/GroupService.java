package io.github.miuxingg.jv_messenger.modules.messenger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.messenger.constants.ConversationType;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MemberRole;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MessageType;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.AddMembersRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.ConversationDetailResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.CreateGroupRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.RenameGroupRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberId;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GroupService {
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ConversationService conversationService;
    private final MessageMapper messageMapper;
    private final ConversationEventPublisher conversationEventPublisher;

    @Transactional
    public ConversationDetailResponse create(UUID userId, CreateGroupRequest req) {
        Set<UUID> otherIds = new HashSet<>(req.memberIds());
        otherIds.remove(userId);
        if (otherIds.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A group needs at least one other member");
        }
        List<UserEntity> others = findUsers(otherIds);
        UserEntity owner = userRepository.getReferenceById(userId);

        ConversationEntity group = conversationRepository.save(ConversationEntity.group(req.name(), owner));

        List<ConversationMemberEntity> members = new ArrayList<>();
        members.add(new ConversationMemberEntity(owner, group, MemberRole.OWNER));
        others.forEach(user -> members.add(new ConversationMemberEntity(user, group, MemberRole.MEMBER)));
        conversationMemberRepository.saveAll(members);
        conversationEventPublisher.publishToMembers(group.getId(), "conversation:created");

        return conversationService.findDetail(userId, group.getId());
    }

    @Transactional
    public ConversationDetailResponse rename(UUID userId, UUID conversationId, RenameGroupRequest req) {
        ConversationMemberEntity actor = lockGroup(userId, conversationId);
        ConversationEntity group = actor.getConversation();

        String oldName = group.getName();
        group.rename(req.name());
        if (!Objects.equals(oldName, group.getName())) {
            Map<String, Object> metadata = new HashMap<>(); // Map.of() không nhận null
            metadata.put("oldName", oldName);
            metadata.put("newName", group.getName());
            saveSystemMessage(actor, MessageType.GROUP_RENAMED, metadata);
            conversationEventPublisher.publishToMembers(conversationId, "conversation:updated");
        }
        return conversationService.findDetail(userId, conversationId);
    }

    @Transactional
    public ConversationDetailResponse addMembers(UUID userId, UUID conversationId, AddMembersRequest req) {
        ConversationMemberEntity actor = lockGroup(userId, conversationId);
        ConversationEntity group = actor.getConversation();

        List<UserEntity> users = findUsers(req.userIds());
        Map<UUID, ConversationMemberEntity> existing = conversationMemberRepository
                .findAllMembers(conversationId, req.userIds()).stream()
                .collect(Collectors.toMap(m -> m.getId().getUserId(), Function.identity()));

        List<UserEntity> added = new ArrayList<>();
        for (UserEntity user : users) {
            ConversationMemberEntity member = existing.get(user.getId());
            if (member == null) {
                conversationMemberRepository.save(new ConversationMemberEntity(user, group, MemberRole.MEMBER));
                added.add(user);
            } else if (member.getLeftAt() != null) {
                member.rejoin();
                added.add(user);
            } // đang ở trong nhóm: bỏ qua
        }

        if (!added.isEmpty()) {
            List<Map<String, Object>> addedUsers = added.stream().map(GroupService::toMetadata).toList();
            saveSystemMessage(actor, MessageType.MEMBER_ADDED, Map.of("users", addedUsers));
            conversationEventPublisher.publishToMembers(conversationId, "conversation:updated");
        }
        return conversationService.findDetail(userId, conversationId);
    }

    @Transactional
    public void leave(UUID userId, UUID conversationId) {
        ConversationMemberEntity actor = lockGroup(userId, conversationId);
        actor.leave(); // rời trước, để người rời không nhận tin MEMBER_LEFT
        saveSystemMessage(actor, MessageType.MEMBER_LEFT, Map.of());

        if (actor.getRole() == MemberRole.OWNER) {
            // Người vào sớm nhất trong số còn lại làm chủ nhóm
            conversationMemberRepository.findActiveMembers(List.of(conversationId)).stream()
                    .findFirst()
                    .ifPresent(ConversationMemberEntity::promoteToOwner);
        }
        conversationEventPublisher.publishToMembers(conversationId, "conversation:updated");
        conversationEventPublisher.publishToUser(userId, conversationId, "conversation:left");
    }

    // Khóa hội thoại, rồi kiểm tra người gọi là thành viên và đây là nhóm
    private ConversationMemberEntity lockGroup(UUID userId, UUID conversationId) {
        ConversationEntity conversation = conversationRepository.findByIdForUpdate(conversationId)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        ConversationMemberEntity member = conversationMemberRepository
                .findByIdAndLeftAtIsNull(new ConversationMemberId(userId, conversationId))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        if (conversation.getType() != ConversationType.GROUP) {
            throw new AppException(ErrorCode.NOT_A_GROUP);
        }
        return member;
    }

    // Hội thoại phải đang được khóa. Tin cũng được gửi vào socket như tin thường
    private void saveSystemMessage(ConversationMemberEntity actor, MessageType type, Map<String, Object> metadata) {
        ConversationEntity group = actor.getConversation();
        long seq = group.nextSeq(Instant.now());
        MessageEntity message = messageRepository
                .saveAndFlush(MessageEntity.system(group, actor.getUser(), seq, type, metadata));
        actor.markRead(seq);
        conversationEventPublisher.publishToMembers(group.getId(), "message:created", messageMapper.toResponse(message));
    }

    private List<UserEntity> findUsers(Collection<UUID> ids) {
        List<UserEntity> users = userRepository.findAllById(ids);
        if (users.size() != ids.size()) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }
        return users;
    }

    private static Map<String, Object> toMetadata(UserEntity user) {
        return Map.of("id", user.getId().toString(), "name", user.getName());
    }
}