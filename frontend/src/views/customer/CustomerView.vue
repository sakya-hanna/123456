<template>
  <div class="customer-page">
    <!-- 顶部银行业务概览条 -->
    <div class="summary-grid">
      <div class="summary-card">
        <div class="summary-label">当前筛选客户总数</div>
        <div class="summary-value tabular-nums">{{ pagination.total }} <span class="summary-unit">户</span></div>
        <div class="summary-sub">
          {{ auth.isAllScope ? '全行客户台账视图' : `本人管户隔离视图（${auth.user?.realName || '客户经理'}）` }}
        </div>
      </div>
      <div class="summary-card">
        <div class="summary-label">本页客户管理资产 (AUM)</div>
        <div class="summary-value gold-text tabular-nums">{{ formatWanYuan(pageTotalAum) }}</div>
        <div class="summary-sub tabular-nums">精确合计：{{ formatCurrency(pageTotalAum) }}</div>
      </div>
      <div class="summary-card">
        <div class="summary-label">本页高价值客群占比</div>
        <div class="summary-value tabular-nums">{{ highValueCount }} <span class="summary-unit">/ {{ records.length }} 户</span></div>
        <div class="summary-sub">大客户 / 合作伙伴 / 战略合作伙伴</div>
      </div>
      <div class="summary-card">
        <div class="summary-label">活跃度风险关注</div>
        <div class="summary-value" :class="warningOrNearCount > 0 ? 'warn-text' : 'ok-text'">
          <span class="tabular-nums">{{ warningOrNearCount }}</span> <span class="summary-unit">户</span>
        </div>
        <div class="summary-sub">含流失预警及超150天临期未交易客户</div>
      </div>
    </div>

    <!-- 主台账卡片 -->
    <div class="page-card">
      <div class="section-header">
        <div>
          <div class="section-title">正式客户档案台账</div>
          <div class="section-desc">维护零售与对公客户核心资产档案、敏感号码合规脱敏查阅、管户移交及历史金融业务订单闭环</div>
        </div>
        <a-space>
          <a-button @click="fetchList">
            <template #icon><ReloadOutlined /></template>
            刷新
          </a-button>
          <a-button
            v-if="auth.hasPerm('customer:info:manage')"
            type="primary"
            @click="openCreateModal"
          >
            <template #icon><PlusOutlined /></template>
            新增正式客户
          </a-button>
        </a-space>
      </div>

      <!-- 多条件组合筛选栏 -->
      <div class="filter-bar">
        <a-form layout="inline" :model="query" class="filter-form" @finish="handleSearch">
          <a-form-item label="客户编号">
            <a-input
              v-model:value="query.customerNo"
              placeholder="如 BK2026..."
              allow-clear
              style="width: 155px"
              @pressEnter="handleSearch"
            />
          </a-form-item>
          <a-form-item label="客户名称">
            <a-input
              v-model:value="query.customerName"
              placeholder="个人或企业名称"
              allow-clear
              style="width: 170px"
              @pressEnter="handleSearch"
            />
          </a-form-item>
          <a-form-item label="客户等级">
            <a-select
              v-model:value="query.customerLevel"
              placeholder="全部等级"
              allow-clear
              style="width: 145px"
            >
              <a-select-option v-for="lvl in CUSTOMER_LEVELS" :key="lvl" :value="lvl">
                {{ lvl }}
              </a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="客群类型">
            <a-select
              v-model:value="query.customerType"
              placeholder="全部类型"
              allow-clear
              style="width: 125px"
            >
              <a-select-option value="CORPORATE">对公客户</a-select-option>
              <a-select-option value="RETAIL">零售客户</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="所在地区">
            <a-auto-complete
              v-model:value="query.region"
              :options="REGION_OPTIONS"
              placeholder="如 华东-上海"
              allow-clear
              style="width: 135px"
            />
          </a-form-item>
          <a-form-item v-if="auth.isAllScope" label="管户经理">
            <a-select
              v-model:value="query.managerId"
              placeholder="全部经理"
              allow-clear
              style="width: 140px"
            >
              <a-select-option v-for="mgr in managerOptions" :key="mgr.id" :value="mgr.id">
                {{ mgr.realName }}
              </a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="状态">
            <a-select
              v-model:value="query.status"
              placeholder="全部状态"
              allow-clear
              style="width: 120px"
            >
              <a-select-option :value="1">正常管户</a-select-option>
              <a-select-option :value="2">流失预警</a-select-option>
              <a-select-option :value="0">已流失</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item>
            <a-space>
              <a-button type="primary" html-type="submit">
                <template #icon><SearchOutlined /></template>
                查询
              </a-button>
              <a-button @click="handleReset">重置</a-button>
            </a-space>
          </a-form-item>
        </a-form>
      </div>

      <!-- 客户台账表格 -->
      <a-table
        row-key="id"
        :columns="columns"
        :data-source="records"
        :loading="loading"
        :pagination="{
          current: pagination.pageNum,
          pageSize: pagination.pageSize,
          total: pagination.total,
          showSizeChanger: true,
          showTotal: (t) => `共 ${t} 户正式客户`
        }"
        :scroll="{ x: 1220 }"
        size="middle"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <!-- 客户编号与名称 -->
          <template v-if="column.key === 'customerInfo'">
            <div class="cust-main-cell">
              <div class="cust-name-row">
                <a class="cust-name-link" @click="openDetailDrawer(record, 'profile')">
                  {{ record.customerName }}
                </a>
                <a-tag :color="record.customerType === 'CORPORATE' ? 'geekblue' : 'cyan'" class="compact-tag">
                  {{ record.customerType === 'CORPORATE' ? '对公' : '零售' }}
                </a-tag>
                <a-tooltip v-if="record.sourceChanceId" title="由营销机会开发成功自动转正建档">
                  <a-tag color="gold" class="compact-tag">商机转正</a-tag>
                </a-tooltip>
              </div>
              <div class="cust-meta-row">
                <span class="code-text">{{ record.customerNo }}</span>
                <span v-if="record.contactName" class="meta-divider">· 联系人：{{ record.contactName }}</span>
              </div>
            </div>
          </template>

          <!-- 五级客群标签 -->
          <template v-else-if="column.key === 'customerLevel'">
            <span class="level-pill" :class="levelClass(record.customerLevel)">
              {{ record.customerLevel }}
            </span>
          </template>

          <!-- AUM 金融资产规模 -->
          <template v-else-if="column.key === 'aumBalance'">
            <div class="aum-cell tabular-nums">
              <div class="aum-primary">{{ formatCurrency(record.aumBalance) }}</div>
              <div class="aum-secondary">{{ formatWanYuan(record.aumBalance) }}</div>
            </div>
          </template>

          <!-- 脱敏手机号 + 点击小眼睛按详情接口查看完整号码 -->
          <template v-else-if="column.key === 'phone'">
            <div class="phone-cell tabular-nums">
              <span>{{ isPhoneRevealed(record.id) ? revealedPhones[record.id] : record.maskedPhone }}</span>
              <a-tooltip
                v-if="auth.hasPerm('customer:phone:plain')"
                :title="isPhoneRevealed(record.id) ? '隐藏明文号码' : '点击授权查看完整号码'"
              >
                <a-button
                  type="text"
                  size="small"
                  class="eye-btn"
                  :loading="Boolean(phoneLoadingMap[record.id])"
                  @click="toggleRevealPhone(record)"
                >
                  <template #icon>
                    <EyeInvisibleOutlined v-if="isPhoneRevealed(record.id)" />
                    <EyeOutlined v-else />
                  </template>
                </a-button>
              </a-tooltip>
            </div>
          </template>

          <!-- 地区与管户经理 -->
          <template v-else-if="column.key === 'managerRegion'">
            <div class="mgr-cell">
              <div class="mgr-name">
                <UserOutlined class="mgr-icon" /> {{ record.managerName }}
              </div>
              <div class="region-sub">{{ record.region }}</div>
            </div>
          </template>

          <!-- 最近业务与未活跃天数 -->
          <template v-else-if="column.key === 'activity'">
            <div class="activity-cell">
              <div class="last-time tabular-nums">{{ formatDate(record.lastOrderTime) || '暂无交易记录' }}</div>
              <div class="inactive-row">
                <a-tag v-if="record.inactiveDays >= 180" color="warning" class="compact-tag">
                  已超期 {{ record.inactiveDays }} 天
                </a-tag>
                <a-tooltip
                  v-else-if="record.status === 1 && record.inactiveDays >= 150"
                  title="距离 180 天流失预警阈值不足 30 天，建议提前关怀续作"
                >
                  <a-tag color="gold" class="compact-tag">
                    临期 · {{ record.inactiveDays }} 天未交易
                  </a-tag>
                </a-tooltip>
                <span v-else class="inactive-normal tabular-nums">
                  距上次交易 {{ record.inactiveDays ?? 0 }} 天
                </span>
              </div>
            </div>
          </template>

          <!-- 客户状态 -->
          <template v-else-if="column.key === 'status'">
            <a-badge
              :status="statusBadgeType(record.status)"
              :text="statusLabel(record.status)"
            />
          </template>

          <!-- 操作列 -->
          <template v-else-if="column.key === 'action'">
            <a-space :size="4" wrap>
              <a-button type="link" size="small" @click="openDetailDrawer(record, 'profile')">
                档案
              </a-button>
              <a-button type="link" size="small" @click="openDetailDrawer(record, 'orders')">
                订单/录单
              </a-button>
              <a-button
                v-if="auth.hasPerm('customer:info:manage')"
                type="link"
                size="small"
                @click="openEditModal(record)"
              >
                编辑
              </a-button>
              <a-button
                v-if="auth.hasPerm('customer:info:transfer')"
                type="link"
                size="small"
                @click="openTransferModal(record)"
              >
                移交
              </a-button>
              <a-popconfirm
                v-if="auth.hasPerm('customer:info:transfer')"
                title="确认逻辑删除该客户档案？删除后不可在常规台账检索。"
                ok-text="确认删除"
                cancel-text="取消"
                @confirm="handleDelete(record)"
              >
                <a-button type="link" danger size="small">删除</a-button>
              </a-popconfirm>
            </a-space>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 新增 / 编辑正式客户弹窗 -->
    <a-modal
      v-model:open="formModalOpen"
      :title="editingId ? '编辑正式客户档案' : '新增正式客户档案'"
      width="680px"
      :confirm-loading="formSubmitting"
      destroy-on-close
      @ok="submitCustomerForm"
    >
      <a-form
        ref="customerFormRef"
        layout="vertical"
        :model="customerForm"
        :rules="customerFormRules"
      >
        <a-row :gutter="16">
          <a-col :span="14">
            <a-form-item label="客户名称（个人姓名或企业全称）" name="customerName">
              <a-input v-model:value="customerForm.customerName" placeholder="请输入客户名称" />
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="客群类型" name="customerType">
              <a-radio-group v-model:value="customerForm.customerType" button-style="solid">
                <a-radio-button value="RETAIL">零售个人</a-radio-button>
                <a-radio-button value="CORPORATE">对公企业</a-radio-button>
              </a-radio-group>
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="五级客群等级" name="customerLevel">
              <a-select v-model:value="customerForm.customerLevel">
                <a-select-option v-for="lvl in CUSTOMER_LEVELS" :key="lvl" :value="lvl">
                  {{ lvl }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="所在地区" name="region">
              <a-auto-complete
                v-model:value="customerForm.region"
                :options="REGION_OPTIONS"
                placeholder="请选择或输入，如 华东-上海"
              />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="主联系人" name="contactName">
              <a-input v-model:value="customerForm.contactName" placeholder="对公填财务/法人，个人可同姓名" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="联系电话" name="phone">
              <a-input v-model:value="customerForm.phone" placeholder="请输入11位手机号或固话" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="管理金融资产规模 AUM (元)" name="aumBalance">
              <a-input-number
                v-model:value="customerForm.aumBalance"
                :min="0"
                :step="10000"
                :precision="2"
                :formatter="(v) => `${v}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')"
                :parser="(v) => v.replace(/,/g, '')"
                style="width: 100%"
                placeholder="0.00"
              />
            </a-form-item>
          </a-col>
          <a-col v-if="auth.isAllScope && !editingId" :span="12">
            <a-form-item label="指定管户客户经理" name="managerId">
              <a-select
                v-model:value="customerForm.managerId"
                placeholder="不选则默认归属当前登录人"
                allow-clear
              >
                <a-select-option v-for="mgr in managerOptions" :key="mgr.id" :value="mgr.id">
                  {{ mgr.realName }}（{{ mgr.branchName || mgr.roleName }}）
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="客户满意度评定" name="satisfaction">
              <a-rate v-model:value="customerForm.satisfaction" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="内部信用等级评定" name="creditRating">
              <a-rate v-model:value="customerForm.creditRating" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="客户资产偏好与管户备注" name="remark">
          <a-textarea
            v-model:value="customerForm.remark"
            :rows="3"
            :maxlength="500"
            show-count
            placeholder="记录客户风险偏好、授信额度到期日、核心结算需求等"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 客户管户移交弹窗 -->
    <a-modal
      v-model:open="transferModalOpen"
      title="客户管户经理移交"
      width="500px"
      :confirm-loading="transferSubmitting"
      destroy-on-close
      @ok="submitTransfer"
    >
      <div v-if="transferTarget" class="transfer-box">
        <a-alert
          type="info"
          show-icon
          class="mb-16"
          message="移交生效后，该客户档案及名下所有未闭环（预警中/暂缓中）的流失挽留记录将自动同步至新管户经理，并写入合规审计日志。"
        />
        <div class="transfer-summary">
          <div><span class="label">客户名称：</span><strong>{{ transferTarget.customerName }}</strong>（{{ transferTarget.customerNo }}）</div>
          <div><span class="label">当前管户经理：</span><a-tag color="blue">{{ transferTarget.managerName }}</a-tag></div>
        </div>
        <a-form layout="vertical" :model="transferForm">
          <a-form-item label="接收管户客户经理" required>
            <a-select
              v-model:value="transferForm.targetManagerId"
              placeholder="请选择目标接收客户经理"
              show-search
              option-filter-prop="label"
            >
              <a-select-option
                v-for="mgr in managerOptions"
                :key="mgr.id"
                :value="mgr.id"
                :label="`${mgr.realName} ${mgr.branchName || ''}`"
                :disabled="mgr.id === transferTarget.managerId"
              >
                {{ mgr.realName }} — {{ mgr.branchName || '总行营业部' }}（{{ mgr.roleName }}）
              </a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="移交原因说明（选填，记入审计日志）">
            <a-textarea
              v-model:value="transferForm.remark"
              :rows="2"
              :maxlength="200"
              placeholder="例如：跨支行属地化服务调整 / 客户晋升私行专属团队对接"
            />
          </a-form-item>
        </a-form>
      </div>
    </a-modal>

    <!-- 右侧详情与历史业务订单双 Tab 抽屉 -->
    <a-drawer
      v-model:open="drawerOpen"
      :title="detail ? `${detail.customerName} · 客户全景档案` : '客户详情'"
      width="780"
      destroy-on-close
    >
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <!-- 抽屉顶部头牌摘要 -->
          <div class="drawer-hero">
            <div class="hero-left">
              <div class="hero-title-row">
                <span class="hero-name">{{ detail.customerName }}</span>
                <span class="level-pill" :class="levelClass(detail.customerLevel)">
                  {{ detail.customerLevel }}
                </span>
                <a-tag :color="detail.customerType === 'CORPORATE' ? 'geekblue' : 'cyan'">
                  {{ detail.customerType === 'CORPORATE' ? '对公客户' : '零售客户' }}
                </a-tag>
                <a-badge :status="statusBadgeType(detail.status)" :text="statusLabel(detail.status)" />
              </div>
              <div class="hero-sub">
                客户编号：<span class="code-text">{{ detail.customerNo }}</span>
                <span class="meta-divider">·</span>
                管户经理：<strong>{{ detail.managerName }}</strong>
                <span class="meta-divider">·</span>
                地区：{{ detail.region }}
              </div>
            </div>
            <div class="hero-right">
              <div class="hero-aum-label">管理金融资产 (AUM)</div>
              <div class="hero-aum-val tabular-nums">{{ formatCurrency(detail.aumBalance) }}</div>
            </div>
          </div>

          <!-- 若处于流失预警态，提供双通道闭环引导提示 -->
          <a-alert
            v-if="detail.status === 2"
            type="warning"
            show-icon
            class="mb-16"
            message="该客户当前处于【流失预警/暂缓挽留】状态"
          >
            <template #description>
              <div class="warn-banner-actions">
                <span>距离前次业务交易已达 <strong>{{ detail.inactiveDays }}</strong> 天。录入一笔新金融业务订单可自动解除预警并标记已挽回！</span>
                <a-space>
                  <a-button size="small" type="primary" ghost @click="activeTab = 'orders'">
                    立即录单自动挽回
                  </a-button>
                  <a-button
                    v-if="auth.hasPerm('churn:manage:view')"
                    size="small"
                    @click="goToChurnPool(detail.customerName)"
                  >
                    前往流失挽留台
                  </a-button>
                </a-space>
              </div>
            </template>
          </a-alert>

          <a-tabs v-model:activeKey="activeTab">
            <!-- Tab 1：基础档案与星级 -->
            <a-tab-pane key="profile" tab="基础档案与星级">
              <div class="mini-kpi-row">
                <div class="mini-kpi">
                  <div class="mini-kpi-label">资产折合规模</div>
                  <div class="mini-kpi-val tabular-nums">{{ formatWanYuan(detail.aumBalance) }}</div>
                </div>
                <div class="mini-kpi">
                  <div class="mini-kpi-label">历史业务订单</div>
                  <div class="mini-kpi-val tabular-nums">{{ detail.orderCount ?? orders.length }} 笔</div>
                </div>
                <div class="mini-kpi">
                  <div class="mini-kpi-label">未交易间隔</div>
                  <div class="mini-kpi-val tabular-nums" :class="{ 'warn-text': detail.inactiveDays >= 180 }">
                    {{ detail.inactiveDays ?? 0 }} 天
                  </div>
                </div>
                <div class="mini-kpi">
                  <div class="mini-kpi-label">建档来源</div>
                  <div class="mini-kpi-val">{{ detail.sourceChanceId ? `商机 #${detail.sourceChanceId} 转正` : '正式建档' }}</div>
                </div>
              </div>

              <a-descriptions bordered :column="2" size="small" class="profile-desc">
                <a-descriptions-item label="客户编号">
                  <span class="code-text">{{ detail.customerNo }}</span>
                </a-descriptions-item>
                <a-descriptions-item label="管户客户经理">
                  {{ detail.managerName }}
                </a-descriptions-item>
                <a-descriptions-item label="主联系人">
                  {{ detail.contactName || detail.customerName }}
                </a-descriptions-item>
                <a-descriptions-item label="联系电话">
                  <span class="tabular-nums">
                    {{ drawerShowPlainPhone && detail.phone ? detail.phone : detail.maskedPhone }}
                  </span>
                  <a-button
                    v-if="detail.phone"
                    type="link"
                    size="small"
                    @click="drawerShowPlainPhone = !drawerShowPlainPhone"
                  >
                    {{ drawerShowPlainPhone ? '隐藏' : '显示完整号码' }}
                  </a-button>
                </a-descriptions-item>
                <a-descriptions-item label="客户满意度">
                  <a-rate :value="detail.satisfaction || 4" disabled />
                </a-descriptions-item>
                <a-descriptions-item label="内部信用等级">
                  <a-rate :value="detail.creditRating || 4" disabled />
                </a-descriptions-item>
                <a-descriptions-item label="前次交易时间">
                  <span class="tabular-nums">{{ detail.lastOrderTime || '暂无交易' }}</span>
                </a-descriptions-item>
                <a-descriptions-item label="档案建立时间">
                  <span class="tabular-nums">{{ detail.createdAt || '-' }}</span>
                </a-descriptions-item>
                <a-descriptions-item label="管户备注与偏好" :span="2">
                  {{ detail.remark || '暂无备注信息' }}
                </a-descriptions-item>
              </a-descriptions>
            </a-tab-pane>

            <!-- Tab 2：历史金融业务订单与快速录单 -->
            <a-tab-pane key="orders" :tab="`历史金融业务订单与快速录单 (${orders.length})`">
              <!-- 快速录单面板 -->
              <div v-if="auth.hasPerm('customer:info:manage')" class="quick-order-panel">
                <div class="panel-head">
                  <div class="panel-title">
                    <TransactionOutlined /> 快速录入新金融业务单
                  </div>
                  <span class="panel-hint">自动生成 ORD 单号 · 自动刷新交易时间 · 预警客户自动触发挽回闭环</span>
                </div>

                <a-form layout="vertical" :model="orderForm" class="order-form">
                  <a-row :gutter="12">
                    <a-col :span="8">
                      <a-form-item label="金融业务类别" required>
                        <a-select v-model:value="orderForm.productType" @change="handleProductTypeChange">
                          <a-select-option v-for="pt in PRODUCT_TYPES" :key="pt" :value="pt">
                            {{ pt }}
                          </a-select-option>
                        </a-select>
                      </a-form-item>
                    </a-col>
                    <a-col :span="16">
                      <a-form-item label="具体金融产品名称" required>
                        <a-input
                          v-model:value="orderForm.productName"
                          placeholder="请输入或点击下方银行常销产品快捷填充"
                        />
                        <div class="preset-chips">
                          <span class="chip-tip">快捷产品：</span>
                          <a-tag
                            v-for="preset in currentProductPresets"
                            :key="preset"
                            class="clickable-chip"
                            @click="orderForm.productName = preset"
                          >
                            + {{ preset }}
                          </a-tag>
                        </div>
                      </a-form-item>
                    </a-col>
                  </a-row>

                  <a-row :gutter="12" align="middle">
                    <a-col :span="8">
                      <a-form-item label="认购 / 授信交易金额 (元)" required>
                        <a-input-number
                          v-model:value="orderForm.amount"
                          :min="0.01"
                          :step="50000"
                          :precision="2"
                          :formatter="(v) => `${v}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')"
                          :parser="(v) => v.replace(/,/g, '')"
                          style="width: 100%"
                          placeholder="请输入金额"
                        />
                      </a-form-item>
                    </a-col>
                    <a-col :span="8">
                      <a-form-item label="交易时间（默认当前时刻）">
                        <a-date-picker
                          v-model:value="orderForm.orderTime"
                          show-time
                          value-format="YYYY-MM-DD HH:mm:ss"
                          placeholder="留空默认当前时间"
                          style="width: 100%"
                        />
                      </a-form-item>
                    </a-col>
                    <a-col :span="8">
                      <a-form-item label="同步累加客户 AUM 资产">
                        <a-space>
                          <a-switch v-model:checked="orderForm.syncAum" />
                          <span class="aum-switch-tip">
                            {{ orderForm.syncAum ? '计入净增 AUM' : '授信/续期不累加' }}
                          </span>
                        </a-space>
                      </a-form-item>
                    </a-col>
                  </a-row>

                  <a-row :gutter="12" align="middle">
                    <a-col :span="18">
                      <a-input
                        v-model:value="orderForm.remark"
                        placeholder="业务备注（选填，如：1年期年化3.15% / 专属贵宾额度续存）"
                      />
                    </a-col>
                    <a-col :span="6" style="text-align: right">
                      <a-button
                        type="primary"
                        block
                        :loading="orderSubmitting"
                        @click="submitNewOrder"
                      >
                        确认录入业务单
                      </a-button>
                    </a-col>
                  </a-row>
                </a-form>
              </div>

              <!-- 历史订单汇总与列表 -->
              <div class="orders-list-header">
                <span>历史业务交易台账</span>
                <span class="orders-sum tabular-nums">
                  累计发生额：<strong>{{ formatCurrency(totalOrdersAmount) }}</strong>
                </span>
              </div>

              <a-table
                row-key="id"
                :columns="orderColumns"
                :data-source="orders"
                :loading="ordersLoading"
                :pagination="{ pageSize: 6, showSizeChanger: false }"
                size="small"
              >
                <template #bodyCell="{ column, record }">
                  <template v-if="column.key === 'orderNo'">
                    <span class="code-text">{{ record.orderNo }}</span>
                  </template>
                  <template v-else-if="column.key === 'productType'">
                    <a-tag :color="productTypeColor(record.productType)">
                      {{ record.productType }}
                    </a-tag>
                  </template>
                  <template v-else-if="column.key === 'amount'">
                    <span class="aum-primary tabular-nums">{{ formatCurrency(record.amount) }}</span>
                  </template>
                </template>
              </a-table>
            </a-tab-pane>
          </a-tabs>
        </template>
      </a-spin>
    </a-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { Modal, message } from 'ant-design-vue';
import {
  EyeInvisibleOutlined,
  EyeOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  TransactionOutlined,
  UserOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { customerApi } from '@/api/customer';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const CUSTOMER_LEVELS = ['普通客户', '重点开发客户', '大客户', '合作伙伴', '战略合作伙伴'];
const PRODUCT_TYPES = ['定期存款', '稳健理财', '个人信贷', '对公授信', '基金保险'];
const ASSET_TYPES = new Set(['定期存款', '稳健理财', '基金保险']);
const REGION_OPTIONS = [
  { value: '华东-上海' },
  { value: '华北-北京' },
  { value: '华南-深圳' },
  { value: '西南-成都' },
  { value: '华中-武汉' },
  { value: '华东-杭州' }
];

const PRODUCT_PRESETS = {
  定期存款: ['个人3年期可转让大额存单', '企业协定大额定期存款1年期', '结构性存款稳盈90天'],
  稳健理财: ['私行臻享R2固收增强180天', '对公现金管理T+0添利宝', '季季盈低波稳健净值理财'],
  个人信贷: ['菁英消费信用贷1年期', '个人经营抵押周转贷'],
  对公授信: ['制造业设备更新中长期专贷', '跨境贸易流动资金综合授信', '中小企业经营周转抵押贷'],
  基金保险: ['稳健平衡配置混合基金定投', '传世金生家族终身寿险信托计划']
};

const loading = ref(false);
const records = ref([]);
const managerOptions = ref([]);
const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
});

const query = reactive({
  customerNo: '',
  customerName: '',
  region: '',
  managerId: undefined,
  customerLevel: undefined,
  customerType: undefined,
  status: undefined
});

// 列表手机号按需脱敏/明文切换状态
const revealedPhones = reactive({});
const phoneVisibleMap = reactive({});
const phoneLoadingMap = reactive({});

// 新增/编辑弹窗状态
const formModalOpen = ref(false);
const formSubmitting = ref(false);
const editingId = ref(null);
const customerFormRef = ref(null);
const customerForm = reactive({
  customerName: '',
  customerType: 'RETAIL',
  region: '华东-上海',
  managerId: undefined,
  customerLevel: '重点开发客户',
  contactName: '',
  phone: '',
  aumBalance: 0,
  satisfaction: 4,
  creditRating: 4,
  remark: ''
});

const customerFormRules = {
  customerName: [{ required: true, message: '请输入客户名称', trigger: 'blur' }],
  customerLevel: [{ required: true, message: '请选择客户等级', trigger: 'change' }],
  region: [{ required: true, message: '请输入或选择所在地区', trigger: 'change' }],
  phone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^[0-9\-+]{7,20}$/, message: '请输入有效的电话号码', trigger: 'blur' }
  ]
};

// 管户移交弹窗状态
const transferModalOpen = ref(false);
const transferSubmitting = ref(false);
const transferTarget = ref(null);
const transferForm = reactive({
  targetManagerId: undefined,
  remark: ''
});

// 右侧详情与订单抽屉状态
const drawerOpen = ref(false);
const detailLoading = ref(false);
const detail = ref(null);
const activeTab = ref('profile');
const drawerShowPlainPhone = ref(false);

const ordersLoading = ref(false);
const orders = ref([]);
const orderSubmitting = ref(false);
const orderForm = reactive({
  productType: '定期存款',
  productName: '',
  amount: undefined,
  orderTime: undefined,
  syncAum: true,
  remark: ''
});

const columns = [
  { title: '客户名称 / 编号', key: 'customerInfo', width: 255, fixed: 'left' },
  { title: '客户等级', key: 'customerLevel', width: 130 },
  { title: '管理资产 (AUM)', key: 'aumBalance', align: 'right', width: 170 },
  { title: '联系电话（脱敏）', key: 'phone', width: 155 },
  { title: '管户经理 / 地区', key: 'managerRegion', width: 145 },
  { title: '最近业务与活跃度', key: 'activity', width: 175 },
  { title: '状态', key: 'status', width: 105 },
  { title: '操作', key: 'action', width: 225, fixed: 'right' }
];

const orderColumns = [
  { title: '业务单号', key: 'orderNo', dataIndex: 'orderNo', width: 155 },
  { title: '业务类别', key: 'productType', dataIndex: 'productType', width: 100 },
  { title: '金融产品名称', dataIndex: 'productName', ellipsis: true },
  { title: '交易金额', key: 'amount', align: 'right', width: 140 },
  { title: '交易时间', dataIndex: 'orderTime', width: 155 }
];

const pageTotalAum = computed(() =>
  records.value.reduce((sum, item) => sum + Number(item.aumBalance || 0), 0)
);

const highValueCount = computed(
  () =>
    records.value.filter((r) =>
      ['大客户', '合作伙伴', '战略合作伙伴'].includes(r.customerLevel)
    ).length
);

const warningOrNearCount = computed(
  () =>
    records.value.filter(
      (r) => r.status === 2 || (r.status === 1 && Number(r.inactiveDays || 0) >= 150)
    ).length
);

const currentProductPresets = computed(() => PRODUCT_PRESETS[orderForm.productType] || []);

const totalOrdersAmount = computed(() =>
  orders.value.reduce((sum, item) => sum + Number(item.amount || 0), 0)
);

function formatCurrency(val) {
  const num = Number(val || 0);
  return `¥ ${num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function formatWanYuan(val) {
  const num = Number(val || 0);
  if (num >= 10000) {
    return `${(num / 10000).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} 万元`;
  }
  return formatCurrency(num);
}

function formatDate(dateStr) {
  if (!dateStr) return '';
  return String(dateStr).slice(0, 10);
}

function levelClass(level) {
  const map = {
    战略合作伙伴: 'lvl-strategic',
    合作伙伴: 'lvl-partner',
    大客户: 'lvl-vip',
    重点开发客户: 'lvl-key',
    普通客户: 'lvl-normal'
  };
  return map[level] || 'lvl-normal';
}

function statusBadgeType(status) {
  if (status === 1) return 'success';
  if (status === 2) return 'warning';
  return 'error';
}

function statusLabel(status) {
  if (status === 1) return '正常';
  if (status === 2) return '流失预警';
  return '已流失';
}

function productTypeColor(type) {
  const map = {
    定期存款: 'blue',
    稳健理财: 'gold',
    个人信贷: 'cyan',
    对公授信: 'purple',
    基金保险: 'green'
  };
  return map[type] || 'default';
}

async function fetchManagers() {
  if (!auth.isAllScope && !auth.hasPerm('customer:info:transfer')) return;
  try {
    const list = await customerApi.listManagers();
    managerOptions.value = Array.isArray(list) ? list : [];
  } catch {
    managerOptions.value = [];
  }
}

async function fetchList() {
  loading.value = true;
  try {
    const res = await customerApi.pageCustomers({
      ...query,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    });
    records.value = res?.records || [];
    pagination.total = res?.total || 0;
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pagination.pageNum = 1;
  fetchList();
}

function handleReset() {
  query.customerNo = '';
  query.customerName = '';
  query.region = '';
  query.managerId = undefined;
  query.customerLevel = undefined;
  query.customerType = undefined;
  query.status = undefined;
  pagination.pageNum = 1;
  fetchList();
}

function handleTableChange(pag) {
  pagination.pageNum = pag.current;
  pagination.pageSize = pag.pageSize;
  fetchList();
}

function isPhoneRevealed(id) {
  return Boolean(phoneVisibleMap[id] && revealedPhones[id]);
}

async function toggleRevealPhone(record) {
  const id = record.id;
  if (phoneVisibleMap[id]) {
    phoneVisibleMap[id] = false;
    return;
  }
  if (revealedPhones[id]) {
    phoneVisibleMap[id] = true;
    return;
  }
  phoneLoadingMap[id] = true;
  try {
    const info = await customerApi.getCustomerDetail(id);
    if (info?.phone) {
      revealedPhones[id] = info.phone;
      phoneVisibleMap[id] = true;
    } else {
      message.warning('当前角色未授权查看完整明文手机号');
    }
  } finally {
    phoneLoadingMap[id] = false;
  }
}

function openCreateModal() {
  editingId.value = null;
  Object.assign(customerForm, {
    customerName: '',
    customerType: 'RETAIL',
    region: '华东-上海',
    managerId: undefined,
    customerLevel: '重点开发客户',
    contactName: '',
    phone: '',
    aumBalance: 0,
    satisfaction: 4,
    creditRating: 4,
    remark: ''
  });
  formModalOpen.value = true;
}

async function openEditModal(record) {
  editingId.value = record.id;
  let fullPhone = revealedPhones[record.id] || '';
  if (!fullPhone) {
    const info = await customerApi.getCustomerDetail(record.id);
    fullPhone = info?.phone || '';
    if (fullPhone) {
      revealedPhones[record.id] = fullPhone;
    }
  }
  Object.assign(customerForm, {
    customerName: record.customerName,
    customerType: record.customerType || 'RETAIL',
    region: record.region,
    managerId: record.managerId,
    customerLevel: record.customerLevel,
    contactName: record.contactName || '',
    phone: fullPhone,
    aumBalance: Number(record.aumBalance || 0),
    satisfaction: record.satisfaction || 4,
    creditRating: record.creditRating || 4,
    remark: record.remark || ''
  });
  formModalOpen.value = true;
}

async function submitCustomerForm() {
  await customerFormRef.value?.validate();
  formSubmitting.value = true;
  try {
    if (editingId.value) {
      const updated = await customerApi.updateCustomer(editingId.value, { ...customerForm });
      if (updated?.phone) {
        revealedPhones[editingId.value] = updated.phone;
      }
      message.success('客户档案修改成功');
    } else {
      const created = await customerApi.createCustomer({ ...customerForm });
      message.success(`客户建档成功，编号：${created?.customerNo || ''}`);
    }
    formModalOpen.value = false;
    fetchList();
    if (drawerOpen.value && detail.value && detail.value.id === editingId.value) {
      await loadCustomerDetailAndOrders(editingId.value);
    }
  } finally {
    formSubmitting.value = false;
  }
}

async function handleDelete(record) {
  await customerApi.deleteCustomer(record.id);
  message.success(`已逻辑删除客户「${record.customerName}」`);
  if (drawerOpen.value && detail.value?.id === record.id) {
    drawerOpen.value = false;
  }
  fetchList();
}

function openTransferModal(record) {
  if (managerOptions.value.length === 0) {
    fetchManagers();
  }
  transferTarget.value = record;
  transferForm.targetManagerId = undefined;
  transferForm.remark = '';
  transferModalOpen.value = true;
}

async function submitTransfer() {
  if (!transferForm.targetManagerId) {
    message.warning('请选择接收管户的客户经理');
    return;
  }
  transferSubmitting.value = true;
  try {
    await customerApi.transferCustomer(transferTarget.value.id, {
      targetManagerId: transferForm.targetManagerId,
      remark: transferForm.remark
    });
    message.success('管户移交已完成，未闭环流失记录已同步更新');
    transferModalOpen.value = false;
    fetchList();
    if (drawerOpen.value && detail.value?.id === transferTarget.value.id) {
      await loadCustomerDetailAndOrders(transferTarget.value.id);
    }
  } finally {
    transferSubmitting.value = false;
  }
}

async function openDetailDrawer(record, tab = 'profile') {
  activeTab.value = tab;
  drawerShowPlainPhone.value = false;
  resetOrderForm();
  drawerOpen.value = true;
  await loadCustomerDetailAndOrders(record.id);
}

async function loadCustomerDetailAndOrders(customerId) {
  detailLoading.value = true;
  ordersLoading.value = true;
  try {
    const [detailData, orderList] = await Promise.all([
      customerApi.getCustomerDetail(customerId),
      customerApi.listOrders(customerId)
    ]);
    detail.value = detailData;
    if (detailData?.phone) {
      revealedPhones[customerId] = detailData.phone;
    }
    orders.value = Array.isArray(orderList) ? orderList : [];
  } finally {
    detailLoading.value = false;
    ordersLoading.value = false;
  }
}

function handleProductTypeChange(val) {
  orderForm.syncAum = ASSET_TYPES.has(val);
}

function resetOrderForm() {
  orderForm.productType = '定期存款';
  orderForm.productName = '';
  orderForm.amount = undefined;
  orderForm.orderTime = undefined;
  orderForm.syncAum = true;
  orderForm.remark = '';
}

async function submitNewOrder() {
  if (!orderForm.productType || !orderForm.productName?.trim()) {
    message.warning('请选择业务类别并填写具体金融产品名称');
    return;
  }
  if (!orderForm.amount || Number(orderForm.amount) <= 0) {
    message.warning('请输入大于 0 的交易金额');
    return;
  }
  if (!detail.value?.id) return;

  orderSubmitting.value = true;
  try {
    const res = await customerApi.createOrder(detail.value.id, {
      productType: orderForm.productType,
      productName: orderForm.productName.trim(),
      amount: orderForm.amount,
      orderTime: orderForm.orderTime || undefined,
      syncAum: orderForm.syncAum,
      remark: orderForm.remark
    });

    if (res?.autoRecovered) {
      Modal.success({
        title: '业务录单成功 · 已触发流失预警自动挽回！',
        content: `单号 ${res.orderNo} 已入账。系统检测到客户「${detail.value.customerName}」此前处于流失预警/暂缓期，现已自动将其未闭环流失记录标记为【已挽回】，并恢复正式客户状态为【正常】！`
      });
    } else {
      message.success(`业务单录入成功（单号：${res?.orderNo || ''}）`);
    }

    resetOrderForm();
    await loadCustomerDetailAndOrders(detail.value.id);
    fetchList();
  } finally {
    orderSubmitting.value = false;
  }
}

function goToChurnPool(customerName) {
  drawerOpen.value = false;
  router.push({ path: '/customer/churn', query: { customerName } });
}

onMounted(() => {
  if (route.query.customerNo) {
    query.customerNo = String(route.query.customerNo);
  }
  if (route.query.customerName) {
    query.customerName = String(route.query.customerName);
  }
  fetchManagers();
  fetchList();
});
</script>

<style scoped>
.customer-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.summary-card {
  background: var(--bank-card-bg, #ffffff);
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: var(--bank-radius, 12px);
  padding: 16px 18px;
  box-shadow: 0 2px 8px rgba(11, 31, 58, 0.03);
}

.summary-label {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
  margin-bottom: 6px;
}

.summary-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--bank-navy, #0b1f3a);
  line-height: 1.25;
}

.summary-unit {
  font-size: 13px;
  font-weight: 500;
  color: var(--bank-text-sub, #5c6b82);
}

.summary-sub {
  margin-top: 6px;
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.gold-text {
  color: #b5811c;
}

.warn-text {
  color: #d46b08;
}

.ok-text {
  color: #1d8348;
}

.section-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--bank-text-main, #182436);
}

.section-desc {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
  margin-top: 3px;
}

.filter-bar {
  background: #f8fafd;
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: 10px;
  padding: 12px 14px 4px;
  margin-bottom: 16px;
}

.filter-form :deep(.ant-form-item) {
  margin-bottom: 10px;
}

.cust-main-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.cust-name-row {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.cust-name-link {
  font-weight: 600;
  color: var(--bank-primary, #1449a8);
  cursor: pointer;
}

.cust-name-link:hover {
  text-decoration: underline;
}

.cust-meta-row {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.code-text {
  font-family: "JetBrains Mono", "SFMono-Regular", Consolas, monospace;
  font-size: 12px;
  color: #394b65;
}

.meta-divider {
  margin: 0 4px;
  color: #8c9bb0;
}

.compact-tag {
  margin-inline-end: 0;
  font-size: 11px;
  line-height: 18px;
  padding: 0 6px;
}

.level-pill {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  border: 1px solid transparent;
}

.lvl-strategic {
  background: linear-gradient(135deg, #fff9eb, #f7e6be);
  color: #875908;
  border-color: #e4c37a;
}

.lvl-partner {
  background: #f2f0ff;
  color: #4b32a8;
  border-color: #d6cffc;
}

.lvl-vip {
  background: #ebf2ff;
  color: #1449a8;
  border-color: #c2d7ff;
}

.lvl-key {
  background: #e8f8f5;
  color: #0e7c6b;
  border-color: #bcebe3;
}

.lvl-normal {
  background: #f2f5f9;
  color: #4e5d73;
  border-color: #dce3ed;
}

.aum-cell {
  line-height: 1.3;
}

.aum-primary {
  font-weight: 600;
  color: var(--bank-text-main, #182436);
}

.aum-secondary {
  font-size: 11px;
  color: var(--bank-text-sub, #5c6b82);
}

.phone-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.eye-btn {
  color: var(--bank-primary, #1449a8);
  padding: 0 4px;
  height: 22px;
}

.mgr-cell {
  line-height: 1.35;
}

.mgr-name {
  font-weight: 500;
  font-size: 13px;
}

.mgr-icon {
  color: var(--bank-primary, #1449a8);
  font-size: 12px;
}

.region-sub {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.activity-cell {
  line-height: 1.35;
}

.last-time {
  font-size: 12px;
  color: var(--bank-text-main, #182436);
}

.inactive-normal {
  font-size: 11px;
  color: var(--bank-text-sub, #5c6b82);
}

.mb-16 {
  margin-bottom: 16px;
}

.transfer-summary {
  background: #f6f9fe;
  border: 1px solid #e1eaf7;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 16px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
}

.transfer-summary .label {
  color: var(--bank-text-sub, #5c6b82);
}

.drawer-hero {
  background: linear-gradient(135deg, #0b1f3a 0%, #173a6a 100%);
  color: #fff;
  border-radius: 12px;
  padding: 18px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.hero-name {
  font-size: 18px;
  font-weight: 700;
}

.drawer-hero :deep(.ant-badge-status-text) {
  color: rgba(255, 255, 255, 0.9);
}

.hero-sub {
  margin-top: 8px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.78);
}

.hero-sub .code-text {
  color: #f4d58d;
}

.hero-right {
  text-align: right;
  flex-shrink: 0;
}

.hero-aum-label {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.7);
}

.hero-aum-val {
  font-size: 20px;
  font-weight: 700;
  color: #f4d58d;
  margin-top: 2px;
}

.warn-banner-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.mini-kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}

.mini-kpi {
  background: #f7f9fc;
  border: 1px solid var(--bank-border, #e6ecf5);
  border-radius: 8px;
  padding: 10px 12px;
}

.mini-kpi-label {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.mini-kpi-val {
  font-size: 15px;
  font-weight: 600;
  margin-top: 4px;
  color: var(--bank-navy, #0b1f3a);
}

.quick-order-panel {
  background: #f7fafe;
  border: 1px solid #dbe7f7;
  border-radius: 10px;
  padding: 14px 16px;
  margin-bottom: 16px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--bank-navy, #0b1f3a);
}

.panel-hint {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.order-form :deep(.ant-form-item) {
  margin-bottom: 10px;
}

.preset-chips {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.chip-tip {
  font-size: 11px;
  color: var(--bank-text-sub, #5c6b82);
}

.clickable-chip {
  cursor: pointer;
  font-size: 11px;
  margin-inline-end: 0;
  background: #fff;
  border-color: #cfdcf0;
}

.clickable-chip:hover {
  color: var(--bank-primary, #1449a8);
  border-color: var(--bank-primary, #1449a8);
}

.aum-switch-tip {
  font-size: 12px;
  color: var(--bank-text-sub, #5c6b82);
}

.orders-list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
}

.orders-sum {
  font-weight: 400;
  color: var(--bank-text-sub, #5c6b82);
}

@media (max-width: 1100px) {
  .summary-grid,
  .mini-kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
