<script setup lang="ts">
import { Camera, ScanLine, X } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { recognize, type MealEstimate } from '../recognition'

defineProps<{ disabled: boolean; applied: boolean }>()
const emit = defineEmits<{ apply: [estimate: MealEstimate]; reset: [] }>()
const available = ref<boolean>()
const picture = ref('')
const error = ref('')
const image = ref<HTMLImageElement>()
const ready = ref(false)
const pending = ref(false)
const result = ref<MealEstimate>()
const mismatch = computed(() => {
  const draft = result.value
  if (!draft || draft.foodItems.some(item => item.calories === null)) return
  const sum = Math.round(draft.foodItems.reduce((sum, item) => sum + (item.calories ?? 0), 0))
  return sum === draft.aiTotalCalories ? undefined : sum
})
let current: AbortController | undefined

onMounted(async () => {
  try {
    const response = await fetch('/api/v1/health', { cache: 'no-store', signal: AbortSignal.timeout(5000) })
    available.value = response.ok && (await response.json()).photoRecognition === true
  } catch {
    available.value = false
  }
})

function clearImage() {
  current?.abort()
  current = undefined
  pending.value = false
  ready.value = false
  if (result.value) emit('reset')
  result.value = undefined
  error.value = ''
  if (picture.value) URL.revokeObjectURL(picture.value)
  picture.value = ''
}

function preview(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  input.value = ''
  clearImage()
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 10 * 1024 * 1024) {
    error.value = '请选择 10 MB 以内的 JPG、PNG 或 WebP 图片'
    return
  }
  picture.value = URL.createObjectURL(file)
}

async function estimate() {
  if (!available.value || !image.value || !ready.value || pending.value) return
  const controller = new AbortController()
  current = controller
  pending.value = true
  error.value = ''
  const timeout = window.setTimeout(() => controller.abort(), 45000)
  try {
    const draft = await recognize(image.value, controller.signal)
    if (current === controller) result.value = draft
  } catch (failure) {
    if (current !== controller) return
    error.value = controller.signal.aborted ? '识别超时，请稍后重试或手动填写。'
      : failure instanceof Error && failure.name === 'Error' ? failure.message : '识别暂时不可用，请手动填写。'
  } finally {
    window.clearTimeout(timeout)
    if (current === controller) pending.value = false
  }
}
onBeforeUnmount(clearImage)
</script>

<template>
  <div class="photo-estimate">
    <div v-if="picture" class="preview">
      <img ref="image" :src="picture" alt="餐食预览" @load="ready = true"
        @error="clearImage(); error = '无法显示这张照片，请换一张'">
      <button class="icon" type="button" aria-label="移除照片" :disabled="disabled" @click="clearImage"><X :size="18" /></button>
    </div>
    <div v-else class="upload">
      <label><Camera :size="21" />选择餐食照片<input type="file" accept="image/jpeg,image/png,image/webp" @change="preview"></label>
      <label class="capture">打开相机<input type="file" accept="image/*" capture="environment" @change="preview"></label>
    </div>
    <template v-if="applied">
      <p v-if="result?.note">{{ result.note }}</p>
    </template>
    <section v-else-if="result" class="estimate" aria-label="识别结果" aria-live="polite">
      <header><span>AI 估算</span><strong>{{ result.aiTotalCalories }} 千卡</strong></header>
      <b>{{ result.mealName }}</b>
      <details :open="result.foodItems.length <= 4">
        <summary>食物明细（{{ result.foodItems.length }} 项）</summary>
        <div v-for="(item, index) in result.foodItems" :key="index" class="estimate-item">
          <span>{{ item.name }}</span>
          <span>{{ item.weight === null ? '重量未知' : item.weight + ' 克' }}</span>
          <span>{{ item.calories === null ? '热量未知' : item.calories + ' 千卡' }}</span>
        </div>
      </details>
      <p v-if="mismatch !== undefined" class="review">明细合计 {{ mismatch }} 千卡，与整餐估算不同，请核对份量和重复项。</p>
      <p v-if="result.note">{{ result.note }}</p>
      <button type="button" class="soft" :disabled="disabled" @click="$emit('apply', result)">填入名称和热量</button>
      <p>填入后可修改食物明细和总热量。点击保存记录才会记账。</p>
    </section>
    <template v-else-if="available && picture">
      <button class="soft" type="button" :disabled="disabled || !ready || pending" @click="estimate">
        <ScanLine :size="18" />{{ pending ? '正在识别…' : '识别这顿饭' }}
      </button>
      <p role="status">{{ pending ? '正在估算份量和热量，可移除照片停止等待。' : '点击识别会将压缩图发送至阿里云百炼。本站不保存图片或识别历史。' }}</p>
    </template>
    <p v-else-if="available === false">识别服务未就绪，照片仅供本地预览。可直接手动填写。</p>
    <p v-else>选图后先在本机预览，点击识别才会发送照片。</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
  </div>
</template>

<style scoped>
.photo-estimate, .estimate { display: grid; gap: 10px; min-width: 0; overflow-wrap: anywhere }
.photo-estimate p { font-size: 13px; line-height: 1.6; color: #5c6f62 }
.photo-estimate .review { color: #87501d; background: #fff6e7; padding: 8px 10px; border-radius: 8px }
.photo-estimate .error { color: #b13832; margin: 0 }
.estimate { padding: 14px; background: #f4faf5; border-radius: 14px; font-size: 14px }
.estimate header { display: flex; align-items: center; justify-content: space-between; color: #146f47 }
.estimate strong { font-size: 18px }
summary { cursor: pointer; color: #216649; padding: 4px 0 }
summary:focus-visible { outline: 3px solid #72be96; outline-offset: 3px }
.estimate-item { display: grid; grid-template-columns: minmax(0, 1fr) 25% 31%; gap: 6px; align-items: center; font-variant-numeric: tabular-nums; margin-top: 8px }
.estimate-item span + span { text-align: right; font-size: 13px; color: #50665a }
.estimate button { min-height: 38px; font-size: 14px; padding: 0 12px }
.photo-estimate button:disabled { opacity: .7 }
</style>
