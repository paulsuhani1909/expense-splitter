package com.splitter.group;

import com.splitter.common.ForbiddenException;
import com.splitter.common.NotFoundException;
import org.springframework.stereotype.Component;

/** Centralizes the "is this user allowed here" checks so every endpoint asks the same way. */
@Component
public class GroupAccessGuard {

    private final GroupMemberRepository members;

    public GroupAccessGuard(GroupMemberRepository members) {
        this.members = members;
    }

    public GroupMember requireMember(Long groupId, Long userId) {
        return members.findByIdGroupIdAndIdUserId(groupId, userId)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this group"));
    }

    public void requireAdmin(Long groupId, Long userId) {
        GroupMember member = requireMember(groupId, userId);
        if (member.getRole() != GroupMember.Role.ADMIN) {
            throw new ForbiddenException("Only a group admin can do this");
        }
    }

    public ExpenseGroup requireGroup(ExpenseGroupRepository groups, Long groupId) {
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group not found"));
    }
}
