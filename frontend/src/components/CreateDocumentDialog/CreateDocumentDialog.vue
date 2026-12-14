<script setup>
import { ref } from 'vue'
import { NModal, NInput, NButton } from 'naive-ui'
import { FileSpreadsheet, FileText } from '@lucide/vue'
const props = defineProps({ doc: Object, template: Object, busy: Boolean })
const emit = defineEmits(['close', 'submit'])
const title = ref(
  props.doc?.title ?? ((props.template?.id !== 'blank' && props.template?.title) || '未命名表格'),
)
</script>
<template>
  <n-modal
    :show="true"
    preset="card"
    class="panel"
    :mask-closable="!busy"
    :closable="!busy"
    :close-on-esc="!busy"
    :title="doc ? '重命名' : '新建文档'"
    @update:show="emit('close')"
  >
    <form class="stack" @submit.prevent="title.trim() && emit('submit', title.trim())">
      <div v-if="!doc && !template" class="row">
        <span class="btn grow"><FileSpreadsheet />Excel 表格</span>
        <button type="button" class="btn grow" disabled title="暂未开放">
          <FileText />Word 文档
        </button>
      </div>
      <n-input
        v-model:value="title"
        :disabled="busy"
        :maxlength="120"
        autofocus
        placeholder="文档名称"
        :input-props="{ 'aria-label': '文档名称' }"
        @focus="$event.target.select()"
      />
      <div class="actions">
        <n-button :disabled="busy" @click="emit('close')">取消</n-button>
        <n-button type="primary" attr-type="submit" :loading="busy" :disabled="!title.trim()">{{
          doc ? '保存' : '创建表格'
        }}</n-button>
      </div>
    </form>
  </n-modal>
</template>
<style scoped>
span.btn {
  border-color: #222;
}
</style>
