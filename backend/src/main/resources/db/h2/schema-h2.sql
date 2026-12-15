DROP TABLE IF EXISTS sys_operation_log;
DROP TABLE IF EXISTS crm_churn_reprieve;
DROP TABLE IF EXISTS crm_customer_churn;
DROP TABLE IF EXISTS crm_customer_order;
DROP TABLE IF EXISTS crm_customer;
DROP TABLE IF EXISTS crm_dev_plan;
DROP TABLE IF EXISTS crm_sale_chance;
DROP TABLE IF EXISTS sys_user;
DROP TABLE IF EXISTS sys_role;

CREATE TABLE sys_role (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_code   VARCHAR(32) NOT NULL UNIQUE,
    role_name   VARCHAR(50) NOT NULL,
    data_scope  VARCHAR(16) NOT NULL DEFAULT 'SELF',
    permissions TEXT        NOT NULL,
    remark      VARCHAR(200),
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    real_name     VARCHAR(50)  NOT NULL,
    phone         VARCHAR(20),
    branch_name   VARCHAR(80)  DEFAULT '总行营业部',
    role_id       BIGINT       NOT NULL,
    status        TINYINT      NOT NULL DEFAULT 1,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (role_id) REFERENCES sys_role(id)
);

CREATE TABLE crm_sale_chance (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_name         VARCHAR(80)  NOT NULL,
    chance_source         VARCHAR(50)  NOT NULL,
    contact_name          VARCHAR(50),
    phone                 VARCHAR(20)  NOT NULL,
    summary               VARCHAR(150) NOT NULL,
    customer_level        VARCHAR(30)  NOT NULL DEFAULT '重点开发客户',
    region                VARCHAR(60)  NOT NULL,
    success_rate          TINYINT      NOT NULL DEFAULT 50,
    description           VARCHAR(500),
    creator_id            BIGINT       NOT NULL,
    creator_name          VARCHAR(50)  NOT NULL,
    assignee_id           BIGINT,
    assignee_name         VARCHAR(50),
    assign_time           TIMESTAMP,
    assign_status         TINYINT      NOT NULL DEFAULT 0,
    dev_status            TINYINT      NOT NULL DEFAULT 0,
    archive_remark        VARCHAR(255),
    converted_customer_id BIGINT,
    version               INT          NOT NULL DEFAULT 0,
    deleted               TINYINT      NOT NULL DEFAULT 0,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE crm_dev_plan (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    chance_id     BIGINT       NOT NULL,
    customer_name VARCHAR(80)  NOT NULL,
    summary       VARCHAR(150),
    contact_name  VARCHAR(50),
    contact_phone VARCHAR(20),
    plan_date     DATE         NOT NULL,
    plan_item     VARCHAR(500) NOT NULL,
    exec_effect   VARCHAR(500),
    creator_id    BIGINT       NOT NULL,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (chance_id) REFERENCES crm_sale_chance(id)
);

CREATE TABLE crm_customer (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_no      VARCHAR(32)    NOT NULL UNIQUE,
    customer_name    VARCHAR(80)    NOT NULL,
    customer_type    VARCHAR(16)    NOT NULL DEFAULT 'RETAIL',
    region           VARCHAR(60)    NOT NULL,
    manager_id       BIGINT         NOT NULL,
    manager_name     VARCHAR(50)    NOT NULL,
    customer_level   VARCHAR(30)    NOT NULL DEFAULT '普通客户',
    contact_name     VARCHAR(50),
    phone            VARCHAR(20)    NOT NULL,
    aum_balance      DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    satisfaction     TINYINT        NOT NULL DEFAULT 4,
    credit_rating    TINYINT        NOT NULL DEFAULT 4,
    last_order_time  TIMESTAMP,
    source_chance_id BIGINT,
    status           TINYINT        NOT NULL DEFAULT 1,
    remark           VARCHAR(500),
    deleted          TINYINT        NOT NULL DEFAULT 0,
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE crm_customer_order (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no     VARCHAR(40)    NOT NULL UNIQUE,
    customer_id  BIGINT         NOT NULL,
    product_type VARCHAR(30)    NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    amount       DECIMAL(16, 2) NOT NULL DEFAULT 0.00,
    order_time   TIMESTAMP      NOT NULL,
    remark       VARCHAR(255),
    created_at   TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES crm_customer(id)
);

CREATE TABLE crm_customer_churn (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id       BIGINT       NOT NULL,
    customer_no       VARCHAR(32)  NOT NULL,
    customer_name     VARCHAR(80)  NOT NULL,
    manager_id        BIGINT       NOT NULL,
    manager_name      VARCHAR(50)  NOT NULL,
    last_order_time   TIMESTAMP,
    warning_time      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirm_loss_time TIMESTAMP,
    status            TINYINT      NOT NULL DEFAULT 0,
    loss_reason       VARCHAR(500),
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES crm_customer(id)
);

CREATE TABLE crm_churn_reprieve (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    churn_id        BIGINT       NOT NULL,
    measure_content VARCHAR(500) NOT NULL,
    result_feedback VARCHAR(500),
    operator_id     BIGINT       NOT NULL,
    operator_name   VARCHAR(50)  NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (churn_id) REFERENCES crm_customer_churn(id)
);

CREATE TABLE sys_operation_log (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id   BIGINT,
    operator_name VARCHAR(50),
    module        VARCHAR(40) NOT NULL,
    action        VARCHAR(60) NOT NULL,
    target_desc   VARCHAR(255),
    ip_address    VARCHAR(64),
    created_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
