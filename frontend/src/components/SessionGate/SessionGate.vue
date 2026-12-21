<script setup>
import { defineAsyncComponent } from 'vue'
import { NDialogProvider, NSpin, useMessage } from 'naive-ui'
import { CloudOff, RefreshCw } from '@lucide/vue'
import { useAccount } from '../../storage/accounts.js'
import AccountDialog from '../AccountDialog/AccountDialog.vue'

const hasShareLink = () => new URLSearchParams(location.hash.slice(1)).has('share')
const DocumentWorkspace = defineAsyncComponent(
  () => import('../DocumentWorkspace/DocumentWorkspace.vue'),
)
const { user, shareError, ready, unavailable, checking, check, submit, logout, authenticated } =
  useAccount(useMessage().warning)
</script>

<template>
  <n-dialog-provider v-if="user" :key="user.id">
    <DocumentWorkspace
      :user="user"
      :submit="submit"
      :logout="logout"
      :authenticated="authenticated"
    />
  </n-dialog-provider>
  <main v-else class="gate">
    <div class="access">
      <div class="brand row"><img src="/gridly.svg" width="32" height="32" alt="" />Gridly</div>
      <div v-if="!ready" class="state" role="status"><n-spin />正在验证登录…</div>
      <section v-else-if="unavailable" class="state" role="alert">
        <CloudOff class="offline" />
        <h1>服务暂不可用</h1>
        <p>暂时无法连接服务器。连接恢复后会自动重试。</p>
        <button class="btn dark" :disabled="checking" @click="check">
          <RefreshCw />{{ checking ? '正在连接…' : '重新连接' }}
        </button>
      </section>
      <template v-else>
        <p v-if="shareError" role="alert" class="hint">{{ shareError }}</p>
        <p v-else-if="hasShareLink()" class="hint">此链接需要登录，登录后将打开文档</p>
        <AccountDialog :submit="submit" />
      </template>
    </div>
  </main>
</template>

<style scoped>
.gate {
  min-height: 100vh;
  background: #f8f9fa;
  display: grid;
  place-items: center;
  padding: 32px 20px;
}
.access {
  width: min(400px, 100%);
}
.brand {
  justify-content: center;
  margin-bottom: 26px;
  font:
    750 27px Arial,
    sans-serif;
  letter-spacing: -1.2px;
}
.hint {
  text-align: center;
  margin-bottom: 16px;
  color: var(--muted);
}
.state {
  display: grid;
  justify-items: center;
  text-align: center;
  gap: 12px;
  padding: 36px 24px;
  border: 1px solid var(--line);
  background: white;
  border-radius: 16px;
  box-shadow: 0 10px 32px #18191c08;
  color: var(--muted);
}
.offline {
  width: 32px;
  height: 32px;
}
h1 {
  color: var(--ink);
  font-size: 20px;
}
.btn {
  margin-top: 10px;
}
</style>
