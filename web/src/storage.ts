import { businessDay, demoDiary, type Diary, type Meal, type Plan } from './diary'

export type Change =
  | { type: 'check'; day: string }
  | { type: 'plan'; plan: Plan }
  | { type: 'save'; meal: Meal }
  | { type: 'remove'; id: string }

const demoKey = 'kaluli.demo.v1'
export const modeKey = 'kaluli.mode'
export type Mode = 'demo' | 'personal'

// Always read the current snapshot before a demo write. Personal data only lives in Java.
function demo(change?: Change): Diary {
  const saved = localStorage.getItem(demoKey)
  const diary: Diary = saved ? JSON.parse(saved) : demoDiary(businessDay())
  if (change) {
    switch (change.type) {
      case 'check':
        if (!diary.checkIns.includes(change.day)) diary.checkIns.push(change.day)
        break
      case 'plan':
        diary.plans = [...diary.plans.filter(p => p.date !== change.plan.date), change.plan]
        break
      case 'save': {
        const index = diary.meals.findIndex(m => m.id === change.meal.id)
        if (index === -1) diary.meals.push(change.meal)
        else diary.meals[index] = change.meal
        break
      }
      case 'remove':
        diary.meals = diary.meals.filter(m => m.id !== change.id)
    }
  }
  if (!saved || change) localStorage.setItem(demoKey, JSON.stringify(diary))
  return diary
}

async function request(path: string, method = 'GET', data?: Meal | Plan): Promise<Diary> {
  let response
  try {
    response = await fetch('/api/v1/' + path, {
      method, cache: 'no-store', signal: AbortSignal.timeout(8000),
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data)
    })
  } catch {
    throw Error('暂时无法连接本机服务，请检查连接后重试')
  }
  if (response.status === 409) throw Error('日期已变更，请刷新页面再试')
  if (response.status === 400) throw Error('请检查日期和输入的数值')
  if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) {
    throw Error('本机服务不可用，请启动 Java 服务后重试')
  }
  return response.json()
}

export function sync(mode: Mode, change?: Change): Promise<Diary> {
  if (mode === 'demo') return Promise.resolve(demo(change))
  if (!change) return request('diary')
  switch (change.type) {
    case 'check': return request('check-ins/' + change.day, 'PUT')
    case 'plan': return request('plans', 'PUT', change.plan)
    case 'save': return request('meals', 'PUT', change.meal)
    case 'remove': return request('meals/' + change.id, 'DELETE')
  }
}
