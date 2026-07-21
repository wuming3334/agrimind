<template>
  <div class="auth">
    <div class="auth__bg">
      <div class="bg-pattern"></div>
    </div>

    <div class="auth__panel agri-fade-in">
      <div class="brand">
        <svg viewBox="0 0 32 32" width="42" height="42">
          <path d="M16 4 C 10 8, 8 14, 16 28 C 24 14, 22 8, 16 4 Z" fill="#6B7A4F"/>
          <path d="M16 10 L 16 26" stroke="#F5EFE0" stroke-width="1.5"/>
          <path d="M16 16 L 12 14 M 16 18 L 20 16" stroke="#F5EFE0" stroke-width="1.2"/>
        </svg>
        <div class="brand-text">
          <div class="brand-name">AI智慧农业家庭助手</div>
          <div class="brand-tag">智慧农事助手</div>
        </div>
      </div>

      <div class="form-head">
        <span class="agri-eyebrow">用户登录</span>
        <h1 class="form-title">回到你的农场</h1>
        <p class="form-sub">输入账号,继续打理你的作物与记录</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        size="large"
        @submit.prevent="handleSubmit"
      >
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="用户名"
            :prefix-icon="User"
          />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            show-password
            :prefix-icon="Lock"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="submit-btn"
          :loading="loading"
          @click="handleSubmit"
        >登 录</el-button>
      </el-form>

      <div class="form-foot">
        还没账号?
        <router-link to="/register">立即注册</router-link>
      </div>

      <div class="hint-card">
        <Info :size="14" />
        <span>超级管理员 admin / admin123</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { User, Lock, Info } from 'lucide-vue-next'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名 3~50 字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码 6~50 字符', trigger: 'blur' }
  ]
}

onMounted(() => {
  if (route.query.expired === '1') {
    ElMessage.warning('登录已过期,请重新登录')
  }
})

const handleSubmit = async () => {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.login({ ...form })
      ElMessage.success('登录成功,欢迎回来!')
      const redirect = route.query.redirect || '/home/dashboard'
      router.push(redirect)
    } catch (e) {
      // 拦截器已处理错误
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped lang="scss">
.auth {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  padding: 24px;
  overflow: hidden;
}
.auth__bg {
  position: absolute;
  inset: 0;
  z-index: 0;
  background:
    radial-gradient(circle at 25% 30%, rgba(143, 166, 112, 0.18) 0%, transparent 50%),
    radial-gradient(circle at 75% 70%, rgba(184, 85, 61, 0.10) 0%, transparent 50%),
    var(--agri-beige);
}
.bg-pattern {
  position: absolute;
  inset: 0;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='80' height='80' viewBox='0 0 80 80'%3E%3Cg fill='%234a5634' fill-opacity='0.04'%3E%3Cpath d='M40 40c0-11.046-8.954-20-20-20s-20 8.954-20 20 8.954 20 20 20 20-8.954 20-20zm0 0c0-11.046 8.954-20 20-20s20 8.954 20 20-8.954 20-20 20-20-8.954-20-20z'/%3E%3C/g%3E%3C/svg%3E");
  opacity: 0.5;
}
.auth__panel {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 440px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-lg);
  padding: 48px 40px;
  box-shadow: var(--agri-shadow-lg);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 36px;
}
.brand-name {
  font-family: var(--agri-font-display);
  font-size: 24px;
  font-weight: 700;
  color: var(--agri-text);
  letter-spacing: -0.01em;
}
.brand-tag {
  font-size: 11px;
  color: var(--agri-text-muted);
  letter-spacing: 0.15em;
  text-transform: uppercase;
}
.form-head {
  margin-bottom: 28px;
}
.form-title {
  font-family: var(--agri-font-display);
  font-size: 30px;
  font-weight: 700;
  color: var(--agri-text);
  letter-spacing: -0.02em;
  margin-bottom: 6px;
}
.form-sub {
  color: var(--agri-text-muted);
  font-size: 14px;
}
.submit-btn {
  width: 100%;
  height: 46px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.1em;
  margin-top: 8px;
}
.form-foot {
  text-align: center;
  margin-top: 20px;
  font-size: 13px;
  color: var(--agri-text-muted);
  a {
    color: var(--agri-olive);
    font-weight: 500;
    &:hover { color: var(--agri-clay); }
  }
}
.hint-card {
  margin-top: 24px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  background: var(--agri-beige);
  border-radius: var(--agri-radius-sm);
  font-size: 12px;
  color: var(--agri-text-soft);
}
</style>
