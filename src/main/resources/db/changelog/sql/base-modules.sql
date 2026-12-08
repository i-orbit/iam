-- Add module definitions and their standard menus here. Existing definitions and tenant customizations are preserved.
INSERT INTO t_module (id, code, name, description, status, show_order, system_basic)
VALUES ('816be7c9df2ada755a962ee5d72c0c48', 'BASIC_CONFIGURATION', '基础配置', '租户日常管理的基础功能', 1, 0, 1)
ON DUPLICATE KEY UPDATE id = t_module.id;

INSERT INTO t_standard_menu (id, module_code, parent_id, code, name, path, icon, show_order)
VALUES ('fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_CONFIGURATION', NULL, 'BASIC_CONFIGURATION', '基础配置', NULL, '⚙', 10000),
       ('e75bec4b5c625354bd990703e3f865f9', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_MENU', '菜单管理', '/system/menus', '☰', 10),
       ('a81a6f03a81be6ef0feeb320518f38cf', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_ORGANIZATION', '组织管理', '/system/organizations', '▦', 20),
       ('ee7aae14b38d4bdb1d415acbaefacf82', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_AREA', '区域位置管理', '/system/areas', '◉', 30),
       ('fd3e44a0867b254fc3f7dfa9478beb43', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_USER', '用户管理', '/system/users', '♙', 40),
       ('f6379a8522fcf650782d5cd6a51c9cd5', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_USER_GROUP', '用户组管理', '/system/user-groups', '♟', 50),
       ('6af4e597a2f6579e6fef32cafffedaa1', 'BASIC_CONFIGURATION', 'fa6a3038d6662adbf6fc8bad8957c9f3', 'BASIC_ROLE', '角色权限', '/system/roles', '▤', 60)
ON DUPLICATE KEY UPDATE id = t_standard_menu.id;
