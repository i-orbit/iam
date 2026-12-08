package com.inmaytide.orbit.iam.module.usergroup.domain;

import java.util.List;

public record UserGroupVO(String id, String name, String description, String purpose,
                          UserOption leader, List<UserOption> members) {
    public record UserOption(String id, String name, String username) {
    }
}
