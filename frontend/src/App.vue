<script setup>
import { NConfigProvider, NDialogProvider, NMessageProvider, zhCN } from 'naive-ui'
import { setLucideProps } from '@lucide/vue'
import DocumentWorkspace from './components/DocumentWorkspace/DocumentWorkspace.vue'

setLucideProps({ strokeWidth: 1.25 })

const theme = {
  common: {
    fontFamily: 'var(--app-font-family)',
    bodyColor: '#fff',
    cardColor: '#fff',
    modalColor: '#fff',
    primaryColor: '#17181a',
    primaryColorHover: '#34363a',
    primaryColorPressed: '#000',
    primaryColorSuppl: '#34363a',
    textColorBase: '#141518',
    borderColor: '#e2e4e8',
    borderRadius: '8px',
    heightMedium: '38px',
  },
}
</script>

<template>
  <n-config-provider :locale="zhCN" :theme-overrides="theme">
    <n-dialog-provider>
      <n-message-provider>
        <Suspense>
          <DocumentWorkspace />
          <template #fallback>
            <div class="loading" role="status">正在验证登录…</div>
          </template>
        </Suspense>
      </n-message-provider>
    </n-dialog-provider>
  </n-config-provider>
</template>

<style scoped>
.loading {
  display: grid;
  place-items: center;
  height: 100vh;
  color: var(--muted);
}
</style>
