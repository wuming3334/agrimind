<template>
  <div class="sidebar">
    <div class="sidebar__brand">
      <span class="brand-mark">
        <svg viewBox="0 0 32 32" width="32" height="32">
          <path d="M16 4 C 10 8, 8 14, 16 28 C 24 14, 22 8, 16 4 Z" fill="#6B7A4F"/>
          <path d="M16 10 L 16 26" stroke="#F5EFE0" stroke-width="1.5"/>
          <path d="M16 16 L 12 14 M 16 18 L 20 16" stroke="#F5EFE0" stroke-width="1.2"/>
        </svg>
      </span>
      <div class="brand-text">
        <div class="brand-name">AI智慧农业家庭助手</div>
        <div class="brand-tag">智慧农事助手</div>
      </div>
    </div>

    <nav class="sidebar__nav">
      <template v-for="group in menu" :key="group.key">
        <!-- 单页项(无 children,如管理后台) -->
        <router-link
          v-if="!group.children || group.children.length === 0"
          :to="group.path"
          class="nav-item nav-item--single"
          active-class="nav-item--active"
        >
          <component :is="group.icon" :size="18" :stroke-width="1.8" />
          <span>{{ group.label }}</span>
        </router-link>

        <!-- 分组(可折叠) -->
        <div v-else class="nav-group" :class="{ 'nav-group--open': openKeys.includes(group.key) }">
          <button
            class="nav-item nav-item--group"
            :class="{ 'nav-item--in-active': activeGroupKey === group.key }"
            @click="toggleGroup(group.key)"
          >
            <component :is="group.icon" :size="18" :stroke-width="1.8" />
            <span>{{ group.label }}</span>
            <ChevronDown :size="16" class="nav-arrow" />
          </button>
          <div class="nav-children">
            <div class="nav-children-inner">
              <router-link
                v-for="child in group.children"
                :key="child.path"
                :to="child.path"
                class="nav-child"
                active-class="nav-child--active"
              >
                <span class="nav-dot" />
                <span>{{ child.label }}</span>
              </router-link>
            </div>
          </div>
        </div>
      </template>
    </nav>

    <div class="sidebar__foot">
      <div v-if="isSuperAdmin" class="admin-badge">
        <Crown :size="14" />
        <span>超级管理员</span>
      </div>
      <div class="foot-card">
        <Sprout :size="20" />
        <div>
          <div class="foot-title">今天种下去</div>
          <div class="foot-sub">让每一寸土地有迹可循</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  Sprout, Wheat, MessageCircle, User, ShieldCheck, Crown,
  ChevronDown
} from 'lucide-vue-next'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const userStore = useUserStore()
const isSuperAdmin = computed(() => userStore.isSuperAdmin)

// 分组菜单定义
const baseMenu = [
  {
    key: 'home', label: '工作台', icon: Sprout,
    children: [
      { path: '/home/dashboard', label: '今日长势' }
    ]
  },
  {
    key: 'farm', label: '农场管理', icon: Wheat,
    children: [
      { path: '/farm/list',    label: '我的农场' },
      { path: '/farm/records', label: '种植记录' }
    ]
  },
  {
    key: 'ai', label: '智能助手', icon: MessageCircle,
    children: [
      { path: '/ai/chat',       label: 'AI 农事问答' },
      { path: '/ai/statistics', label: '数据看板' }
    ]
  },
  {
    key: 'account', label: '账户中心', icon: User,
    children: [
      { path: '/account/profile', label: '个人中心' }
    ]
  }
]

// 超级管理员追加"管理后台"(单页,无子项)
const menu = computed(() =>
  isSuperAdmin.value
    ? [...baseMenu, { key: 'admin', label: '管理后台', icon: ShieldCheck, path: '/admin', children: [] }]
    : baseMenu
)

// 根据当前路由自动定位所属分组
const activeGroupKey = computed(() => route.meta?.parent || '')

// 默认展开"当前所在分组"+ 工作台
const openKeys = ref([activeGroupKey.value || 'home'])

// 路由变化时,自动展开所属分组(若被折叠)
watch(activeGroupKey, (key) => {
  if (key && !openKeys.value.includes(key)) {
    openKeys.value.push(key)
  }
}, { immediate: true })

const toggleGroup = (key) => {
  if (openKeys.value.includes(key)) {
    openKeys.value = openKeys.value.filter(k => k !== key)
  } else {
    openKeys.value.push(key)
  }
}
</script>

<style scoped lang="scss">
.sidebar {
  width: var(--agri-sidebar-w);
  height: 100vh;
  background: var(--agri-olive-dk);
  color: var(--agri-beige);
  display: flex;
  flex-direction: column;
  position: fixed;
  left: 0;
  top: 0;
  z-index: 100;
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 24px 20px 28px;
  border-bottom: 1px solid rgba(245, 239, 224, 0.1);
}
.brand-mark { display: flex; align-items: center; justify-content: center; }
.brand-name {
  font-family: var(--agri-font-display);
  font-size: 22px;
  font-weight: 700;
  color: var(--agri-cream);
  letter-spacing: 0.01em;
}
.brand-tag {
  font-size: 11px;
  color: rgba(245, 239, 224, 0.55);
  letter-spacing: 0.15em;
  text-transform: uppercase;
}

.sidebar__nav {
  flex: 1;
  padding: 16px 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  overflow-y: auto;
}

/* 通用菜单项 */
.nav-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px 14px;
  border-radius: var(--agri-radius-sm);
  color: rgba(245, 239, 224, 0.7);
  font-size: 14px;
  font-weight: 500;
  background: transparent;
  border: none;
  cursor: pointer;
  transition: all .2s;
  font-family: inherit;
  &:hover {
    color: var(--agri-cream);
    background: rgba(245, 239, 224, 0.06);
  }
  &--single.router-link-active,
  &--single.nav-item--active {
    color: var(--agri-olive-dk) !important;
    background: var(--agri-beige);
    box-shadow: 0 4px 12px rgba(0,0,0,0.15);
  }
  /* 当前分组高亮(非选中态) */
  &--in-active {
    color: var(--agri-cream);
    background: rgba(245, 239, 224, 0.08);
  }
}

/* 分组箭头 */
.nav-arrow {
  margin-left: auto;
  transition: transform .25s ease;
}
.nav-group--open .nav-arrow {
  transform: rotate(180deg);
}

/* 子菜单容器:用 grid 行高过渡实现展开动画 */
.nav-children {
  display: grid;
  grid-template-rows: 0fr;
  transition: grid-template-rows .25s ease;
}
.nav-group--open > .nav-children {
  grid-template-rows: 1fr;
}
/* inner wrapper 承担溢出隐藏,避免 grid items 的 min-height:auto 撑开行高 */
.nav-children-inner {
  overflow: hidden;
  min-height: 0;
  padding-left: 14px;
}
.nav-child {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px 9px 28px;
  margin-top: 2px;
  border-radius: var(--agri-radius-sm);
  color: rgba(245, 239, 224, 0.6);
  font-size: 13px;
  font-weight: 500;
  position: relative;
  transition: all .2s;
  &:hover {
    color: var(--agri-cream);
    background: rgba(245, 239, 224, 0.05);
  }
  &--active {
    color: var(--agri-cream) !important;
    background: rgba(245, 239, 224, 0.12);
    .nav-dot {
      background: var(--agri-clay);
      box-shadow: 0 0 0 3px rgba(184, 85, 61, 0.18);
    }
  }
}
.nav-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: rgba(245, 239, 224, 0.35);
  flex-shrink: 0;
  transition: all .2s;
}

.sidebar__foot { padding: 16px 12px 20px; }
.admin-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  margin-bottom: 12px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--agri-clay);
  background: rgba(184, 85, 61, 0.15);
  border-radius: var(--agri-radius-pill);
}
.foot-card {
  background: rgba(245, 239, 224, 0.08);
  border-radius: var(--agri-radius-sm);
  padding: 12px 14px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--agri-beige);
}
.foot-title { font-size: 13px; font-weight: 600; color: var(--agri-cream); }
.foot-sub { font-size: 11px; color: rgba(245, 239, 224, 0.5); margin-top: 2px; }
</style>
