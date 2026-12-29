import { defineConfig } from '@playwright/test'

const testDb = process.env.KALULI_TEST_DB
if (!testDb || !/^kaluli_test_[0-9a-f]{20}$/.test(testDb)) throw Error('请使用 npm run test:e2e 启动隔离的 MySQL 测试')
const baseURL = 'http://127.0.0.1:18081'
export default defineConfig({
  testDir: 'test',
  testMatch: '**/*.spec.ts',
  workers: 1,
  reporter: 'list',
  timeout: 20000,
  use: {
    baseURL,
    channel: process.env.CI ? undefined : 'chrome',
    locale: 'zh-CN',
    screenshot: 'only-on-failure'
  },
  webServer: {
    command: "../scripts/run --server.port=18081 --kaluli.database=" + testDb,
    url: baseURL + '/api/v1/health',
    reuseExistingServer: false,
    gracefulShutdown: { signal: 'SIGTERM', timeout: 5000 },
    timeout: 60000
  }
})
