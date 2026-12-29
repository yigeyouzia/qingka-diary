<script setup lang="ts">
import { computed, ref } from 'vue'
import { Check, Sprout, Target } from '@lucide/vue'
import { dayLabel, goals, type Plan } from '../diary'

const props = defineProps<{ today: string; plan?: Plan; pending: boolean }>()
const emit = defineEmits<{ save: [plan: Plan] }>()
const goal = ref(props.plan?.goal ?? 'maintain')
const height = ref(props.plan?.heightCm)
const weight = ref(props.plan?.weightKg)
const target = ref(props.plan?.target)
const draft = computed(() => ({
  date: props.today, goal: goal.value, target: Number(target.value),
  heightCm: height.value ? Number(height.value) : null,
  weightKg: weight.value ? Number(weight.value) : null
}))
const saved = computed(() => props.plan && draft.value.target === props.plan.target &&
  draft.value.heightCm === props.plan.heightCm && draft.value.weightKg === props.plan.weightKg &&
  draft.value.goal === props.plan.goal)
</script>

<template>
  <section class="detail plan">
    <h1>热量计划</h1>
    <div class="plan-layout">
      <form class="card" @submit.prevent="emit('save', draft)">
        <fieldset>
          <legend>我的目标</legend>
          <div class="choice">
            <label v-for="(label, key) in goals" :key="key">
              <input type="radio" name="goal" v-model="goal" :value="key">{{ label }}
            </label>
          </div>
        </fieldset>
        <div class="two-fields">
          <label>身高（厘米）<input type="number" v-model="height" step="0.1" min="0.1" max="999.9" inputmode="decimal" placeholder="选填"></label>
          <label>体重（公斤）<input type="number" v-model="weight" step="0.1" min="0.1" max="999.9" inputmode="decimal" placeholder="选填"></label>
        </div>
        <label>每日热量目标（千卡）<input v-model="target" type="number" required step="1" min="1" max="99999" inputmode="numeric" placeholder="填写你的每日目标"></label>
        <p class="hint">当前由你手动设定目标。修改身高、体重或目标方向不会自动计算热量。</p>
        <button class="primary full" :disabled="pending || saved"><Check :size="18" />{{ saved ? '计划已保存' : '保存计划' }}</button>
      </form>
      <aside class="card">
        <h2><Target :size="21" />当前计划</h2>
        <template v-if="plan">
          <strong>{{ plan.target.toLocaleString() }} <small>千卡 / 天</small></strong>
          <p>{{ goals[plan.goal] }} · {{ dayLabel(plan.date) }}起生效</p>
        </template>
        <p v-else>还没有设置每日热量目标。</p>
        <hr>
        <p class="hint"><Sprout :size="18" />新目标从今天开始生效，之前的饮食记录仍按原计划展示。</p>
        <a href="#today" class="text-link">返回每日签到 →</a>
      </aside>
    </div>
  </section>
</template>
