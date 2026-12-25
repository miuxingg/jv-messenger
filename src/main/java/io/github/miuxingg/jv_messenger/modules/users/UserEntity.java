package io.github.miuxingg.jv_messenger.modules.users;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name="users")
public class UserEntity {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, unique = true, length = 25)
    private String username;

    @Column(nullable = false)
    private  String password;

    @Column(nullable = false, length = 50)
    private String name;

    // Mã màu hoặc link ảnh
    @Column(length = 500)
    private String avatar;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected UserEntity(){}

    public UserEntity(String username, String password, String name, String avatar){
        this.username = username;
        this.password = password;
        this.name = name;
        this.avatar = avatar;
    }

    public UUID getId() {return id; }
    public String getPassword() {
        return password;
    }
    public String getName() {
        return name;
    }
    public String getUsername() {
        return username;
    }
    public String getAvatar() {
        return avatar;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeAvatar(String avatar) {
        this.avatar = avatar;
    }

}
