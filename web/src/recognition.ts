export interface MealEstimate {
  mealName: string
  aiTotalCalories: number
  foodItems: Array<{ name: string; weight: number | null; calories: number | null }>
  note: string
}

const messages: Record<string, string> = {
  INVALID_IMAGE: '无法读取照片，请换一张再试。',
  IMAGE_TOO_LARGE: '图片过大，请裁剪后重试。',
  VISION_DISABLED: '尚未配置百炼密钥，请手动填写。',
  VISION_BUSY: '还有一张照片正在识别，请稍后再试。',
  VISION_LIMIT: '模型请求达到限额，请稍后再试。',
  VISION_TIMEOUT: '识别超时，请稍后重试或手动填写。',
  VISION_AUTH: '百炼鉴权失败，请检查密钥和业务空间。',
  VISION_UPSTREAM: '模型暂时无法响应，请稍后重试或手动填写。',
  NO_FOOD: '没有辨认出食物，请换一张光线清晰的餐食照。',
  INVALID_ESTIMATE: '模型未返回有效的整餐估算，请重试或手动填写。'
}

// 只把重新绘制的像素发给 Java，不上传原文件、文件名或定位信息。
function compress(image: HTMLImageElement): Promise<Blob> {
  const ratio = Math.min(1, 1600 / Math.max(image.naturalWidth, image.naturalHeight))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(image.naturalWidth * ratio)
  canvas.height = Math.round(image.naturalHeight * ratio)
  const ctx = canvas.getContext('2d')
  if (!ctx || !canvas.width || !canvas.height) throw Error(messages.INVALID_IMAGE)
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.drawImage(image, 0, 0, canvas.width, canvas.height)
  return new Promise((resolve, reject) => canvas.toBlob(
    blob => blob ? resolve(blob) : reject(Error(messages.INVALID_IMAGE)), 'image/jpeg', 0.86))
}

export async function recognize(image: HTMLImageElement, signal: AbortSignal): Promise<MealEstimate> {
  const body = await compress(image)
  if (body.size > 4 * 1024 * 1024) throw Error(messages.IMAGE_TOO_LARGE)
  signal.throwIfAborted()
  const response = await fetch('/api/v1/meal-estimates', {
    method: 'POST', body, signal, cache: 'no-store', redirect: 'error',
    headers: { 'Content-Type': 'image/jpeg' }
  })
  const data = await response.json()
  if (!response.ok) throw Error(messages[data.error] ?? messages.VISION_UPSTREAM)
  if (!data.mealName || !Number.isInteger(data.aiTotalCalories) || !data.foodItems?.length) {
    throw Error(messages.INVALID_ESTIMATE)
  }
  return data
}
