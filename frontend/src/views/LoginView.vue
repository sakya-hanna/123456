<template>
  <div class="login-page">
    <!-- ================= 左：品牌叙事 ================= -->
    <section class="login-hero" aria-label="系统介绍">
      <svg class="hero-bg" viewBox="0 0 800 900" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
        <defs>
          <radialGradient id="lg-glow" cx="78%" cy="18%" r="60%">
            <stop offset="0" stop-color="#2a4f86" stop-opacity="0.55" />
            <stop offset="1" stop-color="#0a1a33" stop-opacity="0" />
          </radialGradient>
          <linearGradient id="lg-line" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" stop-color="#d9c08f" stop-opacity="0" />
            <stop offset="0.45" stop-color="#d9c08f" stop-opacity="0.55" />
            <stop offset="1" stop-color="#f1dcaa" stop-opacity="0.9" />
          </linearGradient>
          <linearGradient id="lg-area" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stop-color="#d9c08f" stop-opacity="0.14" />
            <stop offset="1" stop-color="#d9c08f" stop-opacity="0" />
          </linearGradient>
          <pattern id="lg-grid" width="40" height="40" patternUnits="userSpaceOnUse">
            <path d="M40 0H0V40" fill="none" stroke="#ffffff" stroke-opacity="0.035" stroke-width="1" />
          </pattern>
        </defs>

        <rect width="800" height="900" fill="url(#lg-grid)" />
        <rect width="800" height="900" fill="url(#lg-glow)" />

        <!-- 金融等高线 -->
        <g fill="none" stroke-linejoin="round">
          <path
            v-for="(c, i) in contours"
            :key="`c-${i}`"
            :d="c.d"
            stroke="#d9c08f"
            :stroke-opacity="c.opacity"
            :stroke-width="c.width"
          />
        </g>

        <!-- 资产走势线 -->
        <path :d="trend.area" fill="url(#lg-area)" />
        <path :d="trend.line" fill="none" stroke="url(#lg-line)" stroke-width="1.6" />
        <g>
          <circle
            v-for="(p, i) in trend.points"
            :key="`p-${i}`"
            :cx="p[0]"
            :cy="p[1]"
            r="2.4"
            fill="#0a1a33"
            stroke="#e6cf9c"
            stroke-opacity="0.75"
            stroke-width="1.2"
          />
        </g>
        <circle :cx="trend.last[0]" :cy="trend.last[1]" r="10" fill="#f1dcaa" fill-opacity="0.12" class="pulse-dot" />
        <circle :cx="trend.last[0]" :cy="trend.last[1]" r="3.6" fill="#f1dcaa" />
      </svg>

      <div class="hero-content">
        <header class="hero-brand">
          <BrandLogo :size="44" />
          <div>
            <div class="hero-brand-name">某银行 · 客户关系管理系统</div>
            <div class="hero-brand-en">BANK CRM · RELATIONSHIP MANAGEMENT CONSOLE</div>
          </div>
        </header>

        <div class="hero-main">
          <div class="hero-eyebrow">
            <span class="eyebrow-line" />
            私人银行 · 公司金融 · 零售客群
          </div>
          <h1 class="hero-title">
            以客户为中心的<br />
            <span class="gold-text">全生命周期</span>经营平台
          </h1>
          <p class="hero-desc">
            聚焦高价值客群分层经营，打通营销商机、客户开发、档案沉淀与流失挽留全链路，
            以严格的管户数据隔离守护每一位客户的资产信息安全。
          </p>

          <ol class="lifecycle">
            <li v-for="(s, i) in lifecycle" :key="s.title" class="lc-step">
              <span class="lc-node">{{ String(i + 1).padStart(2, '0') }}</span>
              <span class="lc-title">{{ s.title }}</span>
              <span class="lc-desc">{{ s.desc }}</span>
            </li>
          </ol>

          <div class="hero-metrics">
            <div v-for="m in metrics" :key="m.label" class="metric">
              <div class="metric-value">
                <span class="num">{{ m.value }}</span><small>{{ m.unit }}</small>
              </div>
              <div class="metric-label">{{ m.label }}</div>
            </div>
          </div>
        </div>

        <footer class="hero-foot">
          <span>© {{ year }} 某银行 科技运营部</span>
          <span class="foot-sep" />
          <span>JWT 安全鉴权 · BCrypt 密码加密 · 全程操作审计</span>
        </footer>
      </div>
    </section>

    <!-- ================= 右：登录表单 ================= -->
    <section class="login-side" aria-label="员工登录">
      <div class="login-card">
        <div class="mobile-brand">
          <BrandLogo :size="36" />
          <span>某银行 · 客户关系管理系统</span>
        </div>

        <div class="card-head">
          <h2>员工安全登录</h2>
          <p>欢迎回来，请使用行内员工账号登录工作台</p>
        </div>

        <a-form ref="formRef" layout="vertical" :model="form" class="login-form" @finish="handleLogin">
          <a-form-item label="员工账号" name="username" :rules="[{ required: true, message: '请输入员工账号' }]">
            <a-input
              v-model:value="form.username"
              size="large"
              placeholder="请输入员工账号"
              autocomplete="username"
              allow-clear
            >
              <template #prefix><UserOutlined class="input-icon" /></template>
            </a-input>
          </a-form-item>
          <a-form-item label="登录密码" name="password" :rules="[{ required: true, message: '请输入登录密码' }]">
            <a-input-password
              v-model:value="form.password"
              size="large"
              placeholder="请输入登录密码"
              autocomplete="current-password"
              @keyup="detectCaps"
              @keydown="detectCaps"
            >
              <template #prefix><LockOutlined class="input-icon" /></template>
            </a-input-password>
            <div v-if="capsOn" class="caps-tip"><WarningOutlined /> 大写锁定已开启</div>
          </a-form-item>

          <a-button type="primary" html-type="submit" size="large" block :loading="submitting" class="submit-btn">
            {{ submitting ? '正在验证身份…' : '登 录' }}
          </a-button>
        </a-form>

        <div class="demo-block">
          <div class="demo-head">
            <span class="demo-title">答辩演示 · 角色快选</span>
            <span class="demo-hint">点击卡片填充 · 双击直接登录 · 密码 <b class="num">123456</b></span>
          </div>

          <div class="demo-grid" role="listbox" aria-label="演示账号">
            <div
              v-for="acc in demoAccounts"
              :key="acc.username"
              class="role-card"
              :class="[`tone-${acc.tone}`, { 'is-active': form.username === acc.username && form.password === DEMO_PWD }]"
              role="option"
              tabindex="0"
              :aria-selected="form.username === acc.username"
              @click="fill(acc)"
              @dblclick="quickLogin(acc)"
              @keydown.enter.prevent="quickLogin(acc)"
              @keydown.space.prevent="fill(acc)"
            >
              <div class="rc-top">
                <span class="rc-avatar">{{ acc.realName.slice(0, 1) }}</span>
                <div class="rc-id">
                  <div class="rc-name">
                    {{ acc.realName }}
                    <span class="rc-role">{{ acc.roleName }}</span>
                  </div>
                  <div class="rc-user num">{{ acc.username }}</div>
                </div>
                <CheckCircleFilled class="rc-check" />
              </div>
              <div class="rc-duty">{{ acc.duty }}</div>
              <div class="rc-foot">
                <span class="rc-scope" :class="acc.scope === 'ALL' ? 'is-all' : 'is-self'">
                  <GlobalOutlined v-if="acc.scope === 'ALL'" />
                  <LockOutlined v-else />
                  {{ acc.scope === 'ALL' ? '全行视图' : '管户隔离' }}
                </span>
                <button type="button" class="rc-go" :disabled="submitting" @click.stop="quickLogin(acc)">
                  直接登录<ArrowRightOutlined />
                </button>
              </div>
            </div>
          </div>
        </div>

        <div class="card-foot">
          <SafetyCertificateOutlined />
          <span>本系统仅限授权员工使用，所有登录与业务操作均将记录审计日志</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  ArrowRightOutlined,
  CheckCircleFilled,
  GlobalOutlined,
  LockOutlined,
  SafetyCertificateOutlined,
  UserOutlined,
  WarningOutlined
} from '@ant-design/icons-vue';
import { useAuthStore } from '@/stores/auth';
import BrandLogo from '@/components/BrandLogo.vue';

const router = useRouter();
const auth = useAuthStore();
const submitting = ref(false);
const formRef = ref();
const form = reactive({ username: '', password: '' });
const capsOn = ref(false);
const year = new Date().getFullYear();

const DEMO_PWD = '123456';

const demoAccounts = [
  {
    username: 'admin',
    realName: '张明',
    roleName: '系统管理员',
    duty: '总行科技运营部 · 全部菜单与账号、角色权限、审计日志配置',
    scope: 'ALL',
    tone: 'navy'
  },
  {
    username: 'sales_mgr',
    realName: '李华',
    roleName: '销售经理',
    duty: '零售与对公营销部 · 商机指派、管户移交、流失预警检测',
    scope: 'ALL',
    tone: 'gold'
  },
  {
    username: 'rm_wang',
    realName: '王芳',
    roleName: '客户经理',
    duty: '上海分行 · 仅可见本人名下机会、计划、客户与流失预警',
    scope: 'SELF',
    tone: 'jade'
  },
  {
    username: 'rm_chen',
    realName: '陈浩',
    roleName: '客户经理',
    duty: '北京分行 · 与王芳数据严格隔离，演示越权访问拦截',
    scope: 'SELF',
    tone: 'steel'
  }
];

const lifecycle = [
  { title: '营销机会', desc: '录入 · 指派' },
  { title: '开发计划', desc: '跟进 · 转正' },
  { title: '客户档案', desc: '分层 · 往来' },
  { title: '流失挽留', desc: '预警 · 闭环' }
];

const metrics = [
  { value: '5', unit: '级', label: '银行客群分层' },
  { value: '3', unit: '级', label: '角色权限体系' },
  { value: '100', unit: '%', label: '关键操作审计' }
];

/* ---------------- 等高线 / 走势线 SVG 生成（纯本地计算，零外部资源） ---------------- */
function smoothClosedPath(pts) {
  const n = pts.length;
  let d = `M${pts[0][0].toFixed(1)} ${pts[0][1].toFixed(1)}`;
  for (let i = 0; i < n; i += 1) {
    const p0 = pts[(i - 1 + n) % n];
    const p1 = pts[i];
    const p2 = pts[(i + 1) % n];
    const p3 = pts[(i + 2) % n];
    const c1x = p1[0] + (p2[0] - p0[0]) / 6;
    const c1y = p1[1] + (p2[1] - p0[1]) / 6;
    const c2x = p2[0] - (p3[0] - p1[0]) / 6;
    const c2y = p2[1] - (p3[1] - p1[1]) / 6;
    d += ` C${c1x.toFixed(1)} ${c1y.toFixed(1)} ${c2x.toFixed(1)} ${c2y.toFixed(1)} ${p2[0].toFixed(1)} ${p2[1].toFixed(1)}`;
  }
  return `${d}Z`;
}

function buildContours() {
  const hills = [
    { cx: 640, cy: 210, levels: 13, base: 22, step: 30, seed: 0.4 },
    { cx: 90, cy: 760, levels: 9, base: 30, step: 34, seed: 2.1 }
  ];
  const out = [];
  hills.forEach((h) => {
    for (let k = 0; k < h.levels; k += 1) {
      const r = h.base + k * h.step;
      const pts = [];
      const samples = 48;
      for (let s = 0; s < samples; s += 1) {
        const t = (s / samples) * Math.PI * 2;
        const wobble =
          1 +
          0.11 * Math.sin(3 * t + h.seed + k * 0.32) +
          0.06 * Math.sin(5 * t - h.seed * 1.7 - k * 0.45) +
          0.035 * Math.cos(7 * t + k * 0.8);
        pts.push([h.cx + Math.cos(t) * r * wobble * 1.08, h.cy + Math.sin(t) * r * wobble * 0.86]);
      }
      const major = k % 4 === 0;
      out.push({
        d: smoothClosedPath(pts),
        opacity: Math.max(0.05, (major ? 0.34 : 0.2) - k * 0.012),
        width: major ? 1.1 : 0.7
      });
    }
  });
  return out;
}

function buildTrend() {
  const values = [0.22, 0.28, 0.25, 0.34, 0.31, 0.42, 0.4, 0.5, 0.47, 0.58, 0.63, 0.6, 0.72, 0.78];
  const x0 = 40;
  const x1 = 770;
  const yBase = 860;
  const height = 230;
  const pts = values.map((v, i) => [x0 + ((x1 - x0) * i) / (values.length - 1), yBase - v * height]);
  let line = `M${pts[0][0]} ${pts[0][1].toFixed(1)}`;
  for (let i = 1; i < pts.length; i += 1) {
    const [px, py] = pts[i - 1];
    const [cx, cy] = pts[i];
    const mx = (px + cx) / 2;
    line += ` C${mx.toFixed(1)} ${py.toFixed(1)} ${mx.toFixed(1)} ${cy.toFixed(1)} ${cx.toFixed(1)} ${cy.toFixed(1)}`;
  }
  const area = `${line} L${x1} 900 L${x0} 900 Z`;
  return { line, area, points: pts.filter((_, i) => i % 3 === 1), last: pts[pts.length - 1] };
}

const contours = buildContours();
const trend = buildTrend();

/* ---------------- 交互 ---------------- */
function detectCaps(e) {
  if (typeof e?.getModifierState === 'function') {
    capsOn.value = e.getModifierState('CapsLock');
  }
}

function fill(acc) {
  form.username = acc.username;
  form.password = DEMO_PWD;
  formRef.value?.clearValidate?.();
}

function quickLogin(acc) {
  if (submitting.value) return;
  fill(acc);
  handleLogin();
}

async function handleLogin() {
  if (submitting.value) return;
  submitting.value = true;
  try {
    await auth.login({ username: form.username.trim(), password: form.password });
    message.success(`欢迎回来，${auth.user?.realName || form.username}`);
    router.push('/dashboard');
  } catch {
    // 错误提示已由 request.js 响应拦截器统一弹出，此处仅避免未处理的 Promise 拒绝
  } finally {
    submitting.value = false;
  }
}
</script>

<style scoped>
/* ================= 页面骨架 ================= */
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.12fr) minmax(460px, 0.88fr);
  background: #f4f6f9;
}

/* ================= 左侧品牌叙事 ================= */
.login-hero {
  position: relative;
  overflow: hidden;
  color: #fff;
  background: radial-gradient(120% 90% at 0% 100%, #0d2446 0%, rgba(13, 36, 70, 0) 60%),
    linear-gradient(160deg, #0f2649 0%, #0a1a33 48%, #060e1d 100%);
}
.hero-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.pulse-dot {
  transform-box: fill-box;
  transform-origin: center;
  animation: hero-pulse 2.6s ease-out infinite;
}
@keyframes hero-pulse {
  0% {
    transform: scale(0.5);
    opacity: 0.9;
  }
  100% {
    transform: scale(2.2);
    opacity: 0;
  }
}
.hero-content {
  position: relative;
  z-index: 1;
  height: 100%;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 44px 56px 32px;
}
.hero-brand {
  display: flex;
  align-items: center;
  gap: 14px;
}
.hero-brand-name {
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.08em;
  color: #f6f1e4;
}
.hero-brand-en {
  margin-top: 3px;
  font-size: 10px;
  letter-spacing: 0.2em;
  color: rgba(217, 192, 143, 0.7);
}

.hero-main {
  margin: auto 0;
  padding: 48px 0;
  max-width: 600px;
}
.hero-eyebrow {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  letter-spacing: 0.24em;
  color: #d9c08f;
}
.eyebrow-line {
  width: 32px;
  height: 1px;
  background: linear-gradient(90deg, rgba(217, 192, 143, 0), #d9c08f);
}
.hero-title {
  margin: 20px 0 18px;
  font-size: 40px;
  line-height: 1.32;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: #fbfaf6;
}
.gold-text {
  background: linear-gradient(100deg, #f4e2b6 0%, #d3b273 55%, #b28d4d 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.hero-desc {
  margin: 0;
  max-width: 520px;
  font-size: 14px;
  line-height: 1.9;
  color: rgba(214, 223, 236, 0.74);
}

/* ---- 生命周期流程 ---- */
.lifecycle {
  position: relative;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  margin: 40px 0 0;
  padding: 0;
  list-style: none;
}
.lifecycle::before {
  content: '';
  position: absolute;
  top: 15px;
  left: 16px;
  right: 12%;
  height: 1px;
  background: linear-gradient(90deg, rgba(217, 192, 143, 0.7), rgba(217, 192, 143, 0.12));
}
.lc-step {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.lc-node {
  width: 32px;
  height: 32px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 8px;
  border-radius: 50%;
  font-family: var(--bank-font-num);
  font-size: 12px;
  font-weight: 600;
  color: #f1dcaa;
  background: #0d2142;
  border: 1px solid rgba(217, 192, 143, 0.55);
  box-shadow: 0 0 0 4px rgba(10, 26, 51, 0.9);
}
.lc-title {
  font-size: 14px;
  font-weight: 600;
  color: #f4f6fa;
}
.lc-desc {
  font-size: 12px;
  color: rgba(214, 223, 236, 0.55);
}

/* ---- 指标 ---- */
.hero-metrics {
  display: flex;
  gap: 0;
  margin-top: 40px;
  padding-top: 24px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}
.metric {
  flex: 1;
  padding-right: 20px;
}
.metric + .metric {
  padding-left: 24px;
  border-left: 1px solid rgba(255, 255, 255, 0.08);
}
.metric-value {
  font-size: 30px;
  font-weight: 600;
  line-height: 1.1;
  color: #fff;
}
.metric-value small {
  margin-left: 3px;
  font-size: 13px;
  font-weight: 500;
  color: #d9c08f;
}
.metric-label {
  margin-top: 6px;
  font-size: 12px;
  color: rgba(214, 223, 236, 0.58);
  letter-spacing: 0.04em;
}

.hero-foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12px;
  color: rgba(214, 223, 236, 0.42);
}
.foot-sep {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: rgba(217, 192, 143, 0.6);
}

/* ================= 右侧登录区 ================= */
.login-side {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 48px;
  background: radial-gradient(80% 60% at 100% 0%, rgba(184, 151, 90, 0.08) 0%, rgba(184, 151, 90, 0) 60%),
    linear-gradient(180deg, #f7f8fa 0%, #eef1f5 100%);
}
.login-card {
  width: 100%;
  max-width: 480px;
  animation: card-in 0.5s var(--bank-ease) both;
}
@keyframes card-in {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 28px;
  font-size: 15px;
  font-weight: 600;
  color: var(--bank-navy);
}
.card-head h2 {
  position: relative;
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  color: var(--bank-text-main);
  letter-spacing: 0.04em;
}
.card-head p {
  margin: 8px 0 28px;
  font-size: 14px;
  color: var(--bank-text-sub);
}

.login-form :deep(.ant-form-item) {
  margin-bottom: 18px;
}
.login-form :deep(.ant-input-affix-wrapper-lg) {
  padding: 9px 14px;
  border-radius: 8px;
  background: #fff;
}
.input-icon {
  margin-right: 4px;
  color: var(--bank-text-weak);
}
.caps-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--bank-warning);
}
.submit-btn {
  height: 46px;
  margin-top: 6px;
  border-radius: 8px;
  font-size: 15px;
  letter-spacing: 0.2em;
}

/* ---- 角色快选 ---- */
.demo-block {
  margin-top: 28px;
}
.demo-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.demo-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--bank-text-main);
}
.demo-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 2px;
  background: var(--bank-gold);
}
.demo-hint {
  font-size: 12px;
  color: var(--bank-text-weak);
}
.demo-hint b {
  color: var(--bank-gold-deep);
  font-weight: 600;
}
.demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.role-card {
  --tone: var(--bank-primary);
  --tone-soft: var(--bank-primary-soft);
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 12px 10px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid var(--bank-border);
  cursor: pointer;
  user-select: none;
  transition: border-color 0.18s var(--bank-ease), box-shadow 0.18s var(--bank-ease), transform 0.18s var(--bank-ease);
}
.role-card::before {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  top: -1px;
  height: 2px;
  border-radius: 0 0 2px 2px;
  background: var(--tone);
  opacity: 0;
  transition: opacity 0.18s var(--bank-ease);
}
.role-card:hover {
  border-color: var(--bank-border-strong);
  box-shadow: 0 6px 18px rgba(11, 31, 58, 0.08);
  transform: translateY(-1px);
}
.role-card:focus-visible {
  outline: 2px solid rgba(29, 62, 115, 0.35);
  outline-offset: 2px;
}
.role-card.is-active {
  border-color: var(--tone);
  box-shadow: 0 0 0 3px var(--tone-soft), 0 6px 18px rgba(11, 31, 58, 0.06);
}
.role-card.is-active::before,
.role-card:hover::before {
  opacity: 1;
}
.rc-top {
  display: flex;
  align-items: center;
  gap: 10px;
}
.rc-avatar {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
  font-size: 14px;
  font-weight: 600;
  color: var(--tone);
  background: var(--tone-soft);
}
.rc-id {
  min-width: 0;
  flex: 1;
}
.rc-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--bank-text-main);
  white-space: nowrap;
}
.rc-role {
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 500;
  line-height: 18px;
  color: var(--tone);
  background: var(--tone-soft);
}
.rc-user {
  margin-top: 1px;
  font-size: 12px;
  color: var(--bank-text-weak);
}
.rc-check {
  font-size: 16px;
  color: var(--tone);
  opacity: 0;
  transform: scale(0.6);
  transition: all 0.2s var(--bank-ease);
}
.role-card.is-active .rc-check {
  opacity: 1;
  transform: none;
}
.rc-duty {
  font-size: 12px;
  line-height: 1.55;
  color: var(--bank-text-sub);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 37px;
}
.rc-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding-top: 8px;
  border-top: 1px dashed var(--bank-divider);
}
.rc-scope {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  font-weight: 500;
}
.rc-scope.is-all {
  color: var(--bank-primary);
}
.rc-scope.is-self {
  color: var(--bank-gold-deep);
}
.rc-go {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border: none;
  border-radius: 4px;
  background: transparent;
  font: inherit;
  font-size: 11px;
  color: var(--bank-text-weak);
  cursor: pointer;
  transition: all 0.16s var(--bank-ease);
}
.role-card:hover .rc-go,
.role-card.is-active .rc-go {
  color: #fff;
  background: var(--tone);
}
.rc-go:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.tone-navy {
  --tone: #1d3e73;
  --tone-soft: #eaf0f8;
}
.tone-gold {
  --tone: #9a7a3f;
  --tone-soft: #f6efe0;
}
.tone-jade {
  --tone: #1f8a65;
  --tone-soft: #e6f4ed;
}
.tone-steel {
  --tone: #3a6ea5;
  --tone-soft: #e9f0f8;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 24px;
  font-size: 12px;
  color: var(--bank-text-weak);
  text-align: center;
}

/* ================= 响应式 ================= */
@media (max-width: 1280px) {
  .hero-content {
    padding: 40px 40px 28px;
  }
  .hero-title {
    font-size: 34px;
  }
}
@media (max-width: 1080px) {
  .login-page {
    grid-template-columns: minmax(0, 1fr) minmax(440px, 1fr);
  }
  .lifecycle,
  .hero-metrics {
    display: none;
  }
}
@media (max-width: 860px) {
  .login-page {
    grid-template-columns: 1fr;
  }
  .login-hero {
    display: none;
  }
  .mobile-brand {
    display: flex;
  }
  .login-side {
    min-height: 100vh;
    padding: 32px 20px;
  }
}
@media (max-width: 480px) {
  .demo-grid {
    grid-template-columns: 1fr;
  }
}
@media (prefers-reduced-motion: reduce) {
  .pulse-dot,
  .login-card {
    animation: none;
  }
}
</style>
