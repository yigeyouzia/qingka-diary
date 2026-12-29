INSERT INTO check_ins VALUES ('2024-02-29');
INSERT INTO plans VALUES ('2024-02-29', 'gain', 2000, NULL, NULL);
-- 前两条写入成功后触发 MySQL 日期约束，验证整个事务回滚。
INSERT INTO meals (id, recorded_on, category, name, kcal)
VALUES ('770cdcb1-b227-4b79-8eac-f5f095650820', '1899-12-31', 'snack', '无效日期示例', 50);
