<script setup>
import { computed } from 'vue'
import { NModal, NInput, useMessage } from 'naive-ui'
import { Copy } from '@lucide/vue'
const props = defineProps({ doc: Object })
const emit = defineEmits(['close'])
const message = useMessage()
const url = computed(() => {
  const link = new URL(location.pathname, location.origin)
  link.searchParams.set('doc', props.doc.id)
  return link.href
})
async function copy() {
  try {
    await navigator.clipboard.writeText(url.value)
    message.success('链接已复制')
  } catch {
    message.error('请手动复制链接')
  }
}
</script>
<template>
  <n-modal :show="true" class="panel" preset="card" title="文档地址" @update:show="emit('close')">
    <div class="stack">
      <div class="row">
        <n-input readonly class="grow" :value="url" @focus="$event.target.select()" />
        <button class="btn" @click="copy"><Copy />复制链接</button>
      </div>
      <small>仅已获授权的账号可打开。表格内容需在同一工作区查看。</small>
    </div>
  </n-modal>
</template>
