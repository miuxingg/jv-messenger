package io.github.miuxingg.jv_messenger.modules.messenger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.attachments.AttachmentService;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MemberRole;
import io.github.miuxingg.jv_messenger.modules.messenger.constants.MessageType;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.EditMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.FindMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessagePageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.MessageResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SearchMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SendDirectMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.SendMessageRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberEntity;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberId;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import io.github.miuxingg.jv_messenger.modules.service.dto.CreatedEvent;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MessageService {
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AttachmentService attachmentService;
    private final MessageMapper messageMapper;

    @Transactional
    public MessageResponse send(UUID userId, UUID conversationId, SendMessageRequest req) {
        ConversationEntity conversation = conversationRepository.findByIdForUpdate(conversationId)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        return saveText(conversation, userId, req);
    }

    @Transactional
    public MessageResponse sendDirect(UUID userId, SendDirectMessageRequest req) {
        if (userId.equals(req.recipientId())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot send a message to yourself");
        }

        UserEntity recipient = userRepository.findById(req.recipientId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String directKey = ConversationEntity.directKey(userId, req.recipientId());
        int inserted = conversationRepository.insertDirectIfAbsent(UUID.randomUUID(), directKey, userId);
        ConversationEntity conversation = conversationRepository.findByDirectKeyForUpdate(directKey)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));

        if (inserted == 1) {
            UserEntity sender = userRepository.getReferenceById(userId);
            conversationMemberRepository.saveAll(List.of(
                    new ConversationMemberEntity(sender, conversation, MemberRole.MEMBER),
                    new ConversationMemberEntity(recipient, conversation, MemberRole.MEMBER)));
        }

        return saveText(conversation, userId,
                new SendMessageRequest(req.clientMessageId(), req.content(), null, req.attachmentIds()));
    }

    @Transactional
    public MessageResponse editMessage(UUID userId, UUID conversationId, UUID messageId, EditMessageRequest req) {
        MessageEntity message = lockOwnText(userId, conversationId, messageId);
        if (message.getDeletedAt() != null) {
            throw new AppException(ErrorCode.MESSAGE_NOT_FOUND);
        }
        if (!Objects.equals(message.getContent(), req.content())) {
            message.edit(req.content(), Instant.now());

            publishToMembers(conversationId, "message:updated", messageMapper.toResponse(message));
        }
        return messageMapper.toResponse(message);
    }

    @Transactional
    public void deleteMessage(UUID userId, UUID conversationId, UUID messageId) {
        MessageEntity message = lockOwnText(userId, conversationId, messageId);
        if (message.getDeletedAt() == null) { // xóa lần nữa thì bỏ qua
            message.delete(Instant.now());
            attachmentService.detachFromMessage(messageId);

            publishToMembers(conversationId, "message:deleted", messageMapper.toResponse(message));
        }
    }

    @Transactional(readOnly = true)
    public MessagePageResponse search(UUID userId, UUID conversationId, SearchMessageRequest req) {
        requireMember(userId, conversationId);

        List<UUID> ids = messageRepository.searchIds(conversationId, req.q(), req.beforeSeq(), req.limit() + 1);
        boolean hasMore = ids.size() > req.limit();
        List<UUID> pageIds = hasMore ? ids.subList(0, req.limit()) : ids;
        if (pageIds.isEmpty()) {
            return new MessagePageResponse(List.of(), false);
        }
        List<MessageResponse> items = messageMapper.toResponses(messageRepository.findAllWithSender(pageIds));
        return new MessagePageResponse(items, hasMore);
    }

    // Khóa tin nhắn, và chỉ cho người gửi thay đổi tin TEXT của mình
    private MessageEntity lockOwnText(UUID userId, UUID conversationId, UUID messageId) {
        requireMember(userId, conversationId);
        MessageEntity message = messageRepository.findForUpdate(messageId, conversationId)
                .orElseThrow(() -> new AppException(ErrorCode.MESSAGE_NOT_FOUND));
        if (message.getType() != MessageType.TEXT) {
            throw new AppException(ErrorCode.BAD_REQUEST, "System messages cannot be changed");
        }
        if (!message.getSender().getId().equals(userId)) {
            throw new AppException(ErrorCode.NOT_MESSAGE_SENDER);
        }
        return message;
    }

    // Gửi event tới mọi thành viên còn trong hội thoại
    private void publishToMembers(UUID conversationId, String event, MessageResponse data) {
        List<String> rooms = conversationMemberRepository.findActiveMembers(List.of(conversationId)).stream()
                .map(m -> "user:" + m.getId().getUserId())
                .toList();
        eventPublisher.publishEvent(new CreatedEvent<>(rooms, event, data));
    }

    private void requireMember(UUID userId, UUID conversationId) {
        if (!conversationMemberRepository.existsByIdAndLeftAtIsNull(new ConversationMemberId(userId, conversationId))) {
            throw new AppException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
    }

    private MessageResponse saveText(ConversationEntity conversation, UUID userId, SendMessageRequest req) {
        UUID conversationId = conversation.getId();
        ConversationMemberEntity member = conversationMemberRepository
                .findByIdAndLeftAtIsNull(new ConversationMemberId(userId, conversationId))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        // Check tin nhắn đã được gửi
        Optional<MessageEntity> exsitingMessage = messageRepository.findBySenderIdAndClientMessageId(userId,
                req.clientMessageId());
        if (exsitingMessage.isPresent()) {
            if (!exsitingMessage.get().getConversation().getId().equals(conversationId)) {
                throw new AppException(ErrorCode.BAD_REQUEST, "messageId already used");
            }
            return messageMapper.toResponse(exsitingMessage.get());
        }

        List<UUID> attachmentIds = req.attachmentIds() == null ? List.of() : req.attachmentIds();
        String content = req.content() == null || req.content().isBlank() ? null : req.content();
        if (content == null && attachmentIds.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "content or attachmentIds is required");
        }

        MessageEntity replyTo = null;
        if (req.replyToId() != null) {
            replyTo = messageRepository.findByIdAndConversationIdAndDeletedAtIsNull(req.replyToId(), conversationId)
                    .orElseThrow(() -> new AppException(ErrorCode.REPLY_MESSAGE_NOT_FOUND));
        }
        long seq = conversation.nextSeq(Instant.now());
        MessageEntity message = messageRepository.saveAndFlush(
                MessageEntity.text(conversation, member.getUser(), seq, req.clientMessageId(), content, replyTo));
        if (!attachmentIds.isEmpty()) {
            attachmentService.attachToMessage(userId, message, attachmentIds);
        }
        member.markRead(seq);

        MessageResponse response = messageMapper.toResponse(message);

        // Gửi vào socket
        publishToMembers(conversationId, "message:created", response);
        return response;
    }

    @Transactional(readOnly = true)
    public MessagePageResponse findListMessage(UUID userId, UUID conversationId, FindMessageRequest req) {
        if (req.beforeSeq() != null && req.afterSeq() != null) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Use either beforeSeq or afterSeq");
        }

        if (!conversationMemberRepository.existsByIdAndLeftAtIsNull(new ConversationMemberId(userId, conversationId))) {
            throw new AppException(ErrorCode.CONVERSATION_NOT_FOUND);
        }

        Limit limit = Limit.of(req.limit() + 1);
        boolean forward = req.afterSeq() != null;
        List<MessageEntity> found;
        if (forward) {
            found = messageRepository.findAfter(conversationId, req.afterSeq(), limit);
        } else {
            long beforeSeq = req.beforeSeq() == null ? Long.MAX_VALUE : req.beforeSeq();
            found = messageRepository.findBefore(conversationId, beforeSeq, limit);
        }
        boolean hasMore = found.size() > req.limit();
        List<MessageEntity> page = new ArrayList<>(hasMore ? found.subList(0, req.limit()) : found);
        if (!forward) {
            Collections.reverse(page);
        }
        return new MessagePageResponse(messageMapper.toResponses(page), hasMore);
    }
}
