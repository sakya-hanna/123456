-- ============================================================================
-- 某银行客户关系管理系统 (Bank CRM) - MySQL 8.0 建表脚本
-- 数据库: bank_crm
-- 字符集: utf8mb4 / utf8mb4_unicode_ci
-- 说明: 包含指导书核心 6 表 + 3 张业务闭环与合规审计支撑表（共 9 张表）
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `bank_crm`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `bank_crm`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------------------------------------------------------
-- 1. 角色信息表 (sys_role) —— 对应指导书 图 7-6
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '角色主键ID',
    `role_code`   VARCHAR(32)  NOT NULL COMMENT '角色编码: ADMIN/SALES_MANAGER/ACCOUNT_MANAGER',
    `role_name`   VARCHAR(50)  NOT NULL COMMENT '角色名称',
    `data_scope`  VARCHAR(16)  NOT NULL DEFAULT 'SELF' COMMENT '数据权限范围: ALL-全部数据, SELF-仅本人管户',
    `permissions` TEXT         NOT NULL COMMENT '功能权限编码集合(JSON数组)',
    `remark`      VARCHAR(200) NULL DEFAULT NULL COMMENT '角色职责说明',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色信息表';

-- ----------------------------------------------------------------------------
-- 2. 用户信息表 (sys_user) —— 对应指导书 图 7-5
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键ID',
    `username`      VARCHAR(50)  NOT NULL COMMENT '登录用户名',
    `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    `real_name`     VARCHAR(50)  NOT NULL COMMENT '员工真实姓名',
    `phone`         VARCHAR(20)  NULL DEFAULT NULL COMMENT '员工联系电话',
    `branch_name`   VARCHAR(80)  NULL DEFAULT '总行营业部' COMMENT '所属支行/部门',
    `role_id`       BIGINT       NOT NULL COMMENT '所属角色ID(sys_role.id)',
    `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态: 1-启用, 0-禁用',
    `deleted`       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-未删, 1-已删',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_user_username` (`username`),
    KEY `idx_sys_user_role` (`role_id`),
    CONSTRAINT `fk_sys_user_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';

-- ----------------------------------------------------------------------------
-- 3. 营销机会信息表 (crm_sale_chance) —— 对应指导书 图 7-1
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_sale_chance`;
CREATE TABLE `crm_sale_chance` (
    `id`                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '营销机会主键ID',
    `customer_name`         VARCHAR(80)  NOT NULL COMMENT '潜在客户名称',
    `chance_source`         VARCHAR(50)  NOT NULL COMMENT '机会来源',
    `contact_name`          VARCHAR(50)  NULL DEFAULT NULL COMMENT '联系人姓名',
    `phone`                 VARCHAR(20)  NOT NULL COMMENT '联系电话',
    `summary`               VARCHAR(150) NOT NULL COMMENT '机会概要',
    `customer_level`        VARCHAR(30)  NOT NULL DEFAULT '重点开发客户' COMMENT '拟定客户等级',
    `region`                VARCHAR(60)  NOT NULL COMMENT '所在地区',
    `success_rate`          TINYINT      NOT NULL DEFAULT 50 COMMENT '预计成功几率(0-100)',
    `description`           VARCHAR(500) NULL DEFAULT NULL COMMENT '机会详细描述',
    `creator_id`            BIGINT       NOT NULL COMMENT '录入/发起负责人ID',
    `creator_name`          VARCHAR(50)  NOT NULL COMMENT '录入人姓名快照',
    `assignee_id`           BIGINT       NULL DEFAULT NULL COMMENT '指派客户经理ID',
    `assignee_name`         VARCHAR(50)  NULL DEFAULT NULL COMMENT '指派客户经理姓名快照',
    `assign_time`           DATETIME     NULL DEFAULT NULL COMMENT '指派时间',
    `assign_status`         TINYINT      NOT NULL DEFAULT 0 COMMENT '指派状态: 0-未指派, 1-已指派',
    `dev_status`            TINYINT      NOT NULL DEFAULT 0 COMMENT '开发状态: 0-未开发, 1-开发中, 2-开发成功, 3-开发失败',
    `archive_remark`        VARCHAR(255) NULL DEFAULT NULL COMMENT '归档备注/结论',
    `converted_customer_id` BIGINT       NULL DEFAULT NULL COMMENT '转正后的正式客户ID',
    `version`               INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号(防并发指派)',
    `deleted`               TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_chance_customer_name` (`customer_name`),
    KEY `idx_chance_creator` (`creator_id`),
    KEY `idx_chance_assignee` (`assignee_id`),
    KEY `idx_chance_status` (`assign_status`, `dev_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='营销机会信息表';

-- ----------------------------------------------------------------------------
-- 4. 客户开发计划表 (crm_dev_plan) —— 对应指导书 图 7-2
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_dev_plan`;
CREATE TABLE `crm_dev_plan` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '开发计划项主键ID',
    `chance_id`     BIGINT       NOT NULL COMMENT '关联营销机会ID(crm_sale_chance.id)',
    `customer_name` VARCHAR(80)  NOT NULL COMMENT '客户名称快照',
    `summary`       VARCHAR(150) NULL DEFAULT NULL COMMENT '关联机会概要快照',
    `contact_name`  VARCHAR(50)  NULL DEFAULT NULL COMMENT '联系人姓名',
    `contact_phone` VARCHAR(20)  NULL DEFAULT NULL COMMENT '联系电话',
    `plan_date`     DATE         NOT NULL COMMENT '计划执行日期',
    `plan_item`     VARCHAR(500) NOT NULL COMMENT '开发计划项描述',
    `exec_effect`   VARCHAR(500) NULL DEFAULT NULL COMMENT '执行效果反馈',
    `creator_id`    BIGINT       NOT NULL COMMENT '计划创建人ID',
    `deleted`       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_plan_chance` (`chance_id`),
    KEY `idx_plan_customer_name` (`customer_name`),
    CONSTRAINT `fk_plan_chance` FOREIGN KEY (`chance_id`) REFERENCES `crm_sale_chance` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户开发计划表';

-- ----------------------------------------------------------------------------
-- 5. 客户信息表 (crm_customer) —— 对应指导书 图 7-3
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_customer`;
CREATE TABLE `crm_customer` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '客户主键ID',
    `customer_no`      VARCHAR(32)   NOT NULL COMMENT '银行客户编号(唯一)',
    `customer_name`    VARCHAR(80)   NOT NULL COMMENT '客户名称',
    `customer_type`    VARCHAR(16)   NOT NULL DEFAULT 'RETAIL' COMMENT '客户类型: RETAIL-零售, CORPORATE-对公',
    `region`           VARCHAR(60)   NOT NULL COMMENT '所在地区',
    `manager_id`       BIGINT        NOT NULL COMMENT '管户客户经理ID(sys_user.id)',
    `manager_name`     VARCHAR(50)   NOT NULL COMMENT '管户客户经理姓名快照',
    `customer_level`   VARCHAR(30)   NOT NULL DEFAULT '普通客户' COMMENT '客户等级: 普通客户/重点开发客户/大客户/合作伙伴/战略合作伙伴',
    `contact_name`     VARCHAR(50)   NULL DEFAULT NULL COMMENT '主联系人',
    `phone`            VARCHAR(20)   NOT NULL COMMENT '联系电话',
    `aum_balance`      DECIMAL(16,2) NOT NULL DEFAULT 0.00 COMMENT '管理金融资产规模AUM(元)',
    `satisfaction`     TINYINT       NOT NULL DEFAULT 4 COMMENT '客户满意度(1-5)',
    `credit_rating`    TINYINT       NOT NULL DEFAULT 4 COMMENT '信用等级(1-5)',
    `last_order_time`  DATETIME      NULL DEFAULT NULL COMMENT '前次下单/交易时间',
    `source_chance_id` BIGINT        NULL DEFAULT NULL COMMENT '来源营销机会ID',
    `status`           TINYINT       NOT NULL DEFAULT 1 COMMENT '状态: 1-正常, 2-流失预警, 0-已流失',
    `remark`           VARCHAR(500)  NULL DEFAULT NULL COMMENT '客户备注',
    `deleted`          TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建档时间',
    `updated_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_customer_no` (`customer_no`),
    KEY `idx_customer_name` (`customer_name`),
    KEY `idx_customer_manager` (`manager_id`),
    KEY `idx_customer_level` (`customer_level`),
    KEY `idx_customer_region` (`region`),
    KEY `idx_customer_churn_scan` (`status`, `last_order_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户信息表';

-- ----------------------------------------------------------------------------
-- 6. 客户历史业务/订单表 (crm_customer_order) —— 支撑前次下单与贡献度分析
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_customer_order`;
CREATE TABLE `crm_customer_order` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '业务订单主键ID',
    `order_no`     VARCHAR(40)   NOT NULL COMMENT '业务订单号',
    `customer_id`  BIGINT        NOT NULL COMMENT '关联客户ID(crm_customer.id)',
    `product_type` VARCHAR(30)   NOT NULL COMMENT '金融业务类型(定期存款/稳健理财/个人信贷/对公授信/基金保险)',
    `product_name` VARCHAR(100)  NOT NULL COMMENT '金融产品名称',
    `amount`       DECIMAL(16,2) NOT NULL DEFAULT 0.00 COMMENT '交易金额(元)',
    `order_time`   DATETIME      NOT NULL COMMENT '下单/交易时间',
    `remark`       VARCHAR(255)  NULL DEFAULT NULL COMMENT '业务备注',
    `created_at`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_order_customer_time` (`customer_id`, `order_time`),
    CONSTRAINT `fk_order_customer` FOREIGN KEY (`customer_id`) REFERENCES `crm_customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户历史业务订单表';

-- ----------------------------------------------------------------------------
-- 7. 客户流失管理信息表 (crm_customer_churn) —— 对应指导书 图 7-4
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_customer_churn`;
CREATE TABLE `crm_customer_churn` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '流失管理主键ID',
    `customer_id`       BIGINT       NOT NULL COMMENT '关联客户ID(crm_customer.id)',
    `customer_no`       VARCHAR(32)  NOT NULL COMMENT '客户编号快照',
    `customer_name`     VARCHAR(80)  NOT NULL COMMENT '客户名称快照',
    `manager_id`        BIGINT       NOT NULL COMMENT '管户客户经理ID',
    `manager_name`      VARCHAR(50)  NOT NULL COMMENT '管户客户经理姓名快照',
    `last_order_time`   DATETIME     NULL DEFAULT NULL COMMENT '前次下单时间',
    `warning_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '进入预警时间',
    `confirm_loss_time` DATETIME     NULL DEFAULT NULL COMMENT '确认流失日期',
    `status`            TINYINT      NOT NULL DEFAULT 0 COMMENT '状态: 0-预警中, 1-暂缓流失, 2-确认流失, 3-已挽回',
    `loss_reason`       VARCHAR(500) NULL DEFAULT NULL COMMENT '确认流失原因',
    `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_churn_customer` (`customer_id`),
    KEY `idx_churn_manager` (`manager_id`),
    KEY `idx_churn_status` (`status`),
    CONSTRAINT `fk_churn_customer` FOREIGN KEY (`customer_id`) REFERENCES `crm_customer` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户流失管理信息表';

-- ----------------------------------------------------------------------------
-- 8. 暂缓流失措施明细表 (crm_churn_reprieve) —— 支撑1:N多次挽留跟进
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `crm_churn_reprieve`;
CREATE TABLE `crm_churn_reprieve` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '措施主键ID',
    `churn_id`        BIGINT       NOT NULL COMMENT '关联流失记录ID(crm_customer_churn.id)',
    `measure_content` VARCHAR(500) NOT NULL COMMENT '暂缓/挽留措施内容',
    `result_feedback` VARCHAR(500) NULL DEFAULT NULL COMMENT '客户反馈与挽留效果',
    `operator_id`     BIGINT       NOT NULL COMMENT '执行操作人ID',
    `operator_name`   VARCHAR(50)  NOT NULL COMMENT '执行操作人姓名',
    `created_at`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    PRIMARY KEY (`id`),
    KEY `idx_reprieve_churn` (`churn_id`),
    CONSTRAINT `fk_reprieve_churn` FOREIGN KEY (`churn_id`) REFERENCES `crm_customer_churn` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='暂缓流失措施明细表';

-- ----------------------------------------------------------------------------
-- 9. 操作审计日志表 (sys_operation_log) —— 银行合规留痕
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_operation_log`;
CREATE TABLE `sys_operation_log` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '审计日志主键ID',
    `operator_id`   BIGINT       NULL DEFAULT NULL COMMENT '操作人ID',
    `operator_name` VARCHAR(50)  NULL DEFAULT NULL COMMENT '操作人姓名',
    `module`        VARCHAR(40)  NOT NULL COMMENT '业务模块',
    `action`        VARCHAR(60)  NOT NULL COMMENT '操作动作',
    `target_desc`   VARCHAR(255) NULL DEFAULT NULL COMMENT '操作对象及结果摘要',
    `ip_address`    VARCHAR(64)  NULL DEFAULT NULL COMMENT '请求来源IP',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_oplog_time` (`created_at`),
    KEY `idx_oplog_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统操作审计日志表';

SET FOREIGN_KEY_CHECKS = 1;
