<template>
  <div class="time-divider">
    <span class="time-divider__text">{{ text }}</span>
  </div>
</template>

<script setup>
defineProps({
  text: { type: String, required: true }
})
</script>

<style scoped lang="scss">
.time-divider {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 8px 0;
  pointer-events: none;

  &__text {
    background: rgba(58, 46, 31, 0.06);
    color: var(--agri-stone);
    font-size: 11px;
    line-height: 1;
    padding: 4px 10px;
    border-radius: var(--agri-radius-pill);
    letter-spacing: 0.2px;
  }
}
</style>
