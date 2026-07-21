<template>
  <div class="layout">
    <SidebarMenu />
    <main class="layout__main">
      <NavbarHeader
        :title="pageTitle"
        :subtitle="pageSubtitle"
        @refresh="handleRefresh"
      />
      <div class="layout__content">
        <router-view v-slot="{ Component, route }">
          <transition name="page" mode="out-in">
            <component :is="Component" :key="route.fullPath" />
          </transition>
        </router-view>
      </div>
    </main>
  </div>
</template>

<script setup>
import { computed, ref, provide } from 'vue'
import { useRoute } from 'vue-router'
import SidebarMenu from './SidebarMenu.vue'
import NavbarHeader from './NavbarHeader.vue'

const route = useRoute()
const refreshKey = ref(0)

const pageTitle = computed(() => route.meta?.title || 'AI智慧农业家庭助手')
const pageSubtitle = computed(() => route.meta?.subtitle || '')

const handleRefresh = () => {
  refreshKey.value++
  provide('refreshKey', refreshKey.value)
}

provide('refreshKey', refreshKey)
</script>

<style scoped lang="scss">
.layout {
  display: flex;
  min-height: 100vh;
}
.layout__main {
  flex: 1;
  margin-left: var(--agri-sidebar-w);
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.layout__content {
  flex: 1;
  padding: 32px;
  max-width: 1400px;
  width: 100%;
}
</style>
