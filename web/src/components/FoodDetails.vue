<script setup lang="ts">
import { ChevronDown, Plus, X } from '@lucide/vue'
import { nextTick, ref } from 'vue'
import type { FoodItem } from '../diary'

defineProps<{ disabled: boolean }>()
const items = defineModel<FoodItem[]>({ required: true })
const panel = ref<HTMLDetailsElement>()

function add() {
  items.value.push({ name: '', weight: null, calories: null })
  void nextTick(() => panel.value?.querySelector<HTMLInputElement>('fieldset:last-of-type input')?.focus())
}

function showInvalidField() {
  if (panel.value) panel.value.open = true
}
</script>

<template>
  <details ref="panel" open @invalid.capture="showInvalidField">
    <summary>
      <span>调整食物明细 <small>{{ items.length }} 项</small></span>
      <ChevronDown :size="16" />
    </summary>
    <p>重量和热量可留空。修改明细后，请核对整餐热量。</p>
    <div class="row header" aria-hidden="true">
      <span>食物</span><span>克</span><span>千卡</span>
    </div>
    <fieldset v-for="(item, i) in items" :key="i" class="row" :disabled="disabled">
      <legend class="sr-only">第 {{ i + 1 }} 项</legend>
      <input aria-label="单项名称" v-model="item.name" maxlength="80" required pattern=".*\S.*" placeholder="名称">
      <input aria-label="重量（克）" v-model.number="item.weight" type="number" inputmode="decimal"
        min="0.001" max="99999" step="any" placeholder="未知">
      <input aria-label="单项千卡" v-model.number="item.calories" type="number" inputmode="decimal"
        min="0" max="99999" step="any" placeholder="未知">
      <button v-if="items.length > 1" type="button" :aria-label="'移除第 ' + (i + 1) + ' 项'"
        @click="items.splice(i, 1)"><X :size="16" /></button>
    </fieldset>
    <button v-if="items.length < 20" class="add-item" type="button" :disabled="disabled" @click="add">
      <Plus :size="16" />添加食物
    </button>
    <p v-else>每餐最多 20 项</p>
  </details>
</template>

<style scoped>
details { min-width: 0; border-block: 1px solid var(--line); padding: 12px 0 }
summary { display: flex; align-items: center; justify-content: space-between; cursor: pointer;
  font-size: 15px; font-weight: 550; line-height: 26px }
summary::-webkit-details-marker { display: none }
summary:focus-visible { outline: 3px solid #72be96; outline-offset: 3px }
details[open] summary svg { transform: rotate(180deg) }
small { margin-left: 5px; padding: 2px 7px; border-radius: 10px; font-size: 12px;
  color: #146f47; background: var(--mint); white-space: nowrap }
p, .header { font-size: 13px; color: #607068; line-height: 1.6 }
p { margin-top: 5px }
.row { display: grid; grid-template-columns: minmax(0, 1.5fr) repeat(2, minmax(0, 1fr)) 28px;
  gap: 7px; align-items: center; margin-top: 8px }
.header { margin: 12px 0 -4px }
.row input { min-width: 0; margin: 0; height: 40px; padding: 0 7px; border-radius: 9px; font-size: 15px }
.row input[type=number] { appearance: textfield; -moz-appearance: textfield }
.row input::-webkit-inner-spin-button { appearance: none }
.row button { min-height: 36px; color: #62746a }
.row button:hover { color: #b64037 }
.add-item { font-size: 14px; min-height: 36px; margin-top: 6px; gap: 4px; color: #126c45; white-space: nowrap }
</style>
