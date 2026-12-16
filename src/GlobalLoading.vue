<template>
  <Teleport to="body">
    <div v-show="loadingState.visible" class="global-loading" role="status" aria-live="polite">
      <div class="gl-spinner" aria-hidden="true">
        <i></i>
        <span>{{ loadingState.text }}</span>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import {loadingState} from './useGlobalLoading'
</script>

<style scoped>
.global-loading {
  position: fixed;
  inset: 0;
  z-index: 3000;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg-color);
  background: color-mix(in srgb, var(--bg-color) 90%, transparent);
  animation: gl-fade .18s ease;
}

.gl-spinner {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  border-radius: var(--radius);
  background: color-mix(in srgb, var(--panel-bg) 88%, transparent);
  box-shadow: var(--shadow-panel);
}

.gl-spinner i {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 2px solid var(--border-soft);
  border-top-color: var(--brand-color);
  animation: gl-spin .7s linear infinite;
}

.gl-spinner span {
  font-size: 12px;
  font-weight: 500;
  letter-spacing: .04em;
  color: var(--text-sub);
  white-space: nowrap;
}

@keyframes gl-fade {
  from { opacity: 0; }
  to   { opacity: 1; }
}

@keyframes gl-spin {
  from { transform: rotate(0deg); }
  to   { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .global-loading { animation: none; }
  .gl-spinner i { animation: none; border-top-color: var(--border-color); }
}
</style>
