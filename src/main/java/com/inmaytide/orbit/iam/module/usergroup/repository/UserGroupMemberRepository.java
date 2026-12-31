package com.inmaytide.orbit.iam.module.usergroup.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupMember;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserGroupMemberRepository extends BaseMapper<UserGroupMember> {

}
