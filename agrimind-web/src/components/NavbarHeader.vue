<template>
  <header class="navbar">
    <div class="navbar__left">
      <h1 class="navbar__title">{{ title }}</h1>
      <span v-if="subtitle" class="navbar__subtitle">{{ subtitle }}</span>
    </div>

    <div class="navbar__right">
      <el-tooltip content="刷新当前数据" placement="bottom">
        <button class="icon-btn" @click="$emit('refresh')">
          <RefreshCw :size="18" />
        </button>
      </el-tooltip>

      <el-dropdown trigger="click" @command="handleCmd">
        <div class="user-chip">
          <div class="avatar">
            <img v-if="userStore.avatar" :src="imgUrl(userStore.avatar)" alt="">
            <span v-else>{{ userStore.nickname.charAt(0).toUpperCase() }}</span>
          </div>
          <div class="user-meta">
            <div class="user-name">{{ userStore.nickname }}</div>
            <div class="user-role">农场主</div>
          </div>
          <ChevronDown :size="14" />
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">
              <User :size="14" style="margin-right:6px"/> 个人中心
            </el-dropdown-item>
            <el-dropdown-item divided command="logout">
              <LogOut :size="14" style="margin-right:6px"/> 退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<script setup>
import { RefreshCw, ChevronDown, User, LogOut } from 'lucide-vue-next'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { imgUrl } from '@/utils/format'
import { ElMessageBox } from 'element-plus'

const props = defineProps({
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' }
})
defineEmits(['refresh'])

const router = useRouter()
const userStore = useUserStore()

const handleCmd = async (cmd) => {
  if (cmd === 'profile') {
    router.push('/account/profile')
  } else if (cmd === 'logout') {
    await ElMessageBox.confirm('确定退出当前账号?', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
    userStore.logout()
    router.push('/login')
  }
}
</script>

<style scoped lang="scss">
.navbar {
  height: var(--agri-navbar-h);
  background: rgba(255, 252, 245, 0.85);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--agri-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 32px;
  position: sticky;
  top: 0;
  z-index: 50;
}
.navbar__left {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.navbar__title {
  font-family: var(--agri-font-display);
  font-size: 22px;
  font-weight: 700;
  color: var(--agri-text);
  letter-spacing: -0.01em;
}
.navbar__subtitle {
  font-size: 12px;
  color: var(--agri-text-muted);
}
.navbar__right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.icon-btn {
  background: transparent;
  border: none;
  color: var(--agri-text-soft);
  display: flex;
  align-items: center;
  padding: 8px;
  border-radius: var(--agri-radius-sm);
  transition: all .2s;
  &:hover {
    background: var(--agri-beige-dk);
    color: var(--agri-olive-dk);
  }
}
.user-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 12px 6px 6px;
  border-radius: var(--agri-radius-pill);
  cursor: pointer;
  transition: background .2s;
  &:hover { background: var(--agri-beige-dk); }
}
.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: var(--agri-olive);
  color: var(--agri-cream);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 14px;
  overflow: hidden;
  img { width: 100%; height: 100%; object-fit: cover; }
}
.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--agri-text);
}
.user-role {
  font-size: 11px;
  color: var(--agri-text-muted);
}
</style>
