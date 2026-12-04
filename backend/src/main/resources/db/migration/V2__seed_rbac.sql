-- ============================================================
-- 内置角色与权限字典（账号由启动引导程序创建）
-- ============================================================

INSERT INTO sys_role (id, code, name, description) VALUES
    (1, 'ADMIN',   '系统管理员', '拥有平台全部管理权限'),
    (2, 'MANAGER', '项目管理者', '可管理全部任务、分配任务并查看看板'),
    (3, 'MEMBER',  '团队成员',   '可处理自己的任务并参与协作');

INSERT INTO sys_permission (id, code, name, module, description) VALUES
    (1,  'DASHBOARD_VIEW', '查看看板',     '数据看板', '查看任务统计与团队数据'),
    (2,  'TASK_VIEW',      '查看任务',     '任务管理', '查看可见范围内的任务'),
    (3,  'TASK_CREATE',    '创建任务',     '任务管理', '创建新的协作任务'),
    (4,  'TASK_UPDATE',    '编辑任务',     '任务管理', '编辑任务基础信息'),
    (5,  'TASK_DELETE',    '删除任务',     '任务管理', '删除任务'),
    (6,  'TASK_ASSIGN',    '分配任务',     '任务管理', '将任务分配给其他成员'),
    (7,  'TASK_TRANSITION','流转任务',     '任务管理', '推进任务状态流转'),
    (8,  'COMMENT_CREATE', '发表评论',     '任务协作', '在任务下发表评论'),
    (9,  'FILE_VIEW',      '查看文件',     '文件中心', '查看与下载文件'),
    (10, 'FILE_UPLOAD',    '上传文件',     '文件中心', '上传任务附件或团队文件'),
    (11, 'FILE_DELETE',    '删除文件',     '文件中心', '删除自己上传的文件'),
    (12, 'LOG_VIEW',       '查看操作日志', '系统管理', '分页检索平台操作日志'),
    (13, 'USER_MANAGE',    '成员管理',     '系统管理', '管理成员、状态与角色');

-- ADMIN：全部权限
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission;

-- MANAGER：除系统管理外的业务权限
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission WHERE code NOT IN ('LOG_VIEW', 'USER_MANAGE');

-- MEMBER：协作与任务执行权限
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
    (3, 1), (3, 2), (3, 3), (3, 4), (3, 7), (3, 8), (3, 9), (3, 10), (3, 11);
