import test from 'node:test'
import assert from 'node:assert/strict'
import { businessDay, offset, planAt, streak, total, demoDiary } from '../src/diary.ts'

test('Shanghai midnight, leap day and New Year', () => {
  assert.equal(businessDay(new Date('2026-12-31T15:59:59Z')), '2026-12-31')
  assert.equal(businessDay(new Date('2026-12-31T16:00:00Z')), '2027-01-01')
  assert.equal(offset('2028-03-01', -1), '2028-02-29')
  assert.equal(offset('2027-01-01', -1), '2026-12-31')
})

test('streak includes yesterday until midnight, ignores duplicates and stops at a gap', () => {
  const days = ['2026-12-28','2026-12-30','2026-12-31','2026-12-31']
  assert.equal(streak(days,'2027-01-01'), 2)
  assert.equal(streak(days,'2027-01-02'), 0)
  assert.equal(streak([...days,'2027-01-01'],'2027-01-01'), 3)
})

test('plan lookup is by effective date, independent of ordering', () => {
  const oldPlan = demoDiary('2027-01-01').plans[0]
  const plans = [{ ...oldPlan, date: '2027-01-01', target: 2000 }, oldPlan]
  assert.equal(planAt(plans, '2026-11-01'), undefined)
  assert.equal(planAt(plans, '2026-12-31')?.target, 1800)
  assert.equal(planAt(plans, '2027-01-01')?.target, 2000)
  assert.equal(planAt(plans, '2028-01-01')?.target, 2000)
})

test('today includes only the current date', () => {
  const day = '2027-01-01'
  const data = demoDiary(day)
  assert.equal(total(data.meals.filter(m => m.date === day)), 1020)
  assert.equal(streak(data.checkIns, day), 6)
  assert.equal(total([]), 0)
})
