<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { X } from '@lucide/vue'

defineProps<{ title: string }>()
defineEmits<{ close: [] }>()
const element = ref<HTMLDialogElement>()
onMounted(() => element.value?.showModal())
onBeforeUnmount(() => element.value?.close())
</script>

<template>
  <dialog ref="element" aria-labelledby="modal-title" @cancel.prevent="$emit('close')" @click.self="$emit('close')">
    <div class="modal-body">
      <div class="section-bar">
        <h2 id="modal-title">{{ title }}</h2>
        <button class="icon" aria-label="关闭" @click="$emit('close')"><X :size="21" /></button>
      </div>
      <slot />
    </div>
  </dialog>
</template>
