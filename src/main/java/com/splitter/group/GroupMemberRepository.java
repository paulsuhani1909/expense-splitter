package com.splitter.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMember.Id> {

    List<GroupMember> findByIdGroupId(Long groupId);

    List<GroupMember> findByIdUserId(Long userId);

    Optional<GroupMember> findByIdGroupIdAndIdUserId(Long groupId, Long userId);

    boolean existsByIdGroupIdAndIdUserId(Long groupId, Long userId);

    long countByIdGroupId(Long groupId);
}
