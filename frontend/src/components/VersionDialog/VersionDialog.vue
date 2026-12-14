<script setup>
import { ref } from 'vue'
import { NModal, NInput, NButton, useDialog } from 'naive-ui'
import { RotateCcw, History } from '@lucide/vue'
const props = defineProps({ doc: Object })
const emit = defineEmits(['close', 'save', 'restore'])
const title = ref('')
const dialog = useDialog()
function save() {
  emit('save', title.value.trim() || `版本 ${props.doc.versions.length + 1}`)
  title.value = ''
}
function restore(version) {
  dialog.create({
    title: '恢复版本',
    content: `恢复至「${version.name}」？当前内容会自动备份。`,
    positiveText: '恢复',
    negativeText: '取消',
    onPositiveClick: () => emit('restore', version),
  })
}
</script>
<template>
  <n-modal :show="true" preset="card" class="panel" title="版本历史" @update:show="emit('close')">
    <div class="stack">
      <form v-if="doc.role !== 'view'" class="row" @submit.prevent="save">
        <n-input v-model:value="title" class="grow" :maxlength="60" placeholder="版本名称" />
        <n-button attr-type="submit" type="primary">保存版本</n-button>
      </form>
      <p v-if="!doc.versions.length" class="muted">暂无历史版本</p>
      <div v-for="version in doc.versions" :key="version.id" class="row">
        <History />
        <details class="grow">
          <summary>
            <span>{{ version.name }}</span>
            <small class="truncate"
              >{{ version.author }} · {{ new Date(version.time).toLocaleString() }}</small
            >
          </summary>
          <div class="preview">
            <p v-if="!version.cells.length">空白表格</p>
            <div v-for="[key, value] in version.cells" :key="key" class="row">
              <b>{{ key }}</b><span>{{ value }}</span>
            </div>
          </div>
        </details>
        <button
          v-if="doc.role === 'owner'"
          class="icon-btn"
          aria-label="恢复版本"
          title="恢复版本"
          @click="restore(version)"
        >
          <RotateCcw />
        </button>
      </div>
    </div>
  </n-modal>
</template>
<style scoped>
summary {
  cursor: pointer;
  font-weight: 550;
  overflow-wrap: anywhere;
}
summary small {
  display: block;
  font-weight: 400;
}
.preview {
  overflow: auto;
  max-height: 180px;
  background: var(--soft);
  padding: 8px;
}
.preview span {
  overflow-wrap: anywhere;
}
.preview b {
  min-width: 32px;
}
</style>
