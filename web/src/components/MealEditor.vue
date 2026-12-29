<script setup lang="ts">
import { Camera, Check, Trash2, X } from '@lucide/vue'
import { onBeforeUnmount, ref } from 'vue'
import { categories, dayLabel, type Category, type Meal } from '../diary'

const props = defineProps<{ date: string; category: Category; meal?: Meal; photo: boolean; pending: boolean; error: string }>()
const emit = defineEmits<{ save: [meal: Meal]; remove: [id: string] }>()
const id = props.meal?.id ?? crypto.randomUUID()
const category = ref(props.category)
const name = ref(props.meal?.name ?? '')
const kcal = ref(props.meal?.kcal)
const confirmDelete = ref(false)
const picture = ref('')
const pictureError = ref('')
const showPhoto = ref(props.photo)
function clearImage() {
  if (picture.value) URL.revokeObjectURL(picture.value)
  picture.value = ''
}
function preview(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  input.value = ''
  clearImage()
  pictureError.value = ''
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 10 * 1024 * 1024) {
    pictureError.value = '请选择 10 MB 以内的 JPG、PNG 或 WebP 图片'
    return
  }
  picture.value = URL.createObjectURL(file)
}
function save() {
  if (!name.value.trim()) return
  emit('save', { date: props.date, id, name: name.value.trim(), kcal: Number(kcal.value), category: category.value })
}
onBeforeUnmount(clearImage)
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
    <template v-if="showPhoto">
      <div v-if="picture" class="preview">
        <img :src="picture" alt="餐食预览" @error="clearImage(); pictureError = '无法显示这张照片，请换一张'">
        <button class="icon" type="button" aria-label="移除照片" @click="clearImage"><X :size="18" /></button>
      </div>
      <div v-else class="upload">
        <label><Camera :size="21" />选择餐食照片<input type="file" accept="image/jpeg,image/png,image/webp" @change="preview"></label>
        <label class="capture">打开相机<input type="file" accept="image/*" capture="environment" @change="preview"></label>
      </div>
      <p v-if="pictureError" class="error" role="alert">{{ pictureError }}</p>
      <p class="hint">照片仅供本次预览，不上传或保存。自动识别尚未接入，请手动填写食物和热量。</p>
    </template>
    <label>食物名称<input required v-model="name" maxlength="80" pattern=".*\S.*" placeholder="例如 鸡蛋三明治"></label>
    <label>热量（千卡）<input required v-model="kcal" min="1" max="99999" step="1" inputmode="numeric" type="number" placeholder="填写这份食物的总热量"></label>
    <div class="form-actions">
      <button v-if="meal" type="button" class="delete" @click="confirmDelete = true"><Trash2 :size="17" />删除</button>
      <button v-else-if="!showPhoto" type="button" class="soft" @click="showPhoto = true"><Camera :size="18" />选照片</button>
      <button class="primary" :disabled="pending"><Check :size="18" />保存记录</button>
    </div>
  </form>
  <p v-if="error" role="alert" class="error">{{ error }}</p>
</template>
