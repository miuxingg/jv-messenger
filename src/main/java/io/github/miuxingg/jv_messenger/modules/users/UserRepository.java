package io.github.miuxingg.jv_messenger.modules.users;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    Optional<UserEntity> findByUsername(String username);
    boolean existsByUsername(String username);

    /** Tìm ở mọi vị trí trong tên, không phân biệt hoa thường và dấu. Dùng strpos để % và _ là ký tự thường. */
    @Query(value = """
            SELECT u.* FROM users u
            WHERE strpos(lower(public.immutable_unaccent(u.name)), lower(public.immutable_unaccent(:keyword))) > 0
            ORDER BY u.name, u.id
            """, countQuery = """
            SELECT count(*) FROM users u
            WHERE strpos(lower(public.immutable_unaccent(u.name)), lower(public.immutable_unaccent(:keyword))) > 0
            """, nativeQuery = true)
    Page<UserEntity> searchByName(String keyword, Pageable pageable);
}
