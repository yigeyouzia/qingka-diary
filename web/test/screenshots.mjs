import { chromium } from '@playwright/test'

const browser = await chromium.launch({ channel: process.env.CI ? undefined : 'chrome' })
try {
  const page = await browser.newPage({ viewport: { width: 1440, height: 860 }, locale: 'zh-CN' })
  // An isolated context only renders sample data. Never capture a personal diary.
  const save = async (name) => {
    await page.evaluate(() => document.fonts.ready)
    await page.screenshot({ path: '../docs/screenshots/' + name + '.png', animations: 'disabled' })
  }
  await page.goto('http://127.0.0.1:' + (process.env.PORT || '8080') + '/', { waitUntil: 'networkidle' })
  await page.getByText('体验用户').waitFor()
  await save('today')
  await page.setViewportSize({width: 390, height: 844})
  await save('mobile')
  await page.setViewportSize({width: 1280, height: 800})
  await page.getByLabel('打开签到日历').click()
  await save('calendar')
  await page.keyboard.press('Escape')
  await page.getByText('拍照记录').click()
  await save('meal')
  await page.keyboard.press('Escape')
  await page.getByRole('link', {name:'饮食记录'}).click()
  await page.locator('.record-grid').waitFor()
  await save('records')
  await page.getByRole('link', {name:'热量计划'}).click()
  await page.locator('.plan-layout').waitFor()
  await save('plan')
  // 只在隔离的体验会话中准备一条已确认餐食，不读取个人日记或调用模型。
  await page.evaluate(() => {
    const diary = JSON.parse(localStorage.getItem('kaluli.demo.v1'))
    const sample = diary.meals.find(meal => meal.name === '鸡胸肉蔬菜饭')
    sample.name = '示例 · 鸡胸肉蔬菜饭'
    sample.aiTotalCalories = 690
    sample.foodItems = [
      {name:'糙米饭',weight:180,calories:210},
      {name:'鸡胸肉',weight:160,calories:265},
      {name:'炒时蔬',weight:200,calories:165}
    ]
    localStorage.setItem('kaluli.demo.v1', JSON.stringify(diary))
  })
  await page.setViewportSize({width:1280, height:960})
  await page.reload({waitUntil:'networkidle'})
  await page.getByRole('link', {name:'饮食记录'}).click()
  await page.getByText('示例 · 鸡胸肉蔬菜饭').click()
  await page.getByText('AI 原估算 690 千卡').waitFor()
  await save('meal-details')
} finally {
  await browser.close()
}
