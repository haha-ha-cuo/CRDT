<script setup>
import { NConfigProvider, NMessageProvider, zhCN } from 'naive-ui'
import { setLucideProps } from '@lucide/vue'
import SessionGate from './components/SessionGate/SessionGate.vue'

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
    <n-message-provider>
      <SessionGate />
    </n-message-provider>
  </n-config-provider>
</template>
