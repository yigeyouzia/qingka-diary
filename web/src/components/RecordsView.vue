<script setup lang="ts">
import { computed } from 'vue'
import { CalendarDays, Camera, ChevronLeft, ChevronRight, Pencil, Plus } from '@lucide/vue'
import { categories, dayLabel, offset, planAt, total, type Category, type Diary, type Meal } from '../diary'

const props = defineProps<{ today: string; date: string; diary: Diary }>()
defineEmits<{ day: [day: string]; new: [category: Category, photo?: boolean]; edit: [meal: Meal] }>()
const meals = computed(() => props.diary.meals.filter(m => m.date === props.date))
const plan = computed(() => planAt(props.diary.plans, props.date))
function select(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.validity.valid && input.value) location.hash = '#records/' + input.value
  else input.value = props.date
}
</script>

<template>
  <section class="detail">
    <div class="section-bar">
      <h1>饮食记录</h1>
      <button class="primary" @click="$emit('new', 'lunch', true)"><Camera :size="18" />拍照记录</button>
    </div>
    <div class="summary card">
      <div class="date-nav">
        <button class="icon" aria-label="前一天" :disabled="date === '1900-01-01'" @click="$emit('day', offset(date, -1))"><ChevronLeft /></button>
        <label class="date-input">
          <CalendarDays :size="18" />{{ dayLabel(date) }}
          <input type="date" min="1900-01-01" :max="today" :value="date" @change="select" aria-label="选择记录日期">
        </label>
        <button class="icon" aria-label="后一天" :disabled="date === today" @click="$emit('day', offset(date, 1))"><ChevronRight /></button>
        <button v-if="date !== today" class="today-btn" @click="$emit('day', today)">今天</button>
      </div>
      <span>已摄入 <b>{{ total(meals) }}</b> 千卡<template v-if="plan"> / 目标 {{ plan.target }} 千卡</template></span>
    </div>
    <div class="record-grid">
      <article class="card" v-for="(label, category) in categories" :key="category">
        <div class="section-bar">
          <h2><span class="meal-image" :class="category"></span>{{ label }}</h2>
          <button class="add" :aria-label="'添加' + label" @click="$emit('new', category)"><Plus :size="19" /></button>
        </div>
        <div class="record-items">
          <button v-for="meal in meals.filter(m => m.category === category)" :key="meal.id" @click="$emit('edit', meal)">
            <span>{{ meal.name }}</span><b>{{ meal.kcal }} 千卡</b><Pencil :size="15" />
          </button>
          <button v-if="!meals.some(m => m.category === category)" class="empty" @click="$emit('new', category)">还没有记录，添加{{ label }}</button>
        </div>
      </article>
    </div>
  </section>
</template>
