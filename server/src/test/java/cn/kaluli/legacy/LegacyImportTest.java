package cn.kaluli.legacy;

import cn.kaluli.MySqlTest;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.dto.PlanDTO;
import cn.kaluli.service.IDiaryService;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.assertj.core.api.Assertions.*;

/**
 * 用临时 H2 文件验证跨库导入、重复执行、冲突保护和事务回滚。
 */
@Import(LegacyImport.class)
class LegacyImportTest extends MySqlTest {
    @Autowired LegacyImport importer;
    @Autowired IDiaryService diary;
    @TempDir Path directory;

    /**
     * 按指定合成样本生成与旧版登录方式一致的 H2 副本。
     *
     * @param fixture 测试数据文件名
     * @return 临时 H2 文件的完整路径
     */
    private Path backup(String fixture) {
        var db = new DriverManagerDataSource("jdbc:h2:file:" + directory.resolve("legacy"), "", "");
        new ResourceDatabasePopulator(new ClassPathResource("legacy/schema.sql"),
                new ClassPathResource("legacy/" + fixture)).execute(db);
        return directory.resolve("legacy.mv.db");
    }

    @Test void importsOnceAndRefusesToOverwriteLaterChanges() throws Exception {
        var file = backup("sample.sql");
        importer.importBackup(file);
        importer.importBackup(file);
        var snapshot = diary.read();
        assertThat(snapshot.getCheckIns()).containsExactly(LocalDate.of(2024, 2, 29));
        assertThat(checkIns.list().getFirst().getCheckedAt()).isNull();
        assertThat(snapshot.getPlans()).extracting(PlanDTO::getTarget).containsExactly(1800, 2100);
        assertThat(snapshot.getMeals()).extracting(MealDTO::getKcal).containsExactly(210, 315);
        assertThat(meals.list()).extracting(m -> m.getCreateTime())
                .contains(LocalDateTime.parse("2024-02-28T17:00:00.123456"));
        var first = snapshot.getMeals().getFirst();
        first.setKcal(500);
        diary.saveMeal(first);
        assertThatThrownBy(() -> importer.importBackup(file)).isInstanceOf(IllegalStateException.class);
        assertThat(diary.read().getMeals().getFirst().getKcal()).isEqualTo(500);
    }

    @Test void failedMealRollsBackPreviouslyInsertedPlanAndCheckIn() {
        var file = backup("invalid.sql");
        assertThatThrownBy(() -> importer.importBackup(file)).isInstanceOf(DataAccessException.class);
        assertThat(checkIns.count() + plans.count() + meals.count()).isZero();
    }
}
