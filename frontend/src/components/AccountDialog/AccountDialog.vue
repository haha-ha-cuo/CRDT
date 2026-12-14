<script setup>
import { ref, reactive } from 'vue'
import { NModal, NInput, NButton } from 'naive-ui'
import { LogOut } from '@lucide/vue'

const props = defineProps({ user: Object, submit: Function })
const emit = defineEmits(['close', 'logout'])
const mode = ref(props.user.guest ? 'login' : 'profile')
const title = { login: '登录', register: '注册', profile: '个人设置' }
const fields = reactive({
  id: props.user.guest ? '' : props.user.id,
  name: props.user.guest ? '' : props.user.name,
  password: '',
  newPassword: '',
})
const busy = ref(false)
const error = ref('')
function switchMode() {
  mode.value = mode.value === 'login' ? 'register' : 'login'
  error.value = ''
}
async function save() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await props.submit(mode.value, fields)
    emit('close')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <n-modal
    :show="true"
    preset="card"
    class="panel"
    :title="title[mode]"
    @update:show="emit('close')"
  >
    <form class="stack" @submit.prevent="save">
      <n-input
        v-model:value="fields.id"
        :disabled="mode === 'profile'"
        placeholder="账号"
        :input-props="{ autocomplete: 'username', 'aria-label': '账号' }"
        :maxlength="64"
        autofocus
      />
      <n-input
        v-if="mode !== 'login'"
        v-model:value="fields.name"
        placeholder="昵称"
        :maxlength="24"
        :input-props="{ 'aria-label': '昵称' }"
      />
      <n-input
        v-model:value="fields.password"
        type="password"
        show-password-on="click"
        :placeholder="
          mode === 'profile'
            ? '当前密码（修改密码时填写）'
            : mode === 'register'
              ? '密码（至少 8 位）'
              : '密码'
        "
        :input-props="{
          autocomplete: mode === 'register' ? 'new-password' : 'current-password',
          'aria-label': '密码',
        }"
      />
      <n-input
        v-if="mode === 'profile'"
        v-model:value="fields.newPassword"
        type="password"
        show-password-on="click"
        placeholder="新密码（可选）"
        :input-props="{ autocomplete: 'new-password', 'aria-label': '新密码' }"
      />
      <p v-if="error" role="alert" class="danger">{{ error }}</p>
      <n-button block type="primary" attr-type="submit" :loading="busy">{{
        mode === 'profile' ? '保存' : title[mode]
      }}</n-button>
      <div class="row">
        <small class="grow">本机账号 · 仅限此浏览器</small>
        <button v-if="mode === 'profile'" type="button" class="row" @click="emit('logout')">
          <LogOut />退出登录
        </button>
        <button v-else type="button" :disabled="busy" @click="switchMode">
          {{ mode === 'login' ? '注册账号' : '返回登录' }}
        </button>
      </div>
    </form>
  </n-modal>
</template>
