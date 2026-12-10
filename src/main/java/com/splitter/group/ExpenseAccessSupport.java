package com.splitter.group;

import com.splitter.common.ForbiddenException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The membership and permission checks the expense package needs, without it touching group internals
 * directly. Keeps the dependency one-way: expense -> group, never the reverse.
 */
@Component
public class ExpenseAccessSupport {

    private final GroupMemberRepository members;

    public ExpenseAccessSupport(GroupMemberRepository members) {
        this.members = members;
    }

    public void requireMember(Long groupId, Long userId) {
        if (!members.existsByIdGroupIdAndIdUserId(groupId, userId)) {
            throw new ForbiddenException("User " + userId + " is not a member of this group");
        }
    }

    /** Only the person who paid for an expense, or a group admin, may edit or delete it. */
    public void requireEditor(Long groupId, Long requesterId, Long paidByUserId) {
        if (requesterId.equals(paidByUserId)) {
            return;
        }
        GroupMember requester = members.findByIdGroupIdAndIdUserId(groupId, requesterId)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this group"));
        if (requester.getRole() != GroupMember.Role.ADMIN) {
            throw new ForbiddenException("Only the payer or a group admin can change this expense");
        }
    }

    public List<Long> memberUserIds(Long groupId) {
        return members.findByIdGroupId(groupId).stream().map(GroupMember::getUserId).toList();
    }
}
