import { test, expect, type Page } from '@playwright/test'

test.beforeEach(async ({page}) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: '今日热量' })).toBeVisible()
})

async function addMeal(page: Page, name: string, kcal: number) {
  await page.getByLabel('食物名称').fill(name)
  await page.getByLabel('热量（千卡）').fill(String(kcal))
  await page.getByRole('button', { name: '保存记录' }).click()
  await expect(page.getByRole('dialog')).not.toBeVisible()
}

test('check-in persists, calendar navigation and historic day', async ({page}) => {
  await expect(page.locator('h1 strong')).toHaveText('6')
  await page.getByText('立即签到').click()
  await expect(page.getByText('今日已签到')).toBeDisabled()
  await page.reload()
  await expect(page.locator('h1 strong')).toHaveText('7')
  await page.getByLabel('打开签到日历').click()
  await expect(page.locator('.month .current')).toHaveClass(/signed/)
  await page.getByLabel('上个月').click()
  await page.getByLabel('下个月').click()
  await page.locator('.month .current').click()
  await page.getByLabel('前一天').click()
  await expect(page.locator('.summary')).toContainText('1440')
  await page.getByRole('button', { name: '今天' }).click()
  await expect(page.locator('.summary')).toContainText('1020')
})

test('mobile add, edit, delete, oversized intake and history', async ({page}) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByLabel('添加晚餐').click()
  await addMeal(page, '晚餐测试', 800)
  await expect(page.locator('.gauge')).toContainText('已超出20')
  await page.getByRole('link', {name:'饮食记录'}).click()
  await page.getByText('晚餐测试').click()
  await addMeal(page, '番茄鸡蛋面', 510)
  await expect(page.locator('.summary')).toContainText('1530')
  await page.getByText('番茄鸡蛋面').click()
  await page.getByText('删除', {exact:true}).click()
  await page.getByText('确认删除').click()
  await expect(page.locator('.summary')).toContainText('1020')
  await page.getByRole('link', {name:'热量计划'}).click()
  await page.getByText('增肌', {exact:true}).click()
  await page.getByLabel('每日热量目标').fill('2200')
  await page.getByText('保存计划').click()
  await expect(page.locator('aside')).toContainText('2,200')
  await page.getByRole('link', {name:'饮食记录'}).click()
  await page.getByLabel('前一天').click()
  await expect(page.locator('.summary')).toContainText('1800')
})

test('photo remains local and user can enter a meal', async ({page}) => {
  const sent: string[] = []
  page.on('request', req => { if (req.method() !== 'GET') sent.push(req.url()) })
  await page.getByText('拍照记录').click()
  const upload = page.getByLabel('选择餐食照片')
  await upload.setInputFiles({name:'x.txt', mimeType:'text/plain', buffer:Buffer.from('no')})
  await expect(page.getByRole('alert')).toContainText('10 MB')
  await upload.setInputFiles('src/assets/meals.webp')
  await expect(page.getByAltText('餐食预览')).toBeVisible()
  await addMeal(page, '测试加餐', 100)
  await expect(page.locator('.gauge strong')).toHaveText('680')
  expect(sent).toEqual([])
})

test('Java storage and demo stay isolated across reloads', async ({page}) => {
  await page.getByLabel('切换日记').click()
  await page.getByText('我的日记').click()
  await expect(page.locator('.gauge')).toContainText('未设目标')
  await page.getByText('立即签到').click()
  await expect(page.locator('h1 strong')).toHaveText('1')
  await page.getByText('设置目标').click()
  await page.getByLabel('每日热量目标').fill('1900')
  await page.getByText('保存计划').click()
  await expect(page.getByText('计划已保存', {exact:true})).toBeDisabled()
  await page.getByRole('link', {name:'每日签到',exact:true}).click()
  await page.getByLabel('添加早餐').click()
  await addMeal(page, '水果燕麦', 320)
  await page.reload()
  await expect(page.locator('.gauge strong')).toHaveText('1,580')
  await expect(page.getByText('今日已签到')).toBeDisabled()
  await page.getByLabel('切换日记').click()
  await page.getByText('体验用户').click()
  await expect(page.locator('.gauge strong')).toHaveText('780')
  await expect(page.locator('h1 strong')).toHaveText('6')
})

test('no horizontal overflow at phone, tablet and desktop sizes', async ({page}) => {
  for(const width of [320, 375, 390, 414, 650, 768, 821, 980, 982, 1024, 1280, 1440]) {
    await page.setViewportSize({width, height:844})
    expect(await page.evaluate(() => document.body.scrollWidth)).toBe(width)
    expect(await page.locator('.meal-card').evaluateAll(cards => cards.every(el => el.scrollWidth <= el.clientWidth+2))).toBe(true)
  }
})

test('one explicit recognition returns editable estimates and never saves automatically', async ({page}) => {
  await page.setViewportSize({width:320, height:760})
  await page.route('**/api/v1/health', route => route.fulfill({json:{photoRecognition:true}}))
  const posts: string[] = []
  page.on('request', req => { if (req.method() !== 'GET') posts.push(new URL(req.url()).pathname) })
  await page.route('**/api/v1/meal-estimates', async route => {
    const request = route.request()
    expect(request.headers()['content-type']).toBe('image/jpeg')
    expect(request.postDataBuffer()?.subarray(0,2).toString('hex')).toBe('ffd8')
    await route.fulfill({json:{
      mealName:'示例餐', aiTotalCalories:620, note:'用油待确认',
      foodItems:[{name:'米饭',weight:150,calories:180},{name:'鸡肉',weight:null,calories:390}]
    }})
  })
  await page.getByText('拍照记录').click()
  await page.getByLabel('选择餐食照片').setInputFiles('src/assets/meals.webp')
  await expect(page.getByRole('button', {name:'识别这顿饭'})).toBeEnabled()
  expect(posts).toEqual([])
  await page.getByRole('button', {name:'识别这顿饭'}).press('Enter')
  const result = page.getByRole('region', {name:'识别结果'})
  await expect(result).toContainText('620 千卡')
  await expect(result).toContainText('明细合计 570 千卡')
  await expect(result).toContainText('重量未知')
  await expect(page.getByLabel('食物名称')).toHaveValue('')
  await page.getByRole('button', {name:'填入名称和热量'}).click()
  await expect(page.getByLabel('食物名称')).toHaveValue('示例餐')
  await expect(page.getByLabel('热量（千卡）')).toHaveValue('620')
  await page.getByLabel('热量（千卡）').fill('560')
  expect(await page.locator('dialog').evaluate(el => el.scrollWidth <= el.clientWidth)).toBe(true)
  await page.keyboard.press('Escape')
  await expect(page.locator('.gauge strong')).toHaveText('780')
  expect(posts).toEqual(['/api/v1/meal-estimates'])
})

test('recognition errors preserve manual input and removing photo cancels waiting', async ({page}) => {
  await page.route('**/api/v1/health', route => route.fulfill({json:{photoRecognition:true}}))
  let release!: () => void
  const hold = new Promise<void>(resolve => { release = resolve })
  let calls = 0
  await page.route('**/api/v1/meal-estimates', async route => {
    if (++calls === 2) return route.fulfill({status:429,json:{error:'VISION_BUSY'}})
    if (calls > 2) await hold
    await route.fulfill({status:422,json:{error:'NO_FOOD'}})
  })
  await page.getByText('拍照记录').click()
  await page.getByLabel('食物名称').fill('手动名称')
  await page.getByLabel('选择餐食照片').setInputFiles('src/assets/meals.webp')
  await page.getByRole('button', {name:'识别这顿饭'}).click()
  await expect(page.getByRole('alert')).toContainText('没有辨认出食物')
  await page.getByRole('button', {name:'识别这顿饭'}).click()
  await expect(page.getByRole('alert')).toContainText('识别服务繁忙')
  await expect(page.getByLabel('食物名称')).toHaveValue('手动名称')
  await page.getByRole('button', {name:'识别这顿饭'}).click()
  await expect(page.getByRole('button', {name:'正在识别…'})).toBeDisabled()
  await expect.poll(() => calls).toBe(3)
  await page.getByRole('button', {name:'移除照片'}).click()
  release()
  await expect(page.getByRole('alert')).toHaveCount(0)
  await expect(page.getByLabel('食物名称')).toHaveValue('手动名称')
  await expect(page.getByLabel('选择餐食照片')).toBeAttached()
})

async function applySampleEstimate(page: Page) {
  await page.route('**/api/v1/health', route => route.fulfill({json:{photoRecognition:true}}))
  await page.route('**/api/v1/meal-estimates', route => route.fulfill({json:{
    mealName:'示例便当', aiTotalCalories:620, note:'用油待确认',
    foodItems:[{name:'米饭',weight:150,calories:180},{name:'鸡肉',weight:null,calories:390}]
  }}))
  await page.getByText('拍照记录').click()
  await page.getByLabel('选择餐食照片').setInputFiles('src/assets/meals.webp')
  await page.getByRole('button',{name:'识别这顿饭'}).click()
  await page.getByRole('button',{name:'填入名称和热量'}).click()
  await expect(page.getByText('AI 原估算 620 千卡')).toBeVisible()
}

test('confirmed photo meal saves once and reopens with editable items and final calories', async ({page}) => {
  await page.setViewportSize({width:320, height:760})
  await page.getByLabel('切换日记').click()
  await page.getByText('我的日记').click()
  const writes: unknown[] = []
  page.on('request', req => {
    if (req.method() === 'PUT' && req.url().endsWith('/meals')) writes.push(req.postDataJSON())
  })
  await applySampleEstimate(page)
  await page.getByLabel('重量（克）').first().fill('125.5')
  await page.getByLabel('单项千卡').first().fill('')
  const addItem = page.getByRole('button',{name:'添加食物'})
  expect(await addItem.evaluate(el => el.scrollHeight <= el.clientHeight && el.scrollWidth <= el.clientWidth)).toBe(true)
  await addItem.click()
  await expect(page.getByLabel('单项名称').last()).toBeFocused()
  await page.getByLabel('单项名称').last().fill('汤')
  await page.getByLabel('单项千卡').last().fill('0')
  expect(await page.locator('dialog').evaluate(el => el.scrollWidth <= el.clientWidth)).toBe(true)
  expect(writes).toEqual([])
  await addMeal(page,'测试确认便当',560)
  expect(writes).toHaveLength(1)
  expect(writes[0]).toMatchObject({kcal:560,aiTotalCalories:620,foodItems:[
    {name:'米饭',weight:125.5,calories:null},{name:'鸡肉',weight:null,calories:390},{name:'汤',weight:null,calories:0}
  ]})
  expect(writes[0]).not.toHaveProperty('note')
  await page.reload()
  await page.getByRole('link',{name:'饮食记录'}).click()
  await page.getByText('测试确认便当').click()
  await expect(page.getByLabel('热量（千卡）')).toHaveValue('560')
  await expect(page.getByLabel('重量（克）').first()).toHaveValue('125.5')
  await expect(page.getByLabel('单项千卡').first()).toHaveValue('')
  await page.getByLabel('移除第 3 项').click()
  await page.getByRole('button',{name:'恢复估算'}).click()
  await expect(page.getByLabel('热量（千卡）')).toHaveValue('620')
  await page.keyboard.press('Escape')
  await page.getByText('测试确认便当').click()
  await expect(page.getByLabel('单项名称')).toHaveCount(3)
  await expect(page.getByLabel('热量（千卡）')).toHaveValue('560')
  await page.getByLabel('移除第 3 项').click()
  await addMeal(page,'测试确认便当',530)
  await page.reload()
  await page.getByText('测试确认便当').click()
  await expect(page.getByLabel('单项名称')).toHaveCount(2)
  await expect(page.getByText('AI 原估算 620 千卡')).toBeVisible()
  await expect(page.getByLabel('热量（千卡）')).toHaveValue('530')
})

test('removing the applied photo leaves only manual values in the demo diary', async ({page}) => {
  const writes: string[] = []
  page.on('request', req => { if (req.method() === 'PUT') writes.push(req.url()) })
  await applySampleEstimate(page)
  await page.getByLabel('移除照片').click()
  await expect(page.getByLabel('单项名称')).toHaveCount(0)
  await expect(page.getByLabel('食物名称')).toHaveValue('示例便当')
  await addMeal(page, '手动保存样例', 400)
  await page.reload()
  await page.getByRole('link',{name:'饮食记录'}).click()
  await page.getByText('手动保存样例').click()
  await expect(page.getByLabel('单项名称')).toHaveCount(0)
  expect(writes).toEqual([])
})

test('retry after a lost save response reuses the meal UUID without a second recognition', async ({page}) => {
  await page.getByLabel('切换日记').click()
  await page.getByText('我的日记').click()
  const ids: string[] = []
  let calls = 0
  page.on('request', req => { if (req.url().endsWith('/meal-estimates')) calls++ })
  await page.route('**/api/v1/meals', async route => {
    ids.push(route.request().postDataJSON().id)
    if (ids.length === 1) {
      const committed = await route.fetch()
      expect(committed.ok()).toBeTruthy()
      await route.abort()
    } else await route.continue()
  })
  await applySampleEstimate(page)
  await page.getByLabel('食物名称').fill('断线重试测试')
  await page.getByRole('button', {name:'保存记录'}).click()
  await expect(page.getByRole('alert')).toContainText('重试')
  await expect(page.getByLabel('单项名称')).toHaveCount(2)
  await page.getByRole('button', {name:'保存记录'}).click()
  await expect(page.getByRole('dialog')).not.toBeVisible()
  expect(ids).toHaveLength(2)
  expect(ids[0]).toBe(ids[1])
  expect(calls).toBe(1)
  await page.getByRole('link',{name:'饮食记录'}).click()
  await expect(page.getByText('断线重试测试')).toHaveCount(1)
})
