package io.github.miuxingg.jv_messenger.modules.users;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional // rollback sau mỗi test
class UserRepositoryTests {
    @Autowired
    UserRepository userRepository;

    // DB có thể có sẵn người dùng, nên tên trong test mang mã riêng
    final String tag = UUID.randomUUID().toString().substring(0, 8);

    @BeforeEach
    void saveUsers() {
        saveUser(tag + " Đỗ Bình");
        saveUser(tag + " Nguyễn An");
    }

    @Test
    void findsAnywhereInTheNameIgnoringCaseAndAccents() {
        for (String keyword : List.of("binh", "BINH", "bình", "do b", "Đỗ")) {
            assertThat(search(keyword)).as(keyword).contains(tag + " Đỗ Bình").doesNotContain(tag + " Nguyễn An");
        }
    }

    @Test
    void emptyKeywordFindsEveryone() {
        assertThat(search("")).contains(tag + " Đỗ Bình", tag + " Nguyễn An");
    }

    @Test
    void wildcardsAreOrdinaryCharacters() {
        assertThat(search(tag + "%")).isEmpty();
        assertThat(search(tag + "_")).isEmpty();
    }

    @Test
    void pagesAreSortedByNameAndCountEveryMatch() {
        // Tên không dấu, vì thứ tự của chữ có dấu tuỳ vào collation của DB
        saveUser("Trang 2 " + tag);
        saveUser("Trang 1 " + tag);
        Page<UserEntity> sorted = userRepository.searchByName("trang", PageRequest.of(0, 1000));
        Page<UserEntity> page = userRepository.searchByName(tag, PageRequest.of(0, 1));

        assertThat(sorted.getContent()).extracting(UserEntity::getName)
                .containsSubsequence("Trang 1 " + tag, "Trang 2 " + tag);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(4);
    }

    private List<String> search(String keyword) {
        return userRepository.searchByName(keyword, PageRequest.of(0, 1000)).map(UserEntity::getName).getContent();
    }

    private void saveUser(String name) {
        String username = UUID.randomUUID().toString().substring(0, 20);
        userRepository.saveAndFlush(new UserEntity(username, "x", name, null));
    }
}
