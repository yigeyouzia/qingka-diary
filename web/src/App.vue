<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { CalendarCheck, Check, ChevronDown, Laptop, NotebookText, Sprout, Target } from '@lucide/vue'
import { businessDay, planAt, type Category, type Diary, type Meal } from './diary'
import { modeKey, sync, type Change, type Mode } from './storage'
import TodayView from './components/TodayView.vue'
import RecordsView from './components/RecordsView.vue'
import PlanView from './components/PlanView.vue'
import Modal from './components/Modal.vue'
import CalendarPanel from './components/CalendarPanel.vue'
import MealEditor from './components/MealEditor.vue'

const tabs = [
  { hash: '#today', title: '每日签到', icon: CalendarCheck },
  { hash: '#records', title: '饮食记录', icon: NotebookText },
  { hash: '#plan', title: '热量计划', icon: Target }
]
const tab = ref('#today')
const today = ref(businessDay())
const date = ref(today.value)
const mode = ref<Mode>(localStorage.getItem(modeKey) === 'personal' ? 'personal' : 'demo')
const diary = ref<Diary>({ checkIns: [], meals: [], plans: [] })
const currentPlan = computed(() => planAt(diary.value.plans, today.value))
const pending = ref(false)
const ready = ref(false)
const popup = ref<'account' | 'calendar' | 'editor' | null>(null)
const draft = ref<{ category: Category; photo: boolean; date: string; meal?: Meal }>()
const error = ref('')
const message = ref('')
let dismiss: number
let timer: number

function updateRoute() {
  const [hash, value] = location.hash.split('/')
  const active = tabs.find(t => t.hash === hash) ?? tabs[0]
  tab.value = active.hash
  date.value = tab.value === '#records' && /^\d{4}-\d\d-\d\d$/.test(value)
    && value >= '1900-01-01' && value <= today.value && !Number.isNaN(Date.parse(value))
    && new Date(value).toISOString().startsWith(value)
    ? value : today.value
  document.title = '轻卡日记 · ' + active.title
  close()
  window.scrollTo(0, 0)
}
function showDay(day: string) {
  close()
  location.hash = day === today.value ? '#records' : '#records/' + day
}
function close() {
  popup.value = null
  error.value = ''
}
function toast(text: string) {
  message.value = text
  window.clearTimeout(dismiss)
  dismiss = window.setTimeout(() => { message.value = '' }, 2500)
}
function openEditor(category: Category, photo = false, meal?: Meal) {
  draft.value = { category, photo, meal, date: date.value }
  popup.value = 'editor'
}
async function load(next: Mode, change?: Change, feedback?: string) {
  if (pending.value) return
  pending.value = true
  error.value = ''
  try {
    const result = await sync(next, change)
    if (mode.value !== next) {
      localStorage.setItem(modeKey, next)
      mode.value = next
      location.hash = '#today'
    }
    diary.value = result
    ready.value = true
    if (change || popup.value === 'account') close()
    if (feedback) toast(feedback)
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '操作失败，请重试'
  } finally {
    pending.value = false
  }
}
function save(change: Change, feedback: string) {
  return load(mode.value, change, feedback)
}
function checkDate() {
  const day = businessDay()
  if (today.value !== day) {
    const previous = today.value
    today.value = day
    if (date.value === previous) date.value = day
    toast('已切换到新的一天')
  }
}
function refresh() {
  checkDate()
  if (!popup.value && tab.value !== '#plan' && ready.value) void load(mode.value)
}

updateRoute()
onMounted(() => {
  void load(mode.value)
  timer = window.setInterval(checkDate, 30000)
  window.addEventListener('hashchange', updateRoute)
  window.addEventListener('focus', refresh)
})
onUnmounted(() => {
  window.clearTimeout(dismiss)
  window.clearInterval(timer)
  window.removeEventListener('hashchange', updateRoute)
  window.removeEventListener('focus', refresh)
})
</script>

<template>
  <header class="site-header">
    <div class="container topbar">
      <a class="brand" href="#today"><img src="/logo.svg" alt="">轻卡日记</a>
      <nav aria-label="主导航">
        <a v-for="item in tabs" :key="item.hash" :href="item.hash"
           :aria-current="tab === item.hash ? 'page' : undefined">
          <component :is="item.icon" :size="19" />{{ item.title }}
        </a>
      </nav>
      <button class="account" aria-label="切换日记" @click="popup = 'account'">
        <img src="/avatar.svg" alt="">
        {{ mode === 'demo' ? '体验用户' : '我的日记' }}<ChevronDown :size="16" />
      </button>
    </div>
  </header>
  <main class="container">
    <div v-if="!popup && error" class="notice error" role="alert">
      {{ error }} <button @click="load(mode)">重新加载</button>
    </div>
    <template v-if="ready">
      <TodayView v-if="tab === '#today'" :today :diary :plan="currentPlan" :pending
        @check="save({ type: 'check', day: today }, '签到成功，明天见！')"
        @calendar="popup = 'calendar'" @new="openEditor" @day="showDay" />
      <RecordsView v-else-if="tab === '#records'" :date :today :diary
        @day="showDay" @new="openEditor" @edit="meal => openEditor(meal.category, false, meal)" />
      <PlanView v-else :key="mode" :plan="currentPlan" :today :pending
        @save="plan => save({ type: 'plan', plan }, '热量计划已保存，今天开始生效')" />
    </template>
    <p v-else-if="!error" class="muted" role="status">正在打开日记…</p>
  </main>
  <Modal v-if="popup === 'account'" title="切换日记" @close="close">
    <div class="modes">
      <button v-for="entry in (['demo', 'personal'] as const)" :key="entry" :class="{ selected: entry === mode }"
        :disabled="pending" @click="entry === mode && ready ? close() : load(entry)">
        <component :is="entry === 'demo' ? Sprout : Laptop" :size="25" />
        <span><b>{{ entry === 'demo' ? '体验用户' : '我的日记' }}</b>
          <small>{{ entry === 'demo' ? '含示例记录，保存在当前浏览器。' : '从空白开始，保存在本机 Java 服务中。' }}</small>
        </span>
        <Check v-if="entry === mode" :size="20" />
      </button>
    </div>
    <p class="hint">两份数据互相独立。本机日记由这台电脑上的使用者共享，当前没有登录保护。</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
  </Modal>
  <Modal v-if="popup === 'calendar'" title="签到日历" @close="close">
    <CalendarPanel :today :checked="diary.checkIns" @day="showDay" />
  </Modal>
  <Modal v-if="popup === 'editor' && draft" :title="draft.meal ? '编辑饮食' : draft.photo ? '拍照记录' : '记录饮食'" @close="close">
    <MealEditor v-bind="draft" :error :pending @save="meal => save({ type: 'save', meal }, '饮食记录已保存')"
      @remove="id => save({ type: 'remove', id }, '已删除这条记录')" />
  </Modal>
  <Transition name="toast">
    <div v-if="message" class="toast" role="status"><Check :size="18" />{{ message }}</div>
  </Transition>
</template>
