package com.splitter.group;

import com.splitter.group.GroupDtos.AddMemberRequest;
import com.splitter.group.GroupDtos.CreateGroupRequest;
import com.splitter.group.GroupDtos.GroupSummary;
import com.splitter.group.GroupDtos.GroupView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {

    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupView create(@AuthenticationPrincipal Long userId, @Valid @RequestBody CreateGroupRequest req) {
        return service.createGroup(userId, req);
    }

    @GetMapping
    public List<GroupSummary> myGroups(@AuthenticationPrincipal Long userId) {
        return service.myGroups(userId);
    }

    @GetMapping("/{id}")
    public GroupView get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.getGroup(id, userId);
    }

    @PostMapping("/{id}/members")
    public GroupView addMember(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                @Valid @RequestBody AddMemberRequest req) {
        return service.addMember(id, userId, req);
    }

    @DeleteMapping("/{id}/members/{memberUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                              @PathVariable Long memberUserId) {
        service.removeMember(id, userId, memberUserId);
    }
}
