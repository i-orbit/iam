package com.inmaytide.orbit.iam.module.usergroup.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.inmaytide.orbit.framework.core.domain.Entity;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.service.OrganizationService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroup;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupMember;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupSaveRequest;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupMemberRepository;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupRepository;
import com.inmaytide.orbit.iam.module.usergroup.service.UserGroupService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.*;

@Service
@RequiredArgsConstructor
public class UserGroupServiceImpl implements UserGroupService {

    public static final int MAX_USER_GROUP_MEMBERS = 100;

    private final UserGroupRepository groupRepository;

    private final UserGroupMemberRepository groupMemberRepository;

    private final UserService userService;

    private final OrganizationService organizationService;

    @Override
    public PageResult<UserGroupVO> pagination(PageQuery query) {
        LambdaQueryWrapper<UserGroup> wrapper = Wrappers.lambdaQuery(UserGroup.class)
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> {
                    w.like(UserGroup::getName, query.getKeywords())
                            .or().like(UserGroup::getPurpose, query.getKeywords());
                })
                .orderByAsc(UserGroup::getName, UserGroup::getId);
        TenantScope.applyTenantFilter(wrapper, UserGroup::getTenantId, null);
        Page<UserGroup> page = groupRepository.selectPage(query.toPage(), wrapper);
        return PageResult.<UserGroupVO>withQuery(query)
                .total(page.getTotal())
                .elements(toVOs(page.getRecords()))
                .build();
    }

    @Override
    public List<String> listGroupIdsByUserId(String tenantId, String userId) {
        LambdaQueryWrapper<UserGroupMember> wrapper = new LambdaQueryWrapper<>(UserGroupMember.class)
                .select(UserGroupMember::getGroupId)
                .eq(UserGroupMember::getUserId, userId)
                .apply("group_id in (select id from user_group where tenant_id = {0} and deleted = 0)", tenantId);
        return groupMemberRepository.selectList(wrapper).stream().map(UserGroupMember::getGroupId).distinct().toList();
    }

    @Override
    public UserGroupVO get(String id) {
        UserGroup group = get(id, false);
        return toVO(group);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserGroupVO create(UserGroupSaveRequest request) {
        UserGroup group = new UserGroup();
        group.setTenantId(TenantScope.requireCurrentTenantId());
        return persist(group, request, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserGroupVO update(String id, UserGroupSaveRequest request) {
        return persist(get(id, true), request, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        UserGroup group = get(id, true);
        return AffectedResult.of(groupRepository.deleteById(group.getId()));
    }

    private UserGroupVO persist(UserGroup group, UserGroupSaveRequest request, boolean creating) {
        Set<String> ids = request.memberIds() == null ? new LinkedHashSet<>() : request.memberIds().stream().map(String::trim).collect(Collectors.toCollection(LinkedHashSet::new));
        String leaderId = StringUtils.trimToEmpty(request.leaderId());
        if (!leaderId.isEmpty()) {
            ids.add(leaderId);
        }
        if (ids.size() > MAX_USER_GROUP_MEMBERS) {
            throw new ProblemDetailsException(BAD_REQUEST, "用户组最多包含「%d」名成员（含组长）".formatted(MAX_USER_GROUP_MEMBERS));
        }
        Map<String, EntitySummary> users = userService.findSummariesByIds(ids);
        if (users.size() != ids.size()) {
            throw new ProblemDetailsException(BAD_REQUEST, "组长和组员必须是当前租户的有效用户");
        }
        group.setName(StringUtils.trimToEmpty(request.name()));
        group.setDescription(StringUtils.trimToEmpty(request.description()));
        group.setPurpose(StringUtils.trimToEmpty(request.purpose()));
        group.setLeaderId(leaderId);
        if (creating) {
            groupRepository.insert(group);
        } else {
            if (groupRepository.updateById(group) == 0) {
                throw new ProblemDetailsException(CONFLICT, "用户组信息已发生变更，请刷新后重试,「ID: %s」".formatted(group.getId()));
            }
            groupMemberRepository.delete(Wrappers.lambdaQuery(UserGroupMember.class).eq(UserGroupMember::getGroupId, group.getId()));
        }
        List<UserGroupMember> rows = ids.stream().map(userId -> {
            UserGroupMember member = new UserGroupMember();
            member.setGroupId(group.getId());
            member.setUserId(userId);
            return member;
        }).toList();
        if (!rows.isEmpty()) {
            groupMemberRepository.insert(rows);
        }
        return toVO(group);
    }

    private UserGroupVO toVO(UserGroup inst) {
        return toVOs(List.of(inst)).getFirst();
    }

    private List<UserGroupVO> toVOs(List<UserGroup> instances) {
        if (instances == null || instances.isEmpty()) {
            return List.of();
        }
        List<String> ids = instances.stream().map(Entity::getId).toList();
        Map<String, List<String>> memberIds = groupMemberRepository.selectList(Wrappers.lambdaQuery(UserGroupMember.class).in(UserGroupMember::getGroupId, ids))
                .stream()
                .collect(Collectors.groupingBy(
                        UserGroupMember::getGroupId,
                        Collectors.collectingAndThen(
                                Collectors.toList(),
                                list -> list.stream().map(UserGroupMember::getUserId).toList()
                        )
                ));
        Map<String, EntitySummary> users = userService.findSummariesByIds(memberIds.values().stream().flatMap(List::stream).collect(Collectors.toSet()));
        Map<String, String> organizationNames = organizationService.findFieldValues(instances.stream().map(UserGroup::getOrganizationId).toList(), Organization::getName);
        Function<UserGroup, UserGroupVO> converter = x ->
                UserGroupVO.builder()
                        .id(x.getId())
                        .name(x.getName())
                        .organizationId(x.getOrganizationId())
                        .organizationName(organizationNames.get(x.getOrganizationId()))
                        .description(x.getDescription())
                        .purpose(x.getPurpose())
                        .leader(users.get(x.getLeaderId()))
                        .members(memberIds.getOrDefault(x.getId(), List.of()).stream().map(users::get).toList())
                        .build();
        return instances.stream().map(converter).toList();
    }

    private UserGroup get(String id, boolean lock) {
        var wrapper = Wrappers.<UserGroup>lambdaQuery().eq(UserGroup::getId, id);
        TenantScope.applyTenantFilter(wrapper, UserGroup::getTenantId, null);
        if (lock) {
            wrapper.last("FOR UPDATE");
        }
        UserGroup group = groupRepository.selectOne(wrapper);
        if (group == null) {
            throw new ProblemDetailsException(NOT_FOUND, "未找到用户组,「ID: %s」".formatted(id));
        }
        return group;
    }

}
