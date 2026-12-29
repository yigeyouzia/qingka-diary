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
} finally {
  await browser.close()
}
