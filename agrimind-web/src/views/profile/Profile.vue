<template>
  <div class="profile-page">
    <div class="page-head">
      <span class="agri-eyebrow">个人中心</span>
      <h1 class="agri-page-title">账户设置</h1>
      <p class="agri-page-subtitle">维护你的个人资料与登录密码</p>
    </div>

    <div class="profile-grid">
      <!-- 头像与基本信息 -->
      <div class="card profile-card agri-stagger">
        <h3 class="card-title">头像与昵称</h3>
        <div class="avatar-row">
          <div class="avatar-big">
            <img v-if="form.avatar" :src="imgUrl(form.avatar)" alt="">
            <span v-else>{{ (form.nickname || userStore.username || '?').charAt(0).toUpperCase() }}</span>
          </div>
          <div class="avatar-ops">
            <ImageUpload v-model="form.avatar" :limit="1" />
            <span class="avatar-hint">支持 jpg/png, ≤5MB</span>
          </div>
        </div>

        <el-form ref="formRef" :model="form" label-position="top" class="profile-form">
          <el-form-item label="用户名">
            <el-input :value="userStore.username" disabled>
              <template #prefix><User :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="form.nickname" placeholder="昵称">
              <template #prefix><UserCircle :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="form.phone" placeholder="11 位手机号">
              <template #prefix><Phone :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSaveProfile">保存修改</el-button>
        </el-form>
      </div>

      <!-- 修改密码 -->
      <div class="card password-card agri-stagger">
        <h3 class="card-title">修改密码</h3>
        <p class="card-desc">建议每 3 个月更换一次密码,提升账号安全</p>

        <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-position="top">
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="pwdForm.oldPassword" type="password" show-password>
              <template #prefix><Lock :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="pwdForm.newPassword" type="password" show-password>
              <template #prefix><Lock :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirm">
            <el-input v-model="pwdForm.confirm" type="password" show-password>
              <template #prefix><Lock :size="14" /></template>
            </el-input>
          </el-form-item>
          <el-button type="primary" :loading="changingPwd" @click="handleChangePwd">修改密码</el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { User, UserCircle, Phone, Lock } from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { changePassword } from '@/api/auth'
import { imgUrl } from '@/utils/format'
import ImageUpload from '@/components/ImageUpload.vue'

const userStore = useUserStore()

const form = reactive({
  nickname: '',
  phone: '',
  avatar: ''
})

const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirm: ''
})

const formRef = ref(null)
const pwdFormRef = ref(null)
const saving = ref(false)
const changingPwd = ref(false)

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码 6~50 字符', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

onMounted(async () => {
  try {
    await userStore.fetchMe()
  } catch (e) {}
  form.nickname = userStore.user?.nickname || ''
  form.phone = userStore.user?.phone || ''
  form.avatar = userStore.user?.avatar || ''
})

const handleSaveProfile = async () => {
  saving.value = true
  try {
    await userStore.updateProfile({
      nickname: form.nickname,
      phone: form.phone,
      avatar: form.avatar
    })
    ElMessage.success('资料已更新')
  } catch (e) {
    // 已处理
  } finally {
    saving.value = false
  }
}

const handleChangePwd = () => {
  pwdFormRef.value.validate(async (valid) => {
    if (!valid) return
    changingPwd.value = true
    try {
      await changePassword({
        oldPassword: pwdForm.oldPassword,
        newPassword: pwdForm.newPassword
      })
      ElMessage.success('密码已修改,下次登录请使用新密码')
      pwdForm.oldPassword = ''
      pwdForm.newPassword = ''
      pwdForm.confirm = ''
    } catch (e) {
      // 已处理
    } finally {
      changingPwd.value = false
    }
  })
}
</script>

<style scoped lang="scss">
.profile-page { padding-bottom: 32px; }
.page-head { margin-bottom: 32px; }
.profile-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
}
@media (max-width: 920px) {
  .profile-grid { grid-template-columns: 1fr; }
}
.card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 28px;
  box-shadow: var(--agri-shadow-sm);
}
.card-title {
  font-family: var(--agri-font-display);
  font-size: 20px;
  font-weight: 700;
  margin-bottom: 4px;
}
.card-desc {
  color: var(--agri-text-muted);
  font-size: 13px;
  margin-bottom: 20px;
}
.avatar-row {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 16px 0 24px;
  margin-bottom: 16px;
  border-bottom: 1px dashed var(--agri-border);
}
.avatar-big {
  width: 88px;
  height: 88px;
  border-radius: 50%;
  background: var(--agri-olive);
  color: var(--agri-cream);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36px;
  font-weight: 700;
  font-family: var(--agri-font-display);
  overflow: hidden;
  flex-shrink: 0;
  img { width: 100%; height: 100%; object-fit: cover; }
}
.avatar-ops {
  flex: 1;
  min-width: 0;
}
.avatar-hint {
  display: block;
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-top: 8px;
}
.profile-form {
  margin-top: 8px;
}
</style>
