<script setup lang="ts">
import { Camera, Check, Trash2 } from '@lucide/vue'
import { nextTick, ref } from 'vue'
import FoodDetails from './FoodDetails.vue'
import PhotoEstimate from './PhotoEstimate.vue'
import type { MealEstimate } from '../recognition'
import { categories, dayLabel, type Category, type FoodItem, type Meal } from '../diary'

const props = defineProps<{ date: string; category: Category; meal?: Meal; photo: boolean; pending: boolean; error: string }>()
const emit = defineEmits<{ save: [meal: Meal]; remove: [id: string] }>()
const id = props.meal?.id ?? crypto.randomUUID()
const category = ref(props.category)
const name = ref(props.meal?.name ?? '')
const kcal = ref(props.meal?.kcal)
const confirmDelete = ref(false)
const showPhoto = ref(props.photo)
const totalInput = ref<HTMLInputElement>()
const aiTotalCalories = ref(props.meal?.aiTotalCalories)
// 编辑副本，弹窗取消或保存失败时不能改动当前日记。
const foodItems = ref<FoodItem[]>(props.meal?.foodItems?.map(item => ({ ...item })) ?? [])

function applyEstimate(estimate: MealEstimate) {
  name.value = estimate.mealName
  kcal.value = estimate.aiTotalCalories
  aiTotalCalories.value = estimate.aiTotalCalories
  foodItems.value = estimate.foodItems.map(item => ({ ...item }))
  void nextTick(() => totalInput.value?.focus())
}

function resetEstimate() {
  aiTotalCalories.value = undefined
  foodItems.value = []
}

function save() {
  if (props.pending || !name.value.trim()) return
  const meal: Meal = {
    id, date: props.date, category: category.value, name: name.value.trim(), kcal: Number(kcal.value)
  }
  if (aiTotalCalories.value != null) {
    meal.aiTotalCalories = aiTotalCalories.value
    // Vue 的数字输入框清空后为 ''，保留未知值和零千卡的区别。
    meal.foodItems = foodItems.value.map(item => ({
      name: item.name.trim(),
      weight: Number.isFinite(item.weight) ? item.weight : null,
      calories: Number.isFinite(item.calories) ? item.calories : null
    }))
  }
  emit('save', meal)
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
    <PhotoEstimate v-if="showPhoto" :disabled="pending" :applied="aiTotalCalories != null"
      @apply="applyEstimate" @reset="resetEstimate" />
    <label>食物名称<input required v-model="name" maxlength="80" pattern=".*\S.*" placeholder="例如 鸡蛋三明治"></label>
    <label>热量（千卡）<input ref="totalInput" required v-model="kcal" min="1" max="99999" step="1" inputmode="numeric" type="number" placeholder="填写这份食物的总热量"></label>
    <template v-if="aiTotalCalories != null">
      <div class="original">
        <span>AI 原估算 {{ aiTotalCalories }} 千卡</span>
        <button v-if="kcal !== aiTotalCalories" type="button" :disabled="pending"
          @click="kcal = aiTotalCalories">恢复估算</button>
      </div>
      <FoodDetails v-model="foodItems" :disabled="pending" />
    </template>
    <div class="form-actions">
      <button v-if="meal" type="button" class="delete" @click="confirmDelete = true"><Trash2 :size="17" />删除</button>
      <button v-else-if="!showPhoto" type="button" class="soft" @click="showPhoto = true"><Camera :size="18" />选照片</button>
      <button class="primary" :disabled="pending"><Check :size="18" />保存记录</button>
    </div>
  </form>
  <p v-if="error" role="alert" class="error">{{ error }}</p>
</template>

<style scoped>
.original { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap;
  gap: 4px; margin-top: -12px; font-size: 13px; line-height: 26px; color: #607068 }
.original button { color: #126c45; font-weight: 550 }
</style>
