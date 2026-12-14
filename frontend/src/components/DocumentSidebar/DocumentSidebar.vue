<script setup>
import {
  House,
  Files,
  Users,
  Star,
  Trash2,
  Keyboard,
  PanelLeftClose,
  ChevronsUpDown,
  Table2,
} from '@lucide/vue'

const collapsed = defineModel('collapsed', { type: Boolean, required: true })
defineProps({ page: String, pinned: Array, user: Object })
const emit = defineEmits(['page', 'open', 'account', 'help'])
const pages = [
  ['首页', House],
  ['我的文档', Files],
  ['与我共享', Users],
  ['星标文档', Star],
]
</script>

<template>
  <aside v-if="!collapsed">
    <div class="brand row">
      <button class="row" @click="emit('page', '首页')">
        <img width="32" height="32" src="/gridly.svg" alt="" />
        Gridly
      </button>
      <button class="icon-btn" title="收起侧栏" aria-label="收起侧栏" @click="collapsed = true">
        <PanelLeftClose />
      </button>
    </div>
    <nav>
      <button
        v-for="[name, icon] in pages"
        :key="name"
        class="nav-link"
        :aria-current="page === name ? 'page' : undefined"
        @click="emit('page', name)"
      >
        <component :is="icon" />{{ name }}
      </button>
    </nav>
    <section v-if="pinned.length" class="pins">
      <h3>快捷访问</h3>
      <button v-for="doc in pinned" :key="doc.id" class="nav-link" @click="emit('open', doc.id)">
        <Table2 /><span class="truncate">{{ doc.title }}</span>
      </button>
    </section>
    <div class="foot">
      <button
        class="nav-link"
        :aria-current="page === '回收站' ? 'page' : undefined"
        @click="emit('page', '回收站')"
      >
        <Trash2 />回收站
      </button>
      <button class="nav-link" @click="emit('help')"><Keyboard />快捷键</button>
    </div>
    <button class="account row" @click="emit('account')">
      <svg class="portrait" viewBox="0 0 40 40" aria-hidden="true">
        <circle cx="20" cy="20" r="20" fill="#dce5ff" />
        <g stroke="#17181a" stroke-width="1.6" stroke-linejoin="round" stroke-linecap="round">
          <path d="M4 40q2-11 16-11t16 11" fill="#17181a" />
          <path d="m14 24-1 7q8 6 12-1v-5q6-2 5-13L16 9l-5 8q-4-2-4 2 0 4 5 4z" fill="white" />
          <path
            d="M13 21q3-2 3-8 9 2 12-2 5 2 4-3-1-4-7-3Q16 1 12 8q-7 0-4 9 5-2 5 4Z"
            fill="#17181a"
          />
          <path d="M19 17v1m7-1v1m-5 5q2 2 5-1m-3-5 1 3h-1" fill="none" />
        </g>
      </svg>
      <span class="grow truncate">{{ user.name }}</span>
      <span v-if="user.guest" class="login">登录 / 注册</span>
      <ChevronsUpDown v-else />
    </button>
  </aside>
</template>

<style scoped>
aside {
  flex: 0 0 240px;
  display: flex;
  flex-direction: column;
  background: #f8f9fa;
  border-right: 1px solid var(--line);
  padding: 0 14px;
  min-height: 0;
  overflow: auto;
}
.brand {
  min-height: 78px;
  padding: 0 4px 0 11px;
  justify-content: space-between;
}
.brand .row {
  gap: 9px;
  font:
    750 25px/1 Arial,
    sans-serif;
  letter-spacing: -1.25px;
  color: #101114;
}
.brand .icon-btn {
  color: #858990;
}
nav {
  margin: 15px 0 22px;
}
.nav-link {
  display: flex;
  align-items: center;
  text-align: left;
  gap: 13px;
  width: 100%;
  height: 43px;
  margin-bottom: 4px;
  padding: 0 15px;
  font-weight: 500;
  border-radius: 9px;
  color: #484b52;
}
.nav-link .lucide {
  width: 19px;
  height: 19px;
}
.nav-link:hover,
.account:hover {
  background: #eff0f2;
}
.nav-link[aria-current] {
  background: #e9eaed;
  color: #111215;
  font-weight: 600;
}
.pins {
  border-top: 1px solid #e5e6e9;
  padding: 24px 0;
}
h3 {
  font-size: 12px;
  font-weight: 500;
  color: #898b92;
  margin: 0 0 10px 14px;
}
.pins .nav-link {
  font-size: 13px;
  height: 36px;
  font-weight: 400;
  margin: 2px 0;
  gap: 12px;
}
.pins .lucide {
  width: 16px;
  height: 16px;
  color: #757a83;
}
.foot {
  margin-top: auto;
  padding: 12px 0;
}
.foot .nav-link {
  font-weight: 400;
}
.account {
  border-top: 1px solid #e5e6e9;
  min-height: 78px;
  padding: 0 10px;
  text-align: left;
  font-weight: 550;
  gap: 10px;
}
.portrait {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 50%;
}
.login {
  font-size: 12px;
  color: #60646b;
  font-weight: 400;
}
</style>
