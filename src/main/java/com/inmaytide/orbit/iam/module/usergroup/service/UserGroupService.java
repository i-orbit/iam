package com.inmaytide.orbit.iam.module.usergroup.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import com.inmaytide.orbit.iam.module.usergroup.domain.SaveUserGroupRequest;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroup;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupMember;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO.UserOption;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupMemberRepository;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.BAD_REQUEST;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class UserGroupService {
    public static final String RESOURCE_TYPE = "UserGroup";

    private final UserGroupRepository groups;
    private final UserGroupMemberRepository members;
    private final UserRepository users;

    public PageResult<UserGroupVO> pagination(PageQuery query, String keywords) {
        String tenantId = TenantScope.requireCurrentTenantId();
        PageDTO<UserGroup> page = groups.selectPage(new PageDTO<>(query.getPageNumber(), query.getPageSize()),
                Wrappers.<UserGroup>lambdaQuery().eq(UserGroup::getTenantId, tenantId)
                        .and(StringUtils.isNotBlank(keywords), w -> w.like(UserGroup::getName, keywords)
                                .or().like(UserGroup::getPurpose, keywords))
                        .orderByAsc(UserGroup::getName, UserGroup::getId));
        Set<String> leaderIds = page.getRecords().stream().map(UserGroup::getLeaderId)
                .filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Map<String, UserOption> leaders = findUsers(tenantId, leaderIds);
        return PageResult.<UserGroupVO>withQuery(query).total(page.getTotal())
                .elements(page.getRecords().stream().map(group -> toVO(group, leaders, List.of())).toList())
                .build();
    }

    public PageResult<UserOption> userOptions(PageQuery query, String keywords) {
        String tenantId = TenantScope.requireCurrentTenantId();
        PageDTO<User> page = users.selectPage(new PageDTO<>(query.getPageNumber(), query.getPageSize()),
                Wrappers.<User>lambdaQuery().select(User::getId, User::getName, User::getUsername)
                        .eq(User::getTenantId, tenantId)
                        .and(StringUtils.isNotBlank(keywords), w -> w.like(User::getName, keywords)
                                .or().like(User::getUsername, keywords))
                        .orderByAsc(User::getName, User::getId));
        return PageResult.<UserOption>withQuery(query).total(page.getTotal())
                .elements(page.getRecords().stream().map(UserGroupService::toUserOption).toList()).build();
    }

    public UserGroupVO get(String id) {
        UserGroup group = requireGroup(id, false);
        List<String> ids = members.selectList(Wrappers.<UserGroupMember>lambdaQuery()
                        .eq(UserGroupMember::getGroupId, group.getId()))
                .stream().map(UserGroupMember::getUserId).toList();
        Set<String> selected = new LinkedHashSet<>(ids);
        if (StringUtils.isNotBlank(group.getLeaderId())) {
            selected.add(group.getLeaderId());
        }
        Map<String, UserOption> options = findUsers(group.getTenantId(), selected);
        return toVO(group, options, userOptions(ids, options));
    }

    @Transactional(rollbackFor = Exception.class)
    public UserGroupVO create(SaveUserGroupRequest request) {
        UserGroup group = new UserGroup();
        group.setTenantId(TenantScope.requireCurrentTenantId());
        return save(group, request, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserGroupVO update(String id, SaveUserGroupRequest request) {
        return save(requireGroup(id, true), request, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        UserGroup group = requireGroup(id, true);
        members.delete(Wrappers.<UserGroupMember>lambdaQuery().eq(UserGroupMember::getGroupId, id));
        return AffectedResult.of(groups.deleteById(group.getId()));
    }

    private UserGroupVO save(UserGroup group, SaveUserGroupRequest request, boolean creating) {
        Set<String> ids = request.memberIds() == null ? new LinkedHashSet<>()
                : request.memberIds().stream().map(String::trim).collect(Collectors.toCollection(LinkedHashSet::new));
        String leaderId = StringUtils.trimToEmpty(request.leaderId());
        if (!leaderId.isEmpty()) {
            ids.add(leaderId);
        }
        if (ids.size() > 500) {
            throw new ProblemDetailsException(BAD_REQUEST, "用户组最多包含 500 名成员（含组长）");
        }
        Map<String, UserOption> selected = findUsers(group.getTenantId(), ids);
        if (selected.size() != ids.size()) {
            throw new ProblemDetailsException(BAD_REQUEST, "组长和组员必须是当前租户的有效用户");
        }
        group.setName(request.name().trim());
        group.setDescription(StringUtils.trimToEmpty(request.description()));
        group.setPurpose(StringUtils.trimToEmpty(request.purpose()));
        group.setLeaderId(leaderId);
        if (creating) {
            groups.insert(group);
        } else {
            if (groups.updateById(group) == 0) {
                throw new ProblemDetailsException(CONFLICT, "用户组已变更，请刷新后重试");
            }
            members.delete(Wrappers.<UserGroupMember>lambdaQuery().eq(UserGroupMember::getGroupId, group.getId()));
        }
        List<UserGroupMember> rows = ids.stream().map(userId -> {
            UserGroupMember member = new UserGroupMember();
            member.setGroupId(group.getId());
            member.setUserId(userId);
            return member;
        }).toList();
        if (!rows.isEmpty()) {
            members.insert(rows);
        }
        return toVO(group, selected, userOptions(ids, selected));
    }

    private UserGroup requireGroup(String id, boolean lock) {
        var query = Wrappers.<UserGroup>lambdaQuery().eq(UserGroup::getId, id)
                .eq(UserGroup::getTenantId, TenantScope.requireCurrentTenantId());
        if (lock) {
            query.last("FOR UPDATE");
        }
        UserGroup group = groups.selectOne(query);
        if (group == null) {
            throw new ProblemDetailsException(NOT_FOUND, "用户组不存在");
        }
        return group;
    }

    private Map<String, UserOption> findUsers(String tenantId, Collection<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return users.selectList(Wrappers.<User>lambdaQuery().select(User::getId, User::getName, User::getUsername)
                        .eq(User::getTenantId, tenantId).in(User::getId, ids))
                .stream().collect(Collectors.toMap(User::getId, UserGroupService::toUserOption));
    }

    private static UserOption toUserOption(User user) {
        return new UserOption(user.getId(), user.getName(), user.getUsername());
    }

    private static List<UserOption> userOptions(Collection<String> ids, Map<String, UserOption> options) {
        return ids.stream().filter(options::containsKey).map(options::get).toList();
    }

    private static UserGroupVO toVO(UserGroup group, Map<String, UserOption> options, List<UserOption> members) {
        return new UserGroupVO(group.getId(), group.getName(), group.getDescription(), group.getPurpose(),
                options.getOrDefault(StringUtils.defaultString(group.getLeaderId()), null), members);
    }
}
