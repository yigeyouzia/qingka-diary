package cn.kaluli.agent;

import cn.kaluli.service.EstimateException;
import cn.kaluli.utils.MealImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用临时文件和内存合成图检查单图、批量选图及格式转换，不加载密钥或调用 Agent。
 */
class MealVisionBatchTest {
    @TempDir Path directory;

    @Test
    void selectsOnlyTheRequestedFileFromSixImages() throws IOException {
        for (int i = 1; i <= 6; i++) {
            Files.createFile(directory.resolve(i + ".jpg"));
        }
        assertThat(MealVisionIT.singleImage(directory, "4.jpg")).isEqualTo(directory.resolve("4.jpg"));
        assertThat(MealVisionIT.listImages(directory)).hasSize(6);
        assertThatThrownBy(() -> MealVisionIT.singleImage(directory, "7.jpg")).isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> MealVisionIT.singleImage(directory, "../1.jpg")).isInstanceOf(AssertionError.class);
    }

    @Test
    void ordersNumericNamesBeforeOtherImages() throws IOException {
        for (String name : List.of("午餐.jpg", "10.jpg", "2.JPEG", "1.JPG", "3.png")) {
            Files.createFile(directory.resolve(name));
        }
        assertThat(MealVisionIT.listImages(directory))
                .extracting(path -> path.getFileName().toString())
                .containsExactly("1.JPG", "2.JPEG", "3.png", "10.jpg", "午餐.jpg");
    }

    @Test
    void ignoresUnrelatedFilesAndSubdirectories() throws IOException {
        Files.createFile(directory.resolve("._1.jpg"));
        Files.createFile(directory.resolve("cover.txt"));
        Files.createFile(directory.resolve("3.jpg.txt"));
        Path nested = Files.createDirectory(directory.resolve("archive.jpg"));
        Files.createFile(nested.resolve("4.jpg"));
        assertThat(MealVisionIT.listImages(directory)).isEmpty();
    }

    @Test
    void localPngIsConvertedToJpegWhileHttpInputStaysJpegOnly() throws IOException {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB), "png", bytes);
        byte[] png = bytes.toByteArray();
        assertThat(MealImage.sanitize(new ByteArrayInputStream(png), "png"))
                .startsWith((byte) 0xff, (byte) 0xd8);
        assertThatThrownBy(() -> MealImage.sanitize(new ByteArrayInputStream(png)))
                .isInstanceOf(EstimateException.class).hasMessage("INVALID_IMAGE");
    }
}
