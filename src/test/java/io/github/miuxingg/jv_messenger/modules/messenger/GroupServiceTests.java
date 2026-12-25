package io.github.miuxingg.jv_messenger.modules.messenger;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.modules.messenger.dto.AddMembersRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.CreateGroupRequest;
import io.github.miuxingg.jv_messenger.modules.messenger.dto.RenameGroupRequest;
import io.github.miuxingg.jv_messenger.modules.service.dto.CreatedEvent;
import io.github.miuxingg.jv_messenger.modules.users.UserEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.github.miuxingg.jv_messenger.modules.users.UserService;
import io.github.miuxingg.jv_messenger.modules.users.dto.UpdateMeRequest;

@SpringBootTest
@Transactional // rollback sau mỗi test
@RecordApplicationEvents
class GroupServiceTests {
    @Autowired
    GroupService groupService;
    @Autowired
    ConversationEventPublisher conversationEventPublisher;
    @Autowired
    UserRepository userRepository;
    @Autowired
    UserService userService;
    @Autowired
    ApplicationEvents events;

    UUID an, binh, chi, groupId;

    @BeforeEach
    void createGroup() {
        an = saveUser("An");
        binh = saveUser("Binh");
        chi = saveUser("Chi");
        groupId = groupService.create(an, new CreateGroupRequest("Nhóm", Set.of(binh))).conversation().id();
    }

    @Test
    void createNotifiesEveryMember() {
        assertThat(sent()).containsExactly("conversation:created -> An,Binh");
    }

    @Test
    void renameNotifiesMembersOnlyWhenTheNameChanges() {
        events.clear();
        groupService.rename(binh, groupId, new RenameGroupRequest("Tên mới"));
        groupService.rename(binh, groupId, new RenameGroupRequest("Tên mới"));

        assertThat(sent()).containsExactly("message:created -> An,Binh", "conversation:updated -> An,Binh");
    }

    @Test
    void addMembersNotifiesNewMembersToo() {
        events.clear();
        groupService.addMembers(an, groupId, new AddMembersRequest(Set.of(chi)));

        assertThat(sent()).containsExactly("message:created -> An,Binh,Chi", "conversation:updated -> An,Binh,Chi");
    }

    @Test
    void leaveNotifiesTheRestAndTheLeaverSeparately() {
        events.clear();
        groupService.leave(an, groupId);

        assertThat(sent()).containsExactly(
                "message:created -> Binh", "conversation:updated -> Binh", "conversation:left -> An");
    }

    @Test
    void typingNotifiesOnlyTheOtherActiveMembers() {
        groupService.addMembers(an, groupId, new AddMembersRequest(Set.of(chi)));
        groupService.leave(chi, groupId);
        events.clear();
        conversationEventPublisher.publishTyping(an, groupId, true);
        conversationEventPublisher.publishTyping(chi, groupId, true); // đã rời nhóm

        assertThat(sent()).containsExactly("conversation:typing -> Binh");
    }

    @Test
    void changingAProfileNotifiesTheUserAndCurrentContactsOnce() {
        groupService.create(an, new CreateGroupRequest("Nhóm khác", Set.of(binh)));
        groupService.addMembers(an, groupId, new AddMembersRequest(Set.of(chi)));
        groupService.leave(chi, groupId);
        events.clear();
        userService.updateMe(binh.toString(), new UpdateMeRequest("Bình Mới", null));
        userService.updateMe(chi.toString(), new UpdateMeRequest("Chi Mới", null)); // không còn chung nhóm nào

        assertThat(sent()).containsExactly("user:updated -> An,Bình Mới", "user:updated -> Chi Mới");
    }

    private UUID saveUser(String name) {
        String username = UUID.randomUUID().toString().substring(0, 20);
        return userRepository.save(new UserEntity(username, "x", name, null)).getId();
    }

    /** Các sự kiện đã gửi, dạng "tên sự kiện -> người nhận". */
    private List<String> sent() {
        return events.stream(CreatedEvent.class)
                .map(e -> e.event() + " -> " + ((List<?>) e.__to__()).stream()
                        .map(room -> userRepository.findById(UUID.fromString(room.toString().substring(5)))
                                .orElseThrow().getName())
                        .sorted()
                        .reduce((a, b) -> a + "," + b).orElse(""))
                .toList();
    }
}
