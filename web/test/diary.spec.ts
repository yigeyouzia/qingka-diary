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
