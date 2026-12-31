export const categories = { breakfast: '早餐', lunch: '午餐', dinner: '晚餐', snack: '加餐' }
export const goals = { lose: '减脂', maintain: '维持', gain: '增肌' }
export type Category = keyof typeof categories
export type Plan = {
  date: string
  goal: keyof typeof goals
  target: number
  heightCm: number | null
  weightKg: number | null
}
export type FoodItem = { name: string; weight: number | null; calories: number | null }
export type Meal = {
  id: string
  date: string
  category: Category
  name: string
  kcal: number
  aiTotalCalories?: number
  foodItems?: FoodItem[]
}
export type Diary = { checkIns: string[]; plans: Plan[]; meals: Meal[] }

const dateFormat = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' })
export function businessDay(now = new Date()) {
  return dateFormat.format(now)
}
export function offset(date: string, delta: number) {
  const day = new Date(date + 'T00:00:00Z')
  day.setUTCDate(day.getUTCDate() + delta)
  return day.toISOString().slice(0, 10)
}
export function dayLabel(day: string) {
  const [y, m, d] = day.split('-')
  return y + '年' + Number(m) + '月' + Number(d) + '日'
}
export function weekday(day: string) {
  return '日一二三四五六'[new Date(day + 'T00:00:00Z').getUTCDay()]
}
export function streak(checked: string[], today: string) {
  const dates = new Set(checked)
  let cursor = dates.has(today) ? today : offset(today, -1)
  let result = 0
  while (dates.has(cursor)) {
    result++
    cursor = offset(cursor, -1)
  }
  return result
}
export function total(meals: Meal[]) {
  return meals.reduce((sum, meal) => sum + meal.kcal, 0)
}
export function planAt(plans: Plan[], day: string) {
  return plans.reduce<Plan | undefined>((latest, item) =>
    item.date <= day && (!latest || item.date > latest.date) ? item : latest, undefined)
}
export function demoDiary(today: string): Diary {
  const meals: Meal[] = []
  function add(delta: number, category: Category, name: string, kcal: number) {
    meals.push({ id: crypto.randomUUID(), date: offset(today, delta), category, name, kcal })
  }
  add(0, 'breakfast', '全麦吐司、煎蛋、牛奶', 380)
  add(0, 'lunch', '鸡胸肉蔬菜饭', 640)
  for (let delta = -6; delta < 0; delta++) {
    add(delta, 'breakfast', '燕麦酸奶、蓝莓', 320)
    add(delta, 'lunch', delta % 2 ? '牛肉杂粮饭' : '香菇鸡肉饭', 610)
    add(delta, 'dinner', '清蒸鲈鱼、时蔬、米饭', 510)
  }
  return {
    meals,
    plans: [{ date: offset(today, -26), goal: 'lose', target: 1800, heightCm: 165, weightKg: 58 }],
    checkIns: [-24,-21,-20,-18,-16,-15,-14,-12,-11,-10,-9,-8,-6,-5,-4,-3,-2,-1].map(n => offset(today, n))
  }
}
