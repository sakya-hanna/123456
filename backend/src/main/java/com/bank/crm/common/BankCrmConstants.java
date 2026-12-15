package com.bank.crm.common;

import java.util.List;

/**
 * 银行 CRM 领域共享常量，确保并行开发各模块状态码与枚举口径严格一致
 */
public final class BankCrmConstants {

    private BankCrmConstants() {
    }

    // 客户等级（对应指导书 P59 五大客群）
    public static final List<String> CUSTOMER_LEVELS = List.of(
            "普通客户", "重点开发客户", "大客户", "合作伙伴", "战略合作伙伴"
    );

    // 机会来源
    public static final List<String> CHANCE_SOURCES = List.of(
            "网点到访", "存量转介", "线上申请", "企业宣讲", "外呼线索"
    );

    // 金融业务订单产品类别
    public static final List<String> PRODUCT_TYPES = List.of(
            "定期存款", "稳健理财", "个人信贷", "对公授信", "基金保险"
    );

    // 营销机会指派状态
    public static final int ASSIGN_UNASSIGNED = 0;
    public static final int ASSIGN_ASSIGNED = 1;

    // 营销机会开发状态
    public static final int DEV_NOT_STARTED = 0;
    public static final int DEV_DEVELOPING = 1;
    public static final int DEV_SUCCESS = 2;
    public static final int DEV_FAILED = 3;

    // 正式客户状态
    public static final int CUSTOMER_LOST = 0;
    public static final int CUSTOMER_NORMAL = 1;
    public static final int CUSTOMER_WARNING = 2;

    // 客户流失管理状态
    public static final int CHURN_WARNING = 0;
    public static final int CHURN_REPRIEVING = 1;
    public static final int CHURN_CONFIRMED = 2;
    public static final int CHURN_RECOVERED = 3;

    // 全部功能权限字典编码
    public static final List<String> ALL_PERMISSIONS = List.of(
            "dashboard:view",
            "marketing:chance:view",
            "marketing:chance:edit",
            "marketing:chance:delete",
            "marketing:chance:assign",
            "marketing:plan:manage",
            "customer:info:manage",
            "customer:info:transfer",
            "customer:phone:plain",
            "churn:manage:view",
            "churn:manage:reprieve",
            "churn:manage:confirm",
            "system:user",
            "system:role",
            "system:log"
    );
}
