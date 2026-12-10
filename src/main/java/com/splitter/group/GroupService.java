package com.splitter.group;

import com.splitter.common.BadRequestException;
import com.splitter.common.ConflictException;
import com.splitter.common.NotFoundException;
import com.splitter.group.GroupDtos.AddMemberRequest;
import com.splitter.group.GroupDtos.CreateGroupRequest;
import com.splitter.group.GroupDtos.GroupSummary;
import com.splitter.group.GroupDtos.GroupView;
import com.splitter.group.GroupDtos.MemberView;
import com.splitter.user.User;
import com.splitter.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class GroupService {

    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;
    private final UserRepository users;
    private final GroupAccessGuard access;
    private final ExpenseBalanceReader balances;

    public GroupService(ExpenseGroupRepository groups, GroupMemberRepository members, UserRepository users,
                         GroupAccessGuard access, ExpenseBalanceReader balances) {
        this.groups = groups;
        this.members = members;
        this.users = users;
        this.access = access;
        this.balances = balances;
    }

    @Transactional
    public GroupView createGroup(Long creatorId, CreateGroupRequest req) {
        String currency = req.currency() == null || req.currency().isBlank() ? "INR" : req.currency();
        ExpenseGroup group = groups.save(new ExpenseGroup(req.name().trim(), currency, creatorId));
        members.save(new GroupMember(group.getId(), creatorId, GroupMember.Role.ADMIN));
        return toView(group);
    }

    @Transactional(readOnly = true)
    public List<GroupSummary> myGroups(Long userId) {
        return members.findByIdUserId(userId).stream()
                .map(m -> groups.findById(m.getGroupId()).orElseThrow(() -> new NotFoundException("Group not found")))
                .map(g -> new GroupSummary(g.getId(), g.getName(), g.getCurrency(),
                        (int) members.countByIdGroupId(g.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupView getGroup(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        return toView(access.requireGroup(groups, groupId));
    }

    @Transactional
    public GroupView addMember(Long groupId, Long requesterId, AddMemberRequest req) {
        access.requireAdmin(groupId, requesterId);
        ExpenseGroup group = access.requireGroup(groups, groupId);

        String email = req.email().trim().toLowerCase(Locale.ROOT);
        User toAdd = users.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("No user is registered with that email"));
        if (members.existsByIdGroupIdAndIdUserId(groupId, toAdd.getId())) {
            throw new ConflictException("That person is already a member of this group");
        }
        members.save(new GroupMember(groupId, toAdd.getId(), GroupMember.Role.MEMBER));
        return toView(group);
    }

    @Transactional
    public void removeMember(Long groupId, Long requesterId, Long memberUserId) {
        access.requireAdmin(groupId, requesterId);
        GroupMember target = members.findByIdGroupIdAndIdUserId(groupId, memberUserId)
                .orElseThrow(() -> new NotFoundException("That user is not a member of this group"));

        long netBalance = balances.netBalancePaise(groupId, memberUserId);
        if (netBalance != 0) {
            throw new BadRequestException(
                    "This member still has a non-zero balance in the group and cannot be removed yet");
        }
        members.delete(target);
    }

    private GroupView toView(ExpenseGroup group) {
        List<MemberView> views = members.findByIdGroupId(group.getId()).stream()
                .map(m -> {
                    User u = users.findById(m.getUserId()).orElseThrow(() -> new NotFoundException("User not found"));
                    return new MemberView(u.getId(), u.getName(), u.getEmail(), m.getRole());
                })
                .toList();
        return new GroupView(group.getId(), group.getName(), group.getCurrency(), group.getCreatedAt(), views);
    }
}
