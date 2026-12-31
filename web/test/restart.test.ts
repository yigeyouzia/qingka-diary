import { test } from 'node:test'
import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { createInterface } from 'node:readline'

async function withServer(check: (url: string) => Promise<void>) {
  assert.match(process.env.KALULI_TEST_DB ?? '', /^kaluli_test_[0-9a-f]{20}$/)
  const child = spawn('../scripts/run', ['--server.port=0', '--kaluli.database=' + process.env.KALULI_TEST_DB], {
    stdio: ['ignore', 'pipe', 'inherit']
  })
  const exited = once(child, 'exit')
  const timeout = setTimeout(() => child.kill(), 30000)
  try {
    // Take the random port allocated by Spring, never a developer's existing server.
    for await (const line of createInterface({input: child.stdout})) {
      const port = line.match(/Tomcat started on port (\d+)/)?.[1]
      if (port) {
        await check('http://127.0.0.1:' + port + '/api/v1/')
        return
      }
    }
    assert.fail('Test server did not start')
  } finally {
    clearTimeout(timeout)
    child.kill()
    await exited
  }
}

test('manual and adjusted photo meals survive a Java restart using an isolated MySQL database', async () => {
  const meal = { id: crypto.randomUUID(), date: '2020-02-29', category: 'lunch', name: '测试便当', kcal: 450 }
  const photoMeal = {
    ...meal, id: crypto.randomUUID(), name: '测试拍照餐', kcal: 560, aiTotalCalories: 620,
    foodItems: [{ name: '米饭', weight: 125.5, calories: null }, { name: '鸡肉', weight: null, calories: 390 }]
  }
  await withServer(async url => {
    for (const item of [meal, photoMeal]) {
      const response = await fetch(url + 'meals', {
        method: 'PUT', headers: { 'content-type': 'application/json' }, body: JSON.stringify(item)
      })
      assert.equal(response.status, 200)
    }
  })
  await withServer(async url => {
    const diary = await (await fetch(url + 'diary')).json()
    assert.deepEqual(diary.meals, [meal, photoMeal])
  })
})
