<script setup lang="ts">
import { Camera, Check, Trash2 } from '@lucide/vue'
import { nextTick, ref } from 'vue'
import PhotoEstimate from './PhotoEstimate.vue'
import type { MealEstimate } from '../recognition'
import { categories, dayLabel, type Category, type Meal } from '../diary'

const props = defineProps<{ date: string; category: Category; meal?: Meal; photo: boolean; pending: boolean; error: string }>()
const emit = defineEmits<{ save: [meal: Meal]; remove: [id: string] }>()
const id = props.meal?.id ?? crypto.randomUUID()
const category = ref(props.category)
const name = ref(props.meal?.name ?? '')
const kcal = ref(props.meal?.kcal)
const confirmDelete = ref(false)
const showPhoto = ref(props.photo)
const totalInput = ref<HTMLInputElement>()
function applyEstimate(estimate: MealEstimate) {
  name.value = estimate.mealName
  kcal.value = estimate.aiTotalCalories
  void nextTick(() => totalInput.value?.focus())
}
function save() {
  if (!name.value.trim()) return
  emit('save', { date: props.date, id, name: name.value.trim(), kcal: Number(kcal.value), category: category.value })
}
</script>

<template>
  <div v-if="confirmDelete && meal">
    <p class="confirm-text">确定删除「{{ meal.name }}」吗？当天摄入量将同步更新。</p>
    <div class="two-fields">
      <button class="soft" @click="confirmDelete = false">取消</button>
      <button class="primary danger" :disabled="pending" @click="$emit('remove', id)">确认删除</button>
    </div>
  </div>
  <form v-else @submit.prevent="save">
    <div class="editor-date">{{ dayLabel(date) }}</div>
    <fieldset>
      <legend class="sr-only">餐次</legend>
      <div class="choice">
        <label v-for="(label, key) in categories" :key="key">
          <input type="radio" name="category" v-model="category" :value="key">{{ label }}
        </label>
      </div>
    </fieldset>
    <PhotoEstimate v-if="showPhoto" :disabled="pending" @apply="applyEstimate" />
    <label>食物名称<input required v-model="name" maxlength="80" pattern=".*\S.*" placeholder="例如 鸡蛋三明治"></label>
    <label>热量（千卡）<input ref="totalInput" required v-model="kcal" min="1" max="99999" step="1" inputmode="numeric" type="number" placeholder="填写这份食物的总热量"></label>
    <div class="form-actions">
      <button v-if="meal" type="button" class="delete" @click="confirmDelete = true"><Trash2 :size="17" />删除</button>
      <button v-else-if="!showPhoto" type="button" class="soft" @click="showPhoto = true"><Camera :size="18" />选照片</button>
      <button class="primary" :disabled="pending"><Check :size="18" />保存记录</button>
    </div>
  </form>
  <p v-if="error" role="alert" class="error">{{ error }}</p>
</template>
