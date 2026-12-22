package io.github.miuxingg.jv_messenger.modules.users;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name="users")
public class UserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 25)
    private String username;

    @Column(nullable = false)
    private  String password;

    @Column(nullable = false, length = 50)
    private String name;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected UserEntity(){}

    public UserEntity(String username, String password, String name){
        this.username = username;
        this.password = password;
        this.name = name;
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

}
