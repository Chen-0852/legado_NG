package io.legado.app.help.config

import io.legado.app.constant.PreferKey
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import splitties.init.appCtx

/**
 * 听书 AI 分镜绘图的配置。
 *
 * 复用 Agnes AI（App 内置 provider，天使用户图像模型免费）作为出图后端，
 * 通过标准的 OpenAI 风格 /v1/images/generations 接口出图。
 */
data class ReadAloudIllustrationSettings(
    val enabled: Boolean = false,
    val providerId: String = "agnes",
    val modelId: String = "agnes-image-2.5-flash",
    /** 每章最多生成几张图，0 表示不限制（不推荐）。 */
    val perChapterLimit: Int = 6,
    /** 每隔多少段触发一次检查，用于控制生成频率。 */
    val paragraphInterval: Int = 3,
    /** 输出尺寸档位：1K/2K/3K/4K。 */
    val sizeTier: String = "1K",
    /** 输出宽高比。 */
    val ratio: String = "16:9",
    /** 是否只允许在 WiFi 下生成。 */
    val wifiOnly: Boolean = true,
    /** 生成时用来构建提示词的风格后缀。 */
    val stylePrompt: String = "",
)

object ReadAloudIllustrationConfig {

    private val SIZE_TIERS: List<String> = listOf("1K", "2K", "3K", "4K")
    private val RATIOS: List<String> = listOf("16:9", "9:16", "1:1", "4:3", "3:4", "3:2", "2:3", "21:9")
    private const val DEFAULT_STYLE = "电影感写实插画，柔和光影，细腻质感，构图完整，无文字无边框"

    var enabled: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.readAloudIllustrationEnabled, false)
        set(value) = appCtx.putPrefBoolean(PreferKey.readAloudIllustrationEnabled, value)

    var providerId: String
        get() = appCtx.getPrefString(PreferKey.readAloudIllustrationProvider, "agnes")
            ?.takeIf { it.isNotBlank() } ?: "agnes"
        set(value) = appCtx.putPrefString(PreferKey.readAloudIllustrationProvider, value)

    var modelId: String
        get() = appCtx.getPrefString(PreferKey.readAloudIllustrationModel, "agnes-image-2.5-flash")
            ?.takeIf { it.isNotBlank() } ?: "agnes-image-2.5-flash"
        set(value) = appCtx.putPrefString(PreferKey.readAloudIllustrationModel, value)

    var perChapterLimit: Int
        get() = appCtx.getPrefInt(PreferKey.readAloudIllustrationPerChapterLimit, 6).coerceIn(1, 30)
        set(value) = appCtx.putPrefInt(PreferKey.readAloudIllustrationPerChapterLimit, value.coerceIn(1, 30))

    var paragraphInterval: Int
        get() = appCtx.getPrefInt(PreferKey.readAloudIllustrationParagraphInterval, 3).coerceIn(1, 20)
        set(value) = appCtx.putPrefInt(PreferKey.readAloudIllustrationParagraphInterval, value.coerceIn(1, 20))

    var sizeTier: String
        get() = appCtx.getPrefString(PreferKey.readAloudIllustrationSizeTier, "1K")
            ?.takeIf { it in SIZE_TIERS } ?: "1K"
        set(value) = appCtx.putPrefString(PreferKey.readAloudIllustrationSizeTier, value)

    var ratio: String
        get() = appCtx.getPrefString(PreferKey.readAloudIllustrationRatio, "16:9")
            ?.takeIf { it in RATIOS } ?: "16:9"
        set(value) = appCtx.putPrefString(PreferKey.readAloudIllustrationRatio, value)

    var wifiOnly: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.readAloudIllustrationWifiOnly, true)
        set(value) = appCtx.putPrefBoolean(PreferKey.readAloudIllustrationWifiOnly, value)

    var stylePrompt: String
        get() = appCtx.getPrefString(PreferKey.readAloudIllustrationStylePrompt, "")
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_STYLE
        set(value) = appCtx.putPrefString(PreferKey.readAloudIllustrationStylePrompt, value)

    val sizeTiers: List<String> get() = SIZE_TIERS
    val ratios: List<String> get() = RATIOS

    fun current() = ReadAloudIllustrationSettings(
        enabled = enabled,
        providerId = providerId,
        modelId = modelId,
        perChapterLimit = perChapterLimit,
        paragraphInterval = paragraphInterval,
        sizeTier = sizeTier,
        ratio = ratio,
        wifiOnly = wifiOnly,
        stylePrompt = stylePrompt,
    )

}
