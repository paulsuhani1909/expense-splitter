package com.splitter.group;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "group_members")
public class GroupMember {

    public enum Role { ADMIN, MEMBER }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "group_id")
        private Long groupId;
        @Column(name = "user_id")
        private Long userId;

        protected Id() {
        }

        public Id(Long groupId, Long userId) {
            this.groupId = groupId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Id id)) return false;
            return Objects.equals(groupId, id.groupId) && Objects.equals(userId, id.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(groupId, userId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(nullable = false, length = 10)
    private String role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected GroupMember() {
    }

    public GroupMember(Long groupId, Long userId, Role role) {
        this.id = new Id(groupId, userId);
        this.role = role.name();
    }

    @PrePersist
    void onCreate() {
        this.joinedAt = Instant.now();
    }

    public Id getId() { return id; }
    public Long getGroupId() { return id.groupId; }
    public Long getUserId() { return id.userId; }
    public Role getRole() { return Role.valueOf(role); }
    public void setRole(Role role) { this.role = role.name(); }
    public Instant getJoinedAt() { return joinedAt; }
}
