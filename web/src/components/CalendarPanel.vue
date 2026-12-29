<script setup lang="ts">
import { computed, ref } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
import { offset } from '../diary'

const props = defineProps<{ today: string; checked: string[] }>()
defineEmits<{ day: [date: string] }>()
const first = (day: string) => day.slice(0, 8) + '01'
const cursor = ref(first(props.today))
const month = computed(() => cursor.value.slice(0, 7))
const pad = computed(() => (new Date(cursor.value).getUTCDay() + 6) % 7)
const days = computed(() => Array.from({ length: 31 }, (_, i) => offset(cursor.value, i)).filter(day => day.startsWith(month.value)))
</script>

<template>
  <div class="calendar">
    <div class="date-nav">
      <button class="icon" aria-label="上个月" :disabled="month === '1900-01'" @click="cursor = first(offset(cursor, -1))"><ChevronLeft /></button>
      <b>{{ month.replace('-', '年') }}月</b>
      <button class="icon" aria-label="下个月" :disabled="cursor === first(today)" @click="cursor = first(offset(cursor, 31))"><ChevronRight /></button>
    </div>
    <div class="month">
      <span v-for="day in '一二三四五六日'" :key="day">{{ day }}</span>
      <i v-for="i in pad" :key="i"></i>
      <button v-for="day in days" :key="day" :disabled="day > today" :class="{ signed: checked.includes(day), current: day === today }"
        :aria-label="day + (checked.includes(day) ? ' 已签到' : '') + ' 查看饮食'" @click="$emit('day', day)">{{ Number(day.slice(-2)) }}</button>
    </div>
    <p>本月已签到 <b>{{ days.filter(d => checked.includes(d)).length }}</b> 天，累计 <b>{{ checked.length }}</b> 天</p>
    <p class="hint">浅绿色表示已签到。选择日期可查看当天的饮食记录。</p>
  </div>
</template>
