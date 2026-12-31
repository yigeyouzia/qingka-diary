package cn.kaluli.agent;

import cn.kaluli.config.AgentScopeConfig;
import cn.kaluli.config.VisionProperties;
import cn.kaluli.utils.MealImage;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 在 IDEA 中分别运行单图或批量测试，每张有效图片独立请求一次百炼，可能按张计费。
 * 只加载网站的模型和校验配置，不启动 Web 服务或数据库。
 */
@EnabledIf(value = "hasImageDirectory", disabledReason = "请在 MealVisionIT 中填写 IMAGE_DIR")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        classes = {ConfigurationPropertiesAutoConfiguration.class, ValidationAutoConfiguration.class,
                VisionProperties.class, AgentScopeConfig.class},
        properties = "spring.config.import=optional:file:${user.home}/.config/kaluli/vision.env[.properties]")
class MealVisionIT {
    // 单图测试只改这里的文件名，例如 3.jpg。批量测试不使用这个值。
    private static final String SINGLE_IMAGE = "1.jpg";
    // 默认使用本测试旁的 images 文件夹。也可以改为本机绝对路径，留空跳过。
    private static final String IMAGE_DIR = "src/test/java/cn/kaluli/agent/images";
    private static final Set<String> SUFFIXES = Arrays.stream(ImageIO.getReaderFileSuffixes())
            .map(suffix -> suffix.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    private static final ObjectWriter JSON = JsonMapper.builder().build().writerWithDefaultPrettyPrinter();

    private Path directory;
    private final Set<Path> attempted = new HashSet<>();

    @Autowired(required = false)
    private MealVisionAgent mealVisionAgent;

    /**
     * 防止空路径被解释为当前工作目录。
     *
     * @return 已指定图片目录时为真
     */
    static boolean hasImageDirectory() {
        return !IMAGE_DIR.isBlank();
    }

    /**
     * 在仓库根目录和 server 模块下均可定位图片目录。两个测试共用同一个 Agent。
     */
    @BeforeAll
    void prepare() {
        Path server = Files.isRegularFile(Path.of("server/pom.xml")) ? Path.of("server") : Path.of("");
        directory = server.resolve(IMAGE_DIR).toAbsolutePath().normalize();
        assertTrue(Files.isDirectory(directory) && Files.isReadable(directory), "请检查 IMAGE_DIR 目录和读取权限");
        assertNotNull(mealVisionAgent, "请在环境变量或 ~/.config/kaluli/vision.env 中配置 DASHSCOPE_API_KEY");
    }

    /**
     * 只识别 SINGLE_IMAGE 指定的文件，不扫描目录或回退到其他图片。
     *
     * @throws IOException 图片读取失败
     */
    @Test
    void recognizeSingleImage() throws IOException {
        recognizeImage(singleImage(directory, SINGLE_IMAGE));
    }

    /**
     * 在指定目录中直接定位一张图片，拒绝绝对路径、跨目录访问和符号链接。
     *
     * @param directory 测试图片所在目录
     * @param filename 单张图片的文件名
     * @return 校验后的本地文件
     */
    static Path singleImage(Path directory, String filename) {
        var name = Path.of(filename);
        assertTrue(!name.isAbsolute() && name.getNameCount() == 1, "SINGLE_IMAGE 只填写文件名，例如 3.jpg");
        var file = directory.resolve(name);
        assertTrue(isImage(file), "请检查 SINGLE_IMAGE 指定的图片是否存在、格式是否支持");
        return file;
    }

    /**
     * 每张图片对应一个独立的 JUnit 用例，单张失败后继续执行后续图片。
     *
     * @return 按文件名排序、串行执行的识别用例
     * @throws IOException 无法读取图片目录
     */
    @TestFactory
    List<DynamicTest> recognizeAllImages() throws IOException {
        var images = listImages(directory);
        assertFalse(images.isEmpty(), "IMAGE_DIR 中没有可测试的图片");

        System.out.printf("待测图片共 %d 张，将按顺序逐张识别。%n", images.size());
        return images.stream()
                .map(path -> DynamicTest.dynamicTest(path.getFileName().toString(), () -> recognizeImage(path)))
                .toList();
    }

    /**
     * 只读取当前目录下的普通图片文件，跳过点开头的文件、符号链接和子目录。
     *
     * @param directory 待测图片目录
     * @return 数字编号在前、其他文件名在后的有序列表
     * @throws IOException 目录无法打开
     */
    static List<Path> listImages(Path directory) throws IOException {
        var order = Comparator.comparing(MealVisionIT::imageNumber, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(path -> path.getFileName().toString());
        try (var files = Files.list(directory)) {
            return files.filter(MealVisionIT::isImage).sorted(order).toList();
        }
    }

    private static boolean isImage(Path path) {
        String name = path.getFileName().toString();
        return !name.startsWith(".") && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                && SUFFIXES.contains(suffix(path));
    }

    private static String suffix(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 按整数比较编号，保证 2.jpg 排在 10.jpg 前。
     *
     * @param path 已筛选的图片文件
     * @return 不含扩展名的数字编号，非数字名称返回 null
     */
    private static BigInteger imageNumber(Path path) {
        String name = path.getFileName().toString();
        String stem = name.substring(0, name.lastIndexOf('.'));
        return stem.matches("[0-9]+") ? new BigInteger(stem) : null;
    }

    /**
     * 将图片清洗成 JPEG，再输出本次估算和调用耗时。运行整个类时同一文件只请求一次。
     *
     * @param path 当前测试用例的图片路径
     * @throws IOException 无法读取指定图片
     */
    private void recognizeImage(Path path) throws IOException {
        assumeTrue(attempted.add(path), "本轮已处理该图片，跳过重复请求");
        System.out.printf("%n正在测试 %s%n", path.getFileName());
        byte[] jpeg;
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            jpeg = MealImage.sanitize(input, suffix(path));
        }

        long start = System.nanoTime();
        var result = mealVisionAgent.estimate(jpeg);
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        assertFalse(result.getFoodItems().isEmpty());
        assertTrue(result.getAiTotalCalories() > 0);
        System.out.println(JSON.writeValueAsString(result));
        System.out.printf("%s 识别耗时 %d 毫秒%n", path.getFileName(), elapsed);
    }
}
