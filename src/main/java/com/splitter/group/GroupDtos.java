package com.splitter.group;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateGroupRequest(
            @NotBlank @Size(max = 100) String name,
            @Pattern(regexp = "^[A-Z]{3}$") String currency) {
    }

    public record AddMemberRequest(@NotBlank @Email String email) {
    }

    public record MemberView(Long userId, String name, String email, GroupMember.Role role) {
    }

    public record GroupView(Long id, String name, String currency, Instant createdAt, List<MemberView> members) {
    }

    public record GroupSummary(Long id, String name, String currency, int memberCount) {
    }
}
