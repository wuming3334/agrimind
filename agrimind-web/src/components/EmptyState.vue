<template>
  <div class="empty-state" :class="{ 'empty-state--lg': size === 'lg' }">
    <div class="empty-icon">
      <slot name="icon">
        <component :is="iconComp" v-if="iconComp" :size="size === 'lg' ? 48 : 32" :stroke-width="1.4" />
      </slot>
    </div>
    <h3 class="empty-title">{{ title }}</h3>
    <p v-if="desc" class="empty-desc">{{ desc }}</p>
    <div v-if="$slots.default" class="empty-action">
      <slot />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Sprout } from 'lucide-vue-next'

const props = defineProps({
  icon: { type: [Object, Function], default: null },
  title: { type: String, required: true },
  desc: { type: String, default: '' },
  size: { type: String, default: 'md' } // md | lg
})

const iconComp = computed(() => props.icon || Sprout)
</script>

<style scoped lang="scss">
.empty-state {
  text-align: center;
  padding: 48px 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;

  &--lg { padding: 80px 24px; }
}
.empty-icon {
  width: 88px;
  height: 88px;
  border-radius: 50%;
  background: var(--agri-beige-dk);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--agri-olive);
  margin-bottom: 8px;
}
.empty-title {
  font-family: var(--agri-font-display);
  font-size: 20px;
  color: var(--agri-text);
  margin: 0;
}
.empty-desc {
  color: var(--agri-text-muted);
  font-size: 14px;
  max-width: 360px;
  line-height: 1.6;
}
.empty-action {
  margin-top: 12px;
}
</style>
