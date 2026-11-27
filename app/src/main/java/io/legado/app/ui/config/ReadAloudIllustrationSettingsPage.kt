package io.legado.app.ui.config

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.ReadAloudIllustrationConfig
import io.legado.app.ui.design.components.compose.NgSettingsItem
import io.legado.app.ui.design.components.compose.NgSettingsSectionLabel
import io.legado.app.ui.design.components.compose.NgSettingsTrailing

/**
 * 「听书 AI 绘图」设置页。
 *
 * 只暴露用户真正需要调的少数项，默认值已经能跑通（Agnes 天使用户图像免费）。
 */
@Composable
internal fun ReadAloudIllustrationSettingsPage(
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    var enabled by remember { mutableStateOf(ReadAloudIllustrationConfig.enabled) }
    var wifiOnly by remember { mutableStateOf(ReadAloudIllustrationConfig.wifiOnly) }
    var perChapter by remember { mutableIntStateOf(ReadAloudIllustrationConfig.perChapterLimit) }
    var interval by remember { mutableIntStateOf(ReadAloudIllustrationConfig.paragraphInterval) }
    var sizeTier by remember { mutableStateOf(ReadAloudIllustrationConfig.sizeTier) }
    var ratio by remember { mutableStateOf(ReadAloudIllustrationConfig.ratio) }
    var style by remember { mutableStateOf(ReadAloudIllustrationConfig.stylePrompt) }

    val sizeOptions = ReadAloudIllustrationConfig.sizeTiers
    val ratioOptions = ReadAloudIllustrationConfig.ratios

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        item {
            NgSettingsSectionLabel("总开关")
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_enable),
                summary = stringResource(R.string.read_aloud_illustration_enable_summary),
                trailing = NgSettingsTrailing.SWITCH,
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    ReadAloudIllustrationConfig.enabled = it
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_wifi_only),
                summary = stringResource(R.string.read_aloud_illustration_wifi_only_summary),
                trailing = NgSettingsTrailing.SWITCH,
                checked = wifiOnly,
                onCheckedChange = {
                    wifiOnly = it
                    ReadAloudIllustrationConfig.wifiOnly = it
                },
            )
        }

        item { NgSettingsSectionLabel("生成频率与数量") }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_per_chapter),
                value = perChapter.toString(),
                summary = stringResource(R.string.read_aloud_illustration_per_chapter_summary),
                onClick = {
                    val next = when (perChapter) {
                        2 -> 4
                        4 -> 6
                        6 -> 8
                        8 -> 10
                        10 -> 15
                        else -> 2
                    }
                    perChapter = next
                    ReadAloudIllustrationConfig.perChapterLimit = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_interval),
                value = interval.toString(),
                summary = stringResource(R.string.read_aloud_illustration_interval_summary),
                onClick = {
                    val next = when (interval) {
                        1 -> 2
                        2 -> 3
                        3 -> 5
                        5 -> 8
                        8 -> 10
                        else -> 1
                    }
                    interval = next
                    ReadAloudIllustrationConfig.paragraphInterval = next
                },
            )
        }

        item { NgSettingsSectionLabel("画面") }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_size),
                value = sizeTier,
                onClick = {
                    val next = sizeOptions[(sizeOptions.indexOf(sizeTier) + 1) % sizeOptions.size]
                    sizeTier = next
                    ReadAloudIllustrationConfig.sizeTier = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_ratio),
                value = ratio,
                onClick = {
                    val next = ratioOptions[(ratioOptions.indexOf(ratio) + 1) % ratioOptions.size]
                    ratio = next
                    ReadAloudIllustrationConfig.ratio = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_style),
                summary = style,
                summaryMaxLines = 2,
                onClick = {
                    // 依次轮换几套预设风格，避免引入额外输入界面
                    val next = nextStyle(style)
                    style = next
                    ReadAloudIllustrationConfig.stylePrompt = next
                },
            )
        }

        item { NgSettingsSectionLabel("出图模型") }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_provider),
                value = ReadAloudIllustrationConfig.providerId,
                summary = stringResource(R.string.read_aloud_illustration_provider_summary),
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_model),
                value = ReadAloudIllustrationConfig.modelId,
                summary = stringResource(R.string.read_aloud_illustration_model_summary),
                summaryMaxLines = 2,
            )
        }
    }
}

private val STYLE_PRESETS = listOf(
    "电影感写实插画，柔和光影，细腻质感，构图完整，无文字无边框",
    "国风水墨插画，留白意境，淡彩渲染，无文字无边框",
    "日系动漫赛璐璐风格，色彩明快，镜头感强，无文字无边框",
    "厚涂数字绘画，戏剧性明暗对比，氛围浓重，无文字无边框",
    "古典油画质感，暖色调，细腻笔触，无文字无边框",
)

private fun nextStyle(current: String): String {
    val index = STYLE_PRESETS.indexOf(current)
    return STYLE_PRESETS[(index + 1) % STYLE_PRESETS.size]
}
