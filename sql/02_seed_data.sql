-- ============================================================================
-- 某银行客户关系管理系统 (Bank CRM) - MySQL 8.0 演示初始化数据
-- 演示账号统一密码: 123456 (BCrypt 10 rounds)
-- 账号列表:
--   admin      / 123456 (系统管理员 - 全局权限 + 系统管理)
--   sales_mgr  / 123456 (销售经理   - 全局业务数据 + 机会指派/移交/预警扫描)
--   rm_wang    / 123456 (客户经理   - 仅管户数据 - 上海分行)
--   rm_chen    / 123456 (客户经理   - 仅管户数据 - 北京分行)
-- ============================================================================

USE `bank_crm`;
SET NAMES utf8mb4;

-- 1. 角色数据
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `data_scope`, `permissions`, `remark`) VALUES
(1, 'ADMIN', '系统管理员', 'ALL',
 '["dashboard:view","marketing:chance:view","marketing:chance:edit","marketing:chance:delete","marketing:chance:assign","marketing:plan:manage","customer:info:manage","customer:info:transfer","customer:phone:plain","churn:manage:view","churn:manage:reprieve","churn:manage:confirm","system:user","system:role","system:log"]',
 '总行系统管理员，拥有全部菜单、用户角色配置、审计日志与全局业务数据权限'),
(2, 'SALES_MANAGER', '销售经理', 'ALL',
 '["dashboard:view","marketing:chance:view","marketing:chance:edit","marketing:chance:delete","marketing:chance:assign","marketing:plan:manage","customer:info:manage","customer:info:transfer","customer:phone:plain","churn:manage:view","churn:manage:reprieve","churn:manage:confirm"]',
 '营销部门主管，可查看全局业务数据、指派营销机会、审批移交客户与一键检测流失预警'),
(3, 'ACCOUNT_MANAGER', '客户经理', 'SELF',
 '["dashboard:view","marketing:chance:view","marketing:chance:edit","marketing:chance:delete","marketing:plan:manage","customer:info:manage","customer:phone:plain","churn:manage:view","churn:manage:reprieve","churn:manage:confirm"]',
 '一线客户经理，采用管户隔离策略，仅管理本人创建或指派的营销机会、客户档案及流失挽留');

-- 2. 员工账号数据 (默认密码均为 123456)
INSERT INTO `sys_user` (`id`, `username`, `password_hash`, `real_name`, `phone`, `branch_name`, `role_id`, `status`) VALUES
(1, 'admin',     '$2a$10$6yREmaLzyVMIc/UDIvAFOuRLsh/.htAVHR4HS38AhknHwW2Kp5zGy', '张明', '13800001001', '总行科技运营部', 1, 1),
(2, 'sales_mgr', '$2a$10$6yREmaLzyVMIc/UDIvAFOuRLsh/.htAVHR4HS38AhknHwW2Kp5zGy', '李华', '13800001002', '总行公司与零售营销部', 2, 1),
(3, 'rm_wang',   '$2a$10$6yREmaLzyVMIc/UDIvAFOuRLsh/.htAVHR4HS38AhknHwW2Kp5zGy', '王芳', '13800001003', '上海陆家嘴支行', 3, 1),
(4, 'rm_chen',   '$2a$10$6yREmaLzyVMIc/UDIvAFOuRLsh/.htAVHR4HS38AhknHwW2Kp5zGy', '陈浩', '13800001004', '北京金融街支行', 3, 1);

-- 3. 营销机会数据 (10 条，覆盖未指派/开发中/开发成功/开发失败)
INSERT INTO `crm_sale_chance`
(`id`, `customer_name`, `chance_source`, `contact_name`, `phone`, `summary`, `customer_level`, `region`, `success_rate`, `description`, `creator_id`, `creator_name`, `assignee_id`, `assignee_name`, `assign_time`, `assign_status`, `dev_status`, `archive_remark`, `converted_customer_id`, `version`, `created_at`) VALUES
(1, '星海智造精密科技有限公司', '企业宣讲', '周建国', '13918204511', '3000万对公流动资金授信与代发薪合作', '战略合作伙伴', '华东-上海', 80, '高新技术制造企业，年营收2.4亿元，拟替换现有主办结算行并引入员工代发薪体系。', 2, '李华', 3, '王芳', DATE_SUB(NOW(), INTERVAL 12 DAY), 1, 1, NULL, NULL, 1, DATE_SUB(NOW(), INTERVAL 15 DAY)),
(2, '林致远（私人银行潜力户）', '存量转介', '林致远', '13601983327', '800万家族稳健理财与大额存单配置', '大客户', '华东-上海', 75, '由现有私行老客转介，近期有房产套现资金回笼，偏好中低风险稳健固收产品。', 3, '王芳', 3, '王芳', DATE_SUB(NOW(), INTERVAL 9 DAY), 1, 1, NULL, NULL, 1, DATE_SUB(NOW(), INTERVAL 10 DAY)),
(3, '华北云联数据服务股份公司', '线上申请', '赵敏', '13811229940', '对公结算账户开立及1500万供应链融资', '合作伙伴', '华北-北京', 65, '企业官网提交融资需求，需跟进财务报表与核心应收账款核验。', 2, '李华', 4, '陈浩', DATE_SUB(NOW(), INTERVAL 7 DAY), 1, 1, NULL, NULL, 1, DATE_SUB(NOW(), INTERVAL 8 DAY)),
(4, '苏南绿能光伏设备有限公司', '网点到访', '钱志强', '13771882265', '2000万绿色信贷专项额度意向', '战略合作伙伴', '华东-上海', 60, '企业CFO到支行咨询绿色低碳贴息贷款政策，待销售经理指派专属对公经理。', 2, '李华', NULL, NULL, NULL, 0, 0, NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(5, '孙嘉欣', '网点到访', '孙嘉欣', '15921048872', '120万结构性存款与贵金属积存咨询', '重点开发客户', '华南-深圳', 55, '科技大厂高管，对本行季度稳健型结构性存款感兴趣，尚未指派负责人。', 3, '王芳', NULL, NULL, NULL, 0, 0, NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(6, '锦城生物医药研发中心', '外呼线索', '吴晓东', '18628095514', '园区研发贷及对公现金管理平台接入', '大客户', '西南-成都', 50, '外呼团队摸排的高成长园区企业，需指派客户经理上门拜访确认授信需求。', 4, '陈浩', NULL, NULL, NULL, 0, 0, NULL, NULL, 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(7, '东海航运国际物流集团', '企业宣讲', '沈海峰', '13901667788', '跨境人民币结算与5000万综合授信', '战略合作伙伴', '华东-上海', 100, '已完成授信尽调与合同签署，成功转化为正式战略合作客户。', 2, '李华', 3, '王芳', DATE_SUB(NOW(), INTERVAL 45 DAY), 1, 2, '已正式签约授信并开立基本户，自动转正建档', 1, 2, DATE_SUB(NOW(), INTERVAL 50 DAY)),
(8, '博雅文化传媒有限公司', '存量转介', '郑丽华', '13501084421', '500万企业经营周转贷', '重点开发客户', '华北-北京', 100, '完成抵押物评估与贷款投放，转入正式客户档案持续维护。', 2, '李华', 4, '陈浩', DATE_SUB(NOW(), INTERVAL 38 DAY), 1, 2, '放款完成，转正建档', 2, 2, DATE_SUB(NOW(), INTERVAL 42 DAY)),
(9, '恒通贸易商行', '外呼线索', '冯伟', '13718440912', '300万小微企业信用贷意向', '普通客户', '华北-北京', 20, '客户征信查询次数偏多且坚持无抵押低息方案，最终选择当地农商行产品。', 4, '陈浩', 4, '陈浩', DATE_SUB(NOW(), INTERVAL 30 DAY), 1, 3, '利率预期不匹配且征信条件未达授信准入标准，归档失败', NULL, 2, DATE_SUB(NOW(), INTERVAL 35 DAY)),
(10, '江城优选连锁商超', '线上申请', '黄明', '15827119033', '收单聚合支付及对公日均沉淀资金合作', '合作伙伴', '华中-武汉', 70, '区域连锁门店45家，月交易流水超1800万，正在洽谈费率阶梯优惠方案。', 2, '李华', 3, '王芳', DATE_SUB(NOW(), INTERVAL 5 DAY), 1, 1, NULL, NULL, 1, DATE_SUB(NOW(), INTERVAL 6 DAY));

-- 4. 客户开发计划明细数据
INSERT INTO `crm_dev_plan` (`id`, `chance_id`, `customer_name`, `summary`, `contact_name`, `contact_phone`, `plan_date`, `plan_item`, `exec_effect`, `creator_id`) VALUES
(1, 1, '星海智造精密科技有限公司', '3000万对公流动资金授信与代发薪合作', '周建国', '13918204511', DATE_SUB(CURDATE(), INTERVAL 10 DAY), '首次上门拜访财务总监，收集近两年审计财报与纳税记录', '对方配合度高，已拿到财务资料并确认代发薪员工人数380人', 3),
(2, 1, '星海智造精密科技有限公司', '3000万对公流动资金授信与代发薪合作', '周建国', '13918204511', DATE_SUB(CURDATE(), INTERVAL 4 DAY), '联合支行信审经理出具定制化综合授信及代发薪专属利率方案', '方案已提交对方董事会评审，预计本周内反馈签约时间', 3),
(3, 2, '林致远（私人银行潜力户）', '800万家族稳健理财与大额存单配置', '林致远', '13601983327', DATE_SUB(CURDATE(), INTERVAL 6 DAY), '邀约至支行私行贵宾室一对一展示固收+与3年期大额存单组合', '客户对稳健理财收益率满意，拟先转入300万试水体验', 3),
(4, 3, '华北云联数据服务股份公司', '对公结算账户开立及1500万供应链融资', '赵敏', '13811229940', DATE_SUB(CURDATE(), INTERVAL 5 DAY), '电话核验核心下游央企应收账款合同与开票记录', '已核验三份主要供货合同，约下周二现场尽调', 4),
(5, 7, '东海航运国际物流集团', '跨境人民币结算与5000万综合授信', '沈海峰', '13901667788', DATE_SUB(CURDATE(), INTERVAL 40 DAY), '组织分行国际业务部协同汇报跨境结算费率减免方案', '达成合作意向并签署综合授信协议，成功转正', 3),
(6, 10, '江城优选连锁商超', '收单聚合支付及对公日均沉淀资金合作', '黄明', '15827119033', DATE_SUB(CURDATE(), INTERVAL 3 DAY), '测算45家门店扫码收单费率与沉淀资金协定存款收益', '已发送测算对比表，财务经理认可综合收益优势', 3);

-- 5. 正式客户档案数据 (12 条，覆盖5大客户等级；其中 ID 11、12 为超180天未下单但尚未进预警的正常客户，方便答辩演示一键扫描！)
INSERT INTO `crm_customer`
(`id`, `customer_no`, `customer_name`, `customer_type`, `region`, `manager_id`, `manager_name`, `customer_level`, `contact_name`, `phone`, `aum_balance`, `satisfaction`, `credit_rating`, `last_order_time`, `source_chance_id`, `status`, `remark`) VALUES
(1,  'BK202611010001', '东海航运国际物流集团', 'CORPORATE', '华东-上海', 3, '王芳', '战略合作伙伴', '沈海峰', '13901667788', 58000000.00, 5, 5, DATE_SUB(NOW(), INTERVAL 18 DAY),  7,    1, '跨境人民币结算与综合授信重点战略客户'),
(2,  'BK202611080002', '博雅文化传媒有限公司', 'CORPORATE', '华北-北京', 4, '陈浩', '重点开发客户', '郑丽华', '13501084421',  6200000.00, 4, 4, DATE_SUB(NOW(), INTERVAL 25 DAY),  8,    1, '经营周转贷正常履约，计划拓展员工信用卡'),
(3,  'BK202603120003', '华润智慧能源科技集团', 'CORPORATE', '华南-深圳', 3, '王芳', '战略合作伙伴', '陆明轩', '13823119908', 82500000.00, 5, 5, DATE_SUB(NOW(), INTERVAL 9 DAY),   NULL, 1, '总行级绿色金融示范合作企业'),
(4,  'BK202604150004', '顾婉清',             'RETAIL',    '华东-上海', 3, '王芳', '大客户',       '顾婉清', '13917556623', 12600000.00, 5, 5, DATE_SUB(NOW(), INTERVAL 32 DAY),  NULL, 1, '私人银行高净值客户，偏好家族信托与低波稳健理财'),
(5,  'BK202605200005', '天府新材料股份有限公司', 'CORPORATE', '西南-成都', 4, '陈浩', '合作伙伴',     '唐志远', '18602883419', 24000000.00, 4, 5, DATE_SUB(NOW(), INTERVAL 40 DAY),  NULL, 1, '设备更新中长期贷款与对公存款稳定合作方'),
(6,  'BK202606010006', '许文博',             'RETAIL',    '华北-北京', 4, '陈浩', '大客户',       '许文博', '13810667731',  8900000.00, 4, 5, DATE_SUB(NOW(), INTERVAL 55 DAY),  NULL, 1, '高校学者兼科技公司天使投资人，大额存单主力客户'),
(7,  'BK202607100007', '中科微电子设计有限公司', 'CORPORATE', '华南-深圳', 3, '王芳', '合作伙伴',     '何思远', '13714552901', 19500000.00, 4, 4, DATE_SUB(NOW(), INTERVAL 62 DAY),  NULL, 1, '科创板拟上市企业，存在投贷联动机会'),
(8,  'BK202509180008', '宏达精密模具厂',       'CORPORATE', '华东-上海', 3, '王芳', '大客户',       '蔡国强', '13636448812',  4100000.00, 3, 4, DATE_SUB(NOW(), INTERVAL 230 DAY), NULL, 2, '近7个月无新增存款或续投记录，处于暂缓流失挽留中'),
(9,  'BK202508050009', '周晓雯',             'RETAIL',    '华中-武汉', 3, '王芳', '重点开发客户', '周晓雯', '15972103345',   950000.00, 3, 4, DATE_SUB(NOW(), INTERVAL 205 DAY), NULL, 2, '原定期理财到期后转出部分资金，已触发流失预警'),
(10, 'BK202504100010', '北方建材贸易有限公司', 'CORPORATE', '华北-北京', 4, '陈浩', '普通客户',     '马德胜', '13521996604',    80000.00, 2, 3, DATE_SUB(NOW(), INTERVAL 310 DAY), NULL, 0, '因竞行提供更低贴现费率已确认流失'),
(11, 'BK202510120011', '钱佳宁',             'RETAIL',    '华东-上海', 3, '王芳', '重点开发客户', '钱佳宁', '13816229140',  1850000.00, 3, 4, DATE_SUB(NOW(), INTERVAL 215 DAY), NULL, 1, '超180天未产生新业务（用于现场演示一键扫描预警）'),
(12, 'BK202511010012', '京西智创软件有限公司', 'CORPORATE', '华北-北京', 4, '陈浩', '普通客户',     '刘宇航', '13910447826',  1200000.00, 3, 4, DATE_SUB(NOW(), INTERVAL 198 DAY), NULL, 1, '超180天未产生新业务（用于现场演示一键扫描预警）');

-- 6. 客户历史业务订单数据
INSERT INTO `crm_customer_order` (`id`, `order_no`, `customer_id`, `product_type`, `product_name`, `amount`, `order_time`, `remark`) VALUES
(1,  'ORD202611270001', 1,  '对公授信', '跨境贸易流动资金综合授信一期', 25000000.00, DATE_SUB(NOW(), INTERVAL 18 DAY),  '首笔提款及跨境结算开户'),
(2,  'ORD202611200002', 2,  '对公授信', '中小企业经营周转抵押贷',       5000000.00, DATE_SUB(NOW(), INTERVAL 25 DAY),  '1年期年化3.65%'),
(3,  'ORD202612060003', 3,  '定期存款', '绿色能源集团协定大额存款',    30000000.00, DATE_SUB(NOW(), INTERVAL 9 DAY),   '季度自动续存'),
(4,  'ORD202611130004', 4,  '稳健理财', '私行臻享R2固收增强180天',      6000000.00, DATE_SUB(NOW(), INTERVAL 32 DAY),  '贵宾通道专属额度'),
(5,  'ORD202611050005', 5,  '对公授信', '制造业设备更新中长期专贷',    12000000.00, DATE_SUB(NOW(), INTERVAL 40 DAY),  '享受财政贴息政策'),
(6,  'ORD202610210006', 6,  '定期存款', '个人3年期可转让大额存单',      4500000.00, DATE_SUB(NOW(), INTERVAL 55 DAY),  '锁定长期利率'),
(7,  'ORD202610140007', 7,  '稳健理财', '对公现金管理T+0添利宝',       10000000.00, DATE_SUB(NOW(), INTERVAL 62 DAY),  '闲置募集资金理财'),
(8,  'ORD202604290008', 8,  '定期存款', '企业半年期定期存款',           4000000.00, DATE_SUB(NOW(), INTERVAL 230 DAY), '到期后暂未续存'),
(9,  'ORD202605240009', 9,  '稳健理财', '季季盈稳健型净值理财',          800000.00, DATE_SUB(NOW(), INTERVAL 205 DAY), '赎回后长期未复购'),
(10, 'ORD202602080010', 10, '对公授信', '商贸企业承兑汇票贴现',         2200000.00, DATE_SUB(NOW(), INTERVAL 310 DAY), '后续业务转向他行'),
(11, 'ORD202605140011', 11, '基金保险', '稳健平衡配置混合基金定投',     1500000.00, DATE_SUB(NOW(), INTERVAL 215 DAY), '近半年无新增认购'),
(12, 'ORD202605310012', 12, '定期存款', '企业通知存款7天滚存',          1200000.00, DATE_SUB(NOW(), INTERVAL 198 DAY), '账户活跃度明显下降');

-- 7. 客户流失管理记录 (3 条: 预警中 / 暂缓流失 / 已确认流失)
INSERT INTO `crm_customer_churn`
(`id`, `customer_id`, `customer_no`, `customer_name`, `manager_id`, `manager_name`, `last_order_time`, `warning_time`, `confirm_loss_time`, `status`, `loss_reason`) VALUES
(1, 8,  'BK202509180008', '宏达精密模具厂',     3, '王芳', DATE_SUB(NOW(), INTERVAL 230 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), NULL, 1, NULL),
(2, 9,  'BK202508050009', '周晓雯',             3, '王芳', DATE_SUB(NOW(), INTERVAL 205 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY),  NULL, 0, NULL),
(3, 10, 'BK202504100010', '北方建材贸易有限公司', 4, '陈浩', DATE_SUB(NOW(), INTERVAL 310 DAY), DATE_SUB(NOW(), INTERVAL 60 DAY), DATE_SUB(NOW(), INTERVAL 28 DAY), 2, '竞争对手银行给出更低票据贴现利率及上门收单补贴，多次沟通后客户仍决定迁移主力结算账户');

-- 8. 暂缓流失措施明细
INSERT INTO `crm_churn_reprieve` (`id`, `churn_id`, `measure_content`, `result_feedback`, `operator_id`, `operator_name`, `created_at`) VALUES
(1, 1, '电话回访财务负责人蔡总，了解定存到期未续存原因，得知对方正在比价周边股份行利率。', '客户表示如能申请到同等利率上浮及免费网银U盾服务愿意继续留存。', 3, '王芳', DATE_SUB(NOW(), INTERVAL 16 DAY)),
(2, 1, '已向支行行长申请企业大额存单专属白名单利率额度，并预约本周五携礼上门面谈续存。', '客户已确认周五上午10点在厂区会谈，挽留成功率较高。', 3, '王芳', DATE_SUB(NOW(), INTERVAL 5 DAY));

-- 9. 操作审计日志示例
INSERT INTO `sys_operation_log` (`operator_id`, `operator_name`, `module`, `action`, `target_desc`, `ip_address`, `created_at`) VALUES
(2, '李华', '营销机会', '指派负责人', '将「星海智造精密科技有限公司」指派给客户经理 王芳', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(3, '王芳', '开发计划', '开发成功转正', '营销机会「东海航运国际物流集团」开发成功，自动建档 BK202611010001', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 40 DAY)),
(4, '陈浩', '客户流失', '确认流失', '确认客户「北方建材贸易有限公司」(BK202504100010) 流失并归档原因', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 28 DAY)),
(1, '张明', '权限管理', '初始化角色权限', '完成管理员、销售经理、客户经理三级RBAC权限与管户数据范围配置', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 60 DAY));
