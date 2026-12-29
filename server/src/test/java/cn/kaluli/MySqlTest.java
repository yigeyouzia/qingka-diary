package cn.kaluli;

import cn.kaluli.service.*;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MySQL 集成测试基类，限定测试只能使用本次创建的随机库。
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class MySqlTest {
    @Autowired protected ICheckInService checkIns;
    @Autowired protected ICaloriePlanService plans;
    @Autowired protected IMealService meals;
    @Autowired private DataSource dataSource;

    /**
     * 在应用上下文创建前检查临时库名，防止回退到业务库。
     *
     * @param registry Spring 测试属性注册表
     */
    @DynamicPropertySource
    static void testDatabase(DynamicPropertyRegistry registry) {
        String name = System.getenv("KALULI_TEST_DB");
        if (name == null || !name.matches("kaluli_test_[0-9a-f]{20}")) {
            throw new IllegalStateException("Use ./scripts/maven test to create an isolated MySQL schema");
        }
        registry.add("kaluli.database", () -> name);
    }

    /**
     * 检查连接实际使用的库名与当前进程分配的临时库名一致。
     *
     * @throws SQLException 无法读取当前连接的库名时抛出
     */
    @BeforeEach
    void verifySchema() throws SQLException {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getCatalog()).isEqualTo(System.getenv("KALULI_TEST_DB"));
        }
    }

    /**
     * 再次核实临时库身份，再清理本条用例写入的业务数据。
     *
     * @throws SQLException 无法确认测试库时停止清理
     */
    @AfterEach
    void resetTestSchema() throws SQLException {
        verifySchema();
        meals.remove(Wrappers.emptyWrapper());
        plans.remove(Wrappers.emptyWrapper());
        checkIns.remove(Wrappers.emptyWrapper());
    }
}
