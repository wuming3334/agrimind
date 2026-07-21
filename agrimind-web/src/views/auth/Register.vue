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
        <span class="agri-eyebrow">注册账号</span>
        <h1 class="form-title">开始你的农事记录</h1>
        <p class="form-sub">注册后即可管理农场、记录作物、向 AI 提问</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        size="large"
      >
        <div class="avatar-upload">
          <div v-if="form.avatar" class="avatar-preview">
            <img :src="form.avatar" alt="头像预览" />
            <div class="avatar-mask">
              <button type="button" @click="form.avatar = ''">移除</button>
            </div>
          </div>
          <el-upload
            v-else
            class="avatar-uploader"
            :show-file-list="false"
            :before-upload="beforeAvatarUpload"
            :http-request="handleAvatarUpload"
            accept="image/*"
          >
            <div class="avatar-uploader-placeholder">
              <Camera :size="20" />
              <span>上传头像</span>
            </div>
          </el-upload>
        </div>

        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名(3~50字符)" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="nickname">
          <el-input v-model="form.nickname" placeholder="昵称(可选)" :prefix-icon="UserCircle" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码(6~50字符)"
            show-password
            :prefix-icon="Lock"
          />
        </el-form-item>
        <el-form-item prop="confirm">
          <el-input
            v-model="form.confirm"
            type="password"
            placeholder="确认密码"
            show-password
            :prefix-icon="Lock"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="submit-btn"
          :loading="loading"
          @click="handleSubmit"
        >创建账号</el-button>
      </el-form>

      <div class="form-foot">
        已有账号?
        <router-link to="/login">直接登录</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { User, UserCircle, Lock, Camera } from 'lucide-vue-next'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import { uploadImage } from '@/api/upload'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirm: '',
  avatar: ''
})

const beforeAvatarUpload = (file) => {
  const isImg = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)
  if (!isImg) {
    ElMessage.error('头像仅支持 JPG/PNG/WebP/GIF 格式')
    return false
  }
  const lt5M = file.size / 1024 / 1024 < 5
  if (!lt5M) {
    ElMessage.error('头像大小不能超过 5MB')
    return false
  }
  return true
}

const handleAvatarUpload = async (option) => {
  try {
    const { data } = await uploadImage(option.file)
    form.avatar = data.url
    ElMessage.success('头像已上传')
  } catch (e) {
    ElMessage.error('头像上传失败,请重试')
  }
}

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名 3~50 字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码 6~50 字符', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ]
}

const handleSubmit = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.register({
        username: form.username,
        password: form.password,
        nickname: form.nickname || undefined,
        avatar: form.avatar || undefined
      })
      ElMessage.success('注册成功,请登录')
      router.push('/login')
    } catch (e) {
      // 拦截器已处理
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
}
.brand-tag {
  font-size: 11px;
  color: var(--agri-text-muted);
  letter-spacing: 0.15em;
  text-transform: uppercase;
}
.form-head { margin-bottom: 28px; }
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
.avatar-upload {
  display: flex;
  justify-content: center;
  margin-bottom: 20px;
}
.avatar-preview,
.avatar-uploader {
  width: 88px;
  height: 88px;
  border-radius: 50%;
  overflow: hidden;
}
.avatar-preview {
  position: relative;
  border: 1px solid var(--agri-border);
  background: var(--agri-beige);
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    display: block;
  }
  .avatar-mask {
    position: absolute;
    inset: 0;
    background: rgba(0, 0, 0, 0.45);
    display: flex;
    align-items: center;
    justify-content: center;
    opacity: 0;
    transition: opacity .2s;
  }
  &:hover .avatar-mask { opacity: 1; }
  .avatar-mask button {
    background: rgba(255, 255, 255, 0.95);
    border: none;
    padding: 4px 12px;
    border-radius: 4px;
    cursor: pointer;
    font-size: 12px;
    color: var(--agri-text);
    &:hover { background: #fff; }
  }
}
.avatar-uploader {
  border: 1px dashed var(--agri-border);
  background: var(--agri-beige);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: border-color .2s;
  &:hover { border-color: var(--agri-olive-dk); }
  :deep(.el-upload) {
    width: 100%;
    height: 100%;
  }
}
.avatar-uploader-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: var(--agri-text-muted);
  font-size: 12px;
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
</style>
