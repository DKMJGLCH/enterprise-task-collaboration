-- ============================================================
-- TaskFlow 企业级任务协作平台 - 初始化数据库结构
-- MySQL 8.x / utf8mb4
-- ============================================================

CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password      VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    real_name     VARCHAR(50)  NOT NULL COMMENT '姓名',
    email         VARCHAR(100) NULL COMMENT '邮箱',
    avatar        VARCHAR(255) NULL COMMENT '头像地址',
    department    VARCHAR(80)  NULL COMMENT '部门',
    job_title     VARCHAR(80)  NULL COMMENT '职位',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用，0停用',
    last_login_at DATETIME     NULL COMMENT '最后登录时间',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    KEY idx_sys_user_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户表';

CREATE TABLE sys_role (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    code        VARCHAR(50) NOT NULL COMMENT '角色编码',
    name        VARCHAR(50) NOT NULL COMMENT '角色名称',
    description VARCHAR(200) NULL COMMENT '角色描述',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '角色表';

CREATE TABLE sys_permission (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '权限ID',
    code        VARCHAR(64) NOT NULL COMMENT '权限编码',
    name        VARCHAR(80) NOT NULL COMMENT '权限名称',
    module      VARCHAR(50) NOT NULL COMMENT '所属模块',
    description VARCHAR(200) NULL COMMENT '说明',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '权限表';

CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    KEY idx_sys_user_role_role (role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户角色关联表';

CREATE TABLE sys_role_permission (
    role_id       BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    KEY idx_role_permission_permission (permission_id),
    CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES sys_role (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES sys_permission (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '角色权限关联表';

CREATE TABLE task (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '任务ID',
    task_no      VARCHAR(32)  NOT NULL COMMENT '任务编号',
    title        VARCHAR(200) NOT NULL COMMENT '任务标题',
    description  TEXT         NULL COMMENT '任务描述',
    status       VARCHAR(20)  NOT NULL DEFAULT 'TODO' COMMENT '状态：TODO/IN_PROGRESS/IN_REVIEW/DONE/CANCELLED',
    priority     VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：LOW/MEDIUM/HIGH/URGENT',
    progress     INT          NOT NULL DEFAULT 0 COMMENT '进度百分比 0-100',
    assignee_id  BIGINT       NULL COMMENT '负责人ID',
    creator_id   BIGINT       NOT NULL COMMENT '创建人ID',
    due_date     DATETIME     NULL COMMENT '截止时间',
    completed_at DATETIME     NULL COMMENT '完成时间',
    version      BIGINT       NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：1已删除',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_task_no (task_no),
    KEY idx_task_status (status),
    KEY idx_task_assignee (assignee_id),
    KEY idx_task_creator (creator_id),
    KEY idx_task_due_date (due_date),
    KEY idx_task_deleted_updated (deleted, updated_at),
    CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id) REFERENCES sys_user (id) ON DELETE SET NULL,
    CONSTRAINT fk_task_creator FOREIGN KEY (creator_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务表';

CREATE TABLE task_comment (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    task_id    BIGINT        NOT NULL COMMENT '任务ID',
    user_id    BIGINT        NOT NULL COMMENT '评论人ID',
    content    VARCHAR(2000) NOT NULL COMMENT '评论内容',
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_task_comment_task (task_id, created_at),
    CONSTRAINT fk_comment_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务评论表';

CREATE TABLE task_activity (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    task_id     BIGINT      NOT NULL COMMENT '任务ID',
    operator_id BIGINT      NOT NULL COMMENT '操作人ID',
    action      VARCHAR(32) NOT NULL COMMENT '动作：CREATED/UPDATED/STATUS_CHANGED/COMMENTED/FILE_UPLOADED',
    from_status VARCHAR(20) NULL COMMENT '原状态',
    to_status   VARCHAR(20) NULL COMMENT '新状态',
    detail      VARCHAR(500) NULL COMMENT '详情',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_task_activity_task (task_id, created_at),
    CONSTRAINT fk_activity_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
    CONSTRAINT fk_activity_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '任务动态表';

CREATE TABLE stored_file (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    original_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    stored_key    VARCHAR(500) NOT NULL COMMENT '存储键（相对路径）',
    content_type  VARCHAR(120) NULL COMMENT 'MIME 类型',
    size_bytes    BIGINT       NOT NULL COMMENT '文件大小（字节）',
    storage_type  VARCHAR(20)  NOT NULL DEFAULT 'LOCAL' COMMENT '存储类型：LOCAL/OSS',
    task_id       BIGINT       NULL COMMENT '关联任务ID',
    uploader_id   BIGINT       NOT NULL COMMENT '上传人ID',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_stored_file_task (task_id),
    KEY idx_stored_file_uploader (uploader_id),
    KEY idx_stored_file_created (created_at),
    CONSTRAINT fk_file_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE SET NULL,
    CONSTRAINT fk_file_uploader FOREIGN KEY (uploader_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文件表';

CREATE TABLE operation_log (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT       NULL COMMENT '操作用户ID',
    username       VARCHAR(50)  NULL COMMENT '操作用户名',
    module         VARCHAR(50)  NOT NULL COMMENT '模块',
    action         VARCHAR(80)  NOT NULL COMMENT '操作',
    request_method VARCHAR(10)  NULL,
    request_uri    VARCHAR(500) NULL,
    request_params TEXT         NULL COMMENT '脱敏后的请求参数',
    ip             VARCHAR(64)  NULL,
    user_agent     VARCHAR(500) NULL,
    http_status    INT          NOT NULL DEFAULT 200,
    success        TINYINT      NOT NULL DEFAULT 1,
    error_message  VARCHAR(500) NULL,
    duration_ms    BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_operation_log_created (created_at),
    KEY idx_operation_log_user (user_id),
    KEY idx_operation_log_module (module)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '操作日志表';
