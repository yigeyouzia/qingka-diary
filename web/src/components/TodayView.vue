<script setup lang="ts">
import { computed } from 'vue'
import { CalendarDays, Camera, Check, ChevronDown, ChevronRight, CircleCheck, Plus, Sprout, Utensils } from '@lucide/vue'
import { categories, dayLabel, offset, streak, total, weekday, type Category, type Diary, type Plan } from '../diary'
import IntakeCard from './IntakeCard.vue'

const props = defineProps<{ today: string; diary: Diary; plan?: Plan; pending: boolean }>()
defineEmits<{
  check: []; calendar: []; new: [category: Category, photo?: boolean]; day: [day: string]
}>()
const days = computed(() => Array.from({ length: 7 }, (_, i) => offset(props.today, i - 4)))
const count = computed(() => streak(props.diary.checkIns, props.today))
const done = computed(() => props.diary.checkIns.includes(props.today))
const meals = computed(() => props.diary.meals.filter(meal => meal.date === props.today))
const groups = computed(() => Object.entries(categories).map(([key, label]) => ({
  category: key as Category, label, entries: meals.value.filter(meal => meal.category === key)
})))
function suggestedCategory() {
  const hour = Number(new Date().toLocaleTimeString('en-GB', { hour: '2-digit', timeZone: 'Asia/Shanghai' }))
  if (hour < 10) return 'breakfast'
  if (hour < 15) return 'lunch'
  if (hour < 21) return 'dinner'
  return 'snack'
}
</script>

<template>
  <div class="dashboard">
    <section class="check-card card" aria-label="每日签到">
      <div class="banner">
        <button class="date-trigger" aria-label="打开签到日历" @click="$emit('calendar')">
          <CalendarDays :size="17" />{{ dayLabel(today) }}<span>星期{{ weekday(today) }}</span><ChevronDown :size="15" />
        </button>
        <h1>已连续签到 <strong>{{ count }}</strong> 天</h1>
        <button class="primary check-action" :disabled="pending || done" @click="$emit('check')">
          <CircleCheck :size="21" />{{ done ? '今日已签到' : '立即签到' }}
        </button>
      </div>
      <div class="week">
        <button v-for="day in days" :key="day" :class="{ today: day === today, checked: diary.checkIns.includes(day) }"
          :aria-label="dayLabel(day) + (diary.checkIns.includes(day) ? ' 已签到' : ' 未签到')"
          :disabled="day > today" @click="$emit('calendar')">
          <span>{{ day === today ? '今天' : '周' + weekday(day) }}</span>
          <i>
            <Check v-if="diary.checkIns.includes(day)" :size="18" :stroke-width="3.1" />
            <Sprout v-else-if="day === today" :size="19" :stroke-width="2.4" />
          </i>
          <small>{{ day.slice(5).replace('-', '.') }}</small>
        </button>
      </div>
    </section>
    <IntakeCard :plan :intake="total(meals)" />
  </div>
  <section class="meals-section">
    <div class="section-bar">
      <h2><Utensils :size="21" />今日饮食</h2>
      <button class="soft camera" @click="$emit('new', suggestedCategory(), true)"><Camera :size="18" />拍照记录</button>
      <a href="#records" class="text-link">全部记录 <ChevronRight :size="16" /></a>
    </div>
    <div class="meal-grid">
      <article v-for="item in groups" :key="item.category" class="meal-card card">
        <button class="meal-open" @click="item.entries.length ? $emit('day', today) : $emit('new', item.category)">
          <span class="meal-image" :class="item.category" aria-hidden="true"></span>
          <span class="meal-info">
            <b>{{ item.label }}</b>
            <span v-if="item.entries.length" class="meal-energy"><strong>{{ total(item.entries) }}</strong> 千卡</span>
            <span v-else class="unrecorded">暂未记录</span>
          </span>
        </button>
        <button class="add" :aria-label="'添加' + item.label" @click="$emit('new', item.category)"><Plus :size="19" /></button>
      </article>
    </div>
  </section>
</template>
