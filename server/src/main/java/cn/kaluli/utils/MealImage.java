package cn.kaluli.utils;

import cn.kaluli.service.EstimateException;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.http.HttpStatus;

/**
 * 在内存中检查并重新编码餐食图，仅把缩放后的像素交给模型。
 */
public final class MealImage {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int MAX_EDGE = 1600;

    private MealImage() {}

    /**
     * 限制请求体和解码像素，重新绘制后去除 EXIF、原文件名和附加数据。
     *
     * @param input 用户提交的 JPEG 数据流
     * @return 适合发往模型的 JPEG 字节
     * @throws EstimateException 图片无效、超过大小或像素限制
     */
    public static byte[] sanitize(InputStream input) {
        return sanitize(input, "jpg");
    }

    /**
     * 按指定格式解码首帧，沿用图片大小与像素限制，统一输出去除元数据的 JPEG。
     * HTTP 入口固定使用 JPEG，本地图片测试可以指定其他 ImageIO 支持的扩展名。
     *
     * @param input 图片输入流
     * @param suffix 不含点号的图片扩展名
     * @return 适合发往模型的 JPEG 字节
     * @throws EstimateException 格式不支持、图片无效或超过限制
     */
    public static byte[] sanitize(InputStream input, String suffix) {
        try {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new EstimateException(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_TOO_LARGE");
            try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReadersBySuffix(suffix);
                if (!readers.hasNext()) throw new IOException();
                var reader = readers.next();
                try {
                    reader.setInput(stream, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (Math.min(width, height) < 16) throw new IOException();
                    if ((long) width * height > 16_000_000 || Math.max(width, height) > 8192) {
                        throw new EstimateException(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_TOO_LARGE");
                    }
                    return redraw(reader.read(0));
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new EstimateException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE");
        }
    }

    /**
     * 按原比例缩放并写入内存，避免 ImageIO 使用磁盘缓存。
     *
     * @param source 已解码的图片
     * @return 不含原始元数据的 JPEG 字节
     * @throws IOException 图片无法编码
     */
    private static byte[] redraw(BufferedImage source) throws IOException {
        double ratio = Math.min(1.0, (double) MAX_EDGE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * ratio));
        int height = Math.max(1, (int) Math.round(source.getHeight() * ratio));
        var clean = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = clean.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        var bytes = new ByteArrayOutputStream();
        try (var stream = new MemoryCacheImageOutputStream(bytes)) {
            if (!ImageIO.write(clean, "jpeg", stream)) throw new IOException();
        }
        return bytes.toByteArray();
    }
}
