<script setup lang="ts">
import { computed } from 'vue'
import { ChevronRight, Flame } from '@lucide/vue'
import type { Plan } from '../diary'

const props = defineProps<{ intake: number; plan?: Plan }>()
const balance = computed(() => (props.plan?.target ?? 0) - props.intake)
const percent = computed(() => props.plan ? Math.min(props.intake / props.plan.target * 100, 100) : 0)
</script>

<template>
  <section class="intake card" :class="{ over: plan && balance < 0 }">
    <div class="section-bar">
      <h2><Flame class="fire" :size="24" fill="currentColor" />今日热量</h2>
      <a class="text-link" href="#plan">{{ plan ? '调整目标' : '设置目标' }}<ChevronRight :size="16" /></a>
    </div>
    <div class="intake-body">
      <div class="gauge">
        <svg viewBox="0 0 120 120" aria-hidden="true">
          <circle cx="60" cy="60" r="54" />
          <circle class="progress" v-if="percent > 0" cx="60" cy="60" r="54" pathLength="100"
            stroke-dasharray="100" :stroke-dashoffset="100 - percent" />
        </svg>
        <span>{{ !plan ? '未设目标' : balance < 0 ? '已超出' : '还可摄入' }}</span>
        <strong>{{ plan ? Math.abs(balance).toLocaleString() : '—' }}</strong>
        <small>千卡</small>
      </div>
      <div class="numbers">
        <div><span>每日目标</span><b>{{ plan?.target.toLocaleString() ?? '—' }} <small>千卡</small></b></div>
        <div><span>已摄入</span><b>{{ intake.toLocaleString() }} <small>千卡</small></b></div>
      </div>
    </div>
  </section>
</template>
