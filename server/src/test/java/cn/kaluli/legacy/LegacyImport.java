package cn.kaluli.legacy;

import cn.kaluli.KaluliApplication;
import cn.kaluli.dto.Diary;
import cn.kaluli.entity.CheckIn;
import cn.kaluli.entity.Meal;
import cn.kaluli.service.*;
import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 仅供本机升级使用的 H2 离线导入工具。该工具与 H2 驱动均不进入运行包。
 */
@RequiredArgsConstructor
public class LegacyImport {
    private final IDiaryService diary;
    private final ICheckInService checkIns;
    private final ICaloriePlanService plans;
    private final IMealService meals;
    private final TransactionTemplate transaction;
    private final Validator validator;

    /**
     * 从环境变量读取备份路径，启动无网页服务的导入进程。
     *
     * @param args Java 入口参数，导入工具不从命令行接收凭据或备份路径
     */
    public static void main(String[] args) {
        String file = System.getenv("KALULI_H2_BACKUP");
        if (file == null) throw new IllegalArgumentException("Set KALULI_H2_BACKUP to an offline .mv.db copy");
        try (var app = new SpringApplicationBuilder(KaluliApplication.class, LegacyImport.class)
                .web(WebApplicationType.NONE).run()) {
            app.getBean(LegacyImport.class).importBackup(Path.of(file));
            System.out.println("H2 snapshot matches MySQL.");
        } catch (Exception failure) {
            // 只报告错误类型，避免异常详情泄露旧日记中的字段值。
            Throwable cause = failure;
            while (cause.getCause() != null) cause = cause.getCause();
            String kind = cause instanceof java.sql.SQLException sql
                    ? "SQLState " + sql.getSQLState() : cause.getClass().getSimpleName();
            throw new IllegalStateException("Import failed (" + kind + "). Check backup and target contents.");
        }
    }

    /**
     * 只读打开旧版 H2 副本，校验历史记录后在独立的 MySQL 事务中迁移。
     *
     * @param backup 已停止写入的 H2 备份文件，含 .mv.db 后缀
     * @throws IOException 备份或离线映射文件无法读取时抛出
     */
    void importBackup(Path backup) throws IOException {
        var path = backup.toRealPath().toString();
        if (!Files.isRegularFile(backup) || !path.endsWith(".mv.db") || path.contains(";")) {
            throw new IllegalArgumentException("Expected a local .mv.db backup");
        }
        String url = "jdbc:h2:file:" + path.substring(0, path.length() - ".mv.db".length())
                + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r;TRACE_LEVEL_FILE=0";
        // 0.1.0 直接连接本机文件，H2 实际使用空用户名和空密码。
        var db = new UnpooledDataSource("org.h2.Driver", url, "", "");
        var config = new Configuration(new Environment("legacy", new JdbcTransactionFactory(), db));
        String resource = "mapper/LegacyMapper.xml";
        try (var xml = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(xml, config, resource, config.getSqlFragments()).parse();
        }
        try (var session = new SqlSessionFactoryBuilder().build(config).openSession()) {
            var source = session.getMapper(LegacyMapper.class);
            var entries = source.meals();
            var expected = new Diary(source.days(), source.plans(),
                    entries.stream().map(LegacyMapper.Entry::summary).toList());
            expected.getPlans().forEach(this::validate);
            expected.getMeals().forEach(this::validate);
            transaction.executeWithoutResult(status -> copyOrVerify(expected, entries));
        }
    }

    /**
     * 按 v1 约束校验旧记录，遇到异常值时中止整批导入。
     *
     * @param value 待检查的计划或餐食数据
     */
    private void validate(Object value) {
        if (!validator.validate(value).isEmpty()) throw new IllegalArgumentException("Invalid legacy data");
    }

    /**
     * 向空库导入并逐项核对。目标已有记录时只校验，避免覆盖后续修改。
     *
     * @param expected 根据旧库生成的完整日记快照
     * @param entries 保留原创建时刻的旧餐食列表
     * @throws IllegalStateException 新旧快照或历史元数据不一致时抛出
     */
    private void copyOrVerify(Diary expected, List<LegacyMapper.Entry> entries) {
        var current = diary.read();
        // 目标库只要有一条业务记录就进入比对流程，禁止自动合并。
        if (current.getCheckIns().isEmpty() && current.getPlans().isEmpty() && current.getMeals().isEmpty()) {
            for (var date : expected.getCheckIns()) {
                var checkIn = new CheckIn();
                checkIn.setRecordedOn(date);
                checkIns.save(checkIn);
            }
            expected.getPlans().forEach(plans::savePlan);
            for (var entry : entries) {
                var row = new Meal();
                row.setMealUuid(entry.getUuid());
                row.setMealName(entry.getName());
                row.setMealDate(entry.getDay());
                row.setMealType(entry.getCategory().getCode());
                row.setTotalCalories(entry.getKcal());
                row.setSource(1);
                row.setFoodItems(List.of());
                row.setCreateTime(entry.getCreatedAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime());
                meals.save(row);
            }
        }
        if (checkIns.list().stream().anyMatch(day -> day.getCheckedAt() != null)) {
            throw new IllegalStateException("Different check-in metadata");
        }
        if (!expected.equals(diary.read())) throw new IllegalStateException("Different diary contents");
        var rows = meals.lambdaQuery().orderByAsc(Meal::getCreateTime, Meal::getMealUuid).list();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (!row.getCreateTime().toInstant(ZoneOffset.UTC).equals(entries.get(i).getCreatedAt().toInstant())
                    || row.getSource() != 1 || !row.getFoodItems().isEmpty()) {
                throw new IllegalStateException("Different meal metadata");
            }
        }
    }
}
