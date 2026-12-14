<script setup>
import { ref, reactive } from 'vue'
import { NCard, NModal, NInput, NButton, useMessage } from 'naive-ui'
import { LogOut } from '@lucide/vue'

const props = defineProps({ user: Object, submit: Function, logout: Function })
const emit = defineEmits(['close'])
const message = useMessage()
const mode = ref(props.user ? 'profile' : 'login')
const title = { login: '登录', register: '注册', profile: '个人设置', password: '修改密码' }
const fields = reactive({
  id: props.user?.account || '',
  name: props.user?.name || '',
  password: '',
  newPassword: '',
})
const busy = ref(false)
const error = ref('')
function switchMode(next) {
  mode.value = next
  fields.password = ''
  fields.newPassword = ''
  error.value = ''
}
async function save(action) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    if (action === 'logout') {
      await props.logout()
      return
    }
    const result = await props.submit(action, fields)
    if (action === 'register') {
      fields.id = result.account
      switchMode('login')
      message.success('注册成功，请登录')
      return
    }
    if (action === 'password') message.success('密码已修改，请重新登录')
    if (action === 'login') message.success('登录成功')
    if (action === 'profile') message.success('昵称已保存')
    emit('close')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <component
    :is="user ? NModal : NCard"
    v-bind="
      user
        ? { show: true, preset: 'card', closable: !busy, maskClosable: !busy, closeOnEsc: !busy }
        : {}
    "
    class="panel"
    :title="title[mode]"
    @update:show="emit('close')"
  >
    <form class="stack" @submit.prevent="save(mode)">
      <n-input
        v-model:value="fields.id"
        :disabled="busy || !!user"
        placeholder="账号"
        :input-props="{ autocomplete: 'username', 'aria-label': '账号' }"
        :maxlength="64"
        autofocus
      />
      <n-input
        v-if="mode === 'register' || mode === 'profile'"
        v-model:value="fields.name"
        :disabled="busy"
        :placeholder="mode === 'register' ? '昵称（可选）' : '昵称'"
        :maxlength="64"
        :input-props="{ 'aria-label': '昵称' }"
      />
      <n-input
        v-if="mode !== 'profile'"
        v-model:value="fields.password"
        :disabled="busy"
        type="password"
        show-password-on="click"
        :placeholder="
          mode === 'password' ? '当前密码' : mode === 'register' ? '密码（8–256 位）' : '密码'
        "
        :input-props="{
          autocomplete: mode === 'register' ? 'new-password' : 'current-password',
          'aria-label': '密码',
        }"
      />
      <n-input
        v-if="mode === 'password'"
        v-model:value="fields.newPassword"
        :disabled="busy"
        type="password"
        show-password-on="click"
        placeholder="新密码（8–256 位）"
        :input-props="{ autocomplete: 'new-password', 'aria-label': '新密码' }"
      />
      <p v-if="error" role="alert" class="danger">{{ error }}</p>
      <n-button block type="primary" attr-type="submit" :loading="busy">{{
        mode === 'profile' ? '保存' : title[mode]
      }}</n-button>
      <div class="row">
        <template v-if="!user">
          <small class="grow">{{ mode === 'login' ? '还没有账号？' : '已有账号？' }}</small>
          <button
            type="button"
            :disabled="busy"
            @click="switchMode(mode === 'login' ? 'register' : 'login')"
          >
            {{ mode === 'login' ? '注册账号' : '返回登录' }}
          </button>
        </template>
        <template v-else-if="mode === 'profile'">
          <button type="button" :disabled="busy" @click="switchMode('password')">修改密码</button>
          <span class="grow"></span>
          <button type="button" class="row" :disabled="busy" @click="save('logout')">
            <LogOut />退出登录
          </button>
        </template>
        <template v-else>
          <small class="grow">修改后所有设备都需重新登录</small>
          <button type="button" :disabled="busy" @click="switchMode('profile')">返回设置</button>
        </template>
      </div>
    </form>
  </component>
</template>

<style scoped>
.panel.n-card {
  max-width: 100%;
}
</style>
