package cn.kaluli.utils;

import cn.kaluli.agent.prompt.MealVisionPrompt;
import io.agentscope.core.message.*;
import java.util.Base64;

/**
 * 封装已处理的餐食照片，仅构造 AgentScope 消息。
 */
public final class MealPhotoMessage {
    private MealPhotoMessage() {}

    /**
     * 在已获得用户同意、校验图片并移除元数据后构造图文消息。
     *
     * @param jpeg 完成预处理的 JPEG 字节
     * @return 尚未发送给模型的图文消息
     */
    public static Msg fromSanitizedJpeg(byte[] jpeg) {
        var source = Base64Source.builder()
                .mediaType("image/jpeg")
                .data(Base64.getEncoder().encodeToString(jpeg))
                .build();
        return Msg
            .builder()
            .name("user")
            .role(MsgRole.USER)
            .content(
                TextBlock.builder().text(MealVisionPrompt.INSTRUCTIONS).build(),
                ImageBlock.builder().source(source).build())
            .build();
    }
}
