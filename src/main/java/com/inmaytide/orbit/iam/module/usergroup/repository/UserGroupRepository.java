package com.inmaytide.orbit.iam.module.usergroup.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroup;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserGroupRepository extends BaseMapper<UserGroup> {
}
