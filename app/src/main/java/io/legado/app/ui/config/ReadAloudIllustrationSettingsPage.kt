package io.legado.app.ui.config

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.ai.AiDefaultProviders
import io.legado.app.help.ai.AiProviderStore
import io.legado.app.help.config.ReadAloudIllustrationConfig
import io.legado.app.ui.design.components.NgSettingsTrailing
import io.legado.app.ui.design.components.compose.NgSettingsItem
import io.legado.app.ui.design.components.compose.NgSettingsSectionLabel

/**
 * 「听书 AI 绘图」设置页。
 *
 * 交互约定：可选项使用 CHEVRON + 当前值显示，点击循环切换；
 * 出图模型提供实际可枚举的候选列表。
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
    var providerId by remember { mutableStateOf(ReadAloudIllustrationConfig.providerId) }
    var modelId by remember { mutableStateOf(ReadAloudIllustrationConfig.modelId) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }

    val sizeOptions = ReadAloudIllustrationConfig.sizeTiers
    val ratioOptions = ReadAloudIllustrationConfig.ratios
    val providerOptions = remember { availableImageProviders() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { NgSettingsSectionLabel(stringResource(R.string.read_aloud_illustration_section_switch)) }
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

        item { NgSettingsSectionLabel(stringResource(R.string.read_aloud_illustration_section_freq)) }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_per_chapter),
                summary = stringResource(R.string.read_aloud_illustration_per_chapter_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = stringResource(R.string.read_aloud_illustration_count_unit, perChapter),
                onClick = {
                    val next = nextOf(PER_CHAPTER_STEPS, perChapter)
                    perChapter = next
                    ReadAloudIllustrationConfig.perChapterLimit = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_interval),
                summary = stringResource(R.string.read_aloud_illustration_interval_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = stringResource(R.string.read_aloud_illustration_paragraph_unit, interval),
                onClick = {
                    val next = nextOf(INTERVAL_STEPS, interval)
                    interval = next
                    ReadAloudIllustrationConfig.paragraphInterval = next
                },
            )
        }

        item { NgSettingsSectionLabel(stringResource(R.string.read_aloud_illustration_section_image)) }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_ratio),
                summary = stringResource(R.string.read_aloud_illustration_ratio_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = ratio,
                onClick = {
                    val next = nextOf(ratioOptions, ratio)
                    ratio = next
                    ReadAloudIllustrationConfig.ratio = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_size),
                summary = stringResource(R.string.read_aloud_illustration_size_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = sizeTier,
                onClick = {
                    val next = nextOf(sizeOptions, sizeTier)
                    sizeTier = next
                    ReadAloudIllustrationConfig.sizeTier = next
                },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_style),
                summary = style,
                summaryMaxLines = 2,
                trailing = NgSettingsTrailing.VALUE,
                value = stringResource(R.string.read_aloud_illustration_style_value),
                onClick = {
                    val next = nextOf(STYLE_PRESETS, style)
                    style = next
                    ReadAloudIllustrationConfig.stylePrompt = next
                },
            )
        }

        item { NgSettingsSectionLabel(stringResource(R.string.read_aloud_illustration_section_model)) }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_provider),
                summary = stringResource(R.string.read_aloud_illustration_provider_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = providerLabel(providerId),
                onClick = { showProviderPicker = true },
            )
        }
        item {
            NgSettingsItem(
                title = stringResource(R.string.read_aloud_illustration_model),
                summary = stringResource(R.string.read_aloud_illustration_model_summary),
                trailing = NgSettingsTrailing.VALUE,
                value = modelId,
                onClick = { showModelPicker = true },
            )
        }
    }

    if (showProviderPicker) {
        OptionPickerDialog(
            title = stringResource(R.string.read_aloud_illustration_provider),
            options = providerOptions.map { it.first to it.second },
            selected = providerId,
            onDismiss = { showProviderPicker = false },
            onSelect = {
                providerId = it
                ReadAloudIllustrationConfig.providerId = it
                showProviderPicker = false
            },
        )
    }
    if (showModelPicker) {
        OptionPickerDialog(
            title = stringResource(R.string.read_aloud_illustration_model),
            options = MODEL_CANDIDATES.map { it to it },
            selected = modelId,
            onDismiss = { showModelPicker = false },
            onSelect = {
                modelId = it
                ReadAloudIllustrationConfig.modelId = it
                showModelPicker = false
            },
        )
    }
}

/** 通用单选弹窗。 */
@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(id) }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = id == selected, onClick = { onSelect(id) })
                        Text(
                            text = label,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

private val PER_CHAPTER_STEPS = listOf(2, 4, 6, 8, 10, 15, 20, 30)
private val INTERVAL_STEPS = listOf(1, 2, 3, 5, 8, 10, 15, 20)

/** Agnes 官方支持的图像模型；如需其它厂商可在此追加。 */
private val MODEL_CANDIDATES = listOf(
    "agnes-image-2.5-flash",
    "agnes-image-2.1-flash",
    "agnes-image-2.0-flash",
)

private val STYLE_PRESETS = listOf(
    "电影感写实插画，柔和光影，细腻质感，构图完整，无文字无边框",
    "国风水墨插画，留白意境，淡彩渲染，无文字无边框",
    "日系动漫赛璐璐风格，色彩明快，镜头感强，无文字无边框",
    "厚涂数字绘画，戏剧性明暗对比，氛围浓重，无文字无边框",
    "古典油画质感，暖色调，细腻笔触，无文字无边框",
)

/** 循环取下一个值，找不到当前位置时回到首项。 */
private fun <T> nextOf(list: List<T>, current: T): T {
    if (list.isEmpty()) return current
    val index = list.indexOf(current)
    return list[(index + 1) % list.size]
}

/** 当前已启用且配置了 Key 的供应商，供循环切换。 */
private fun availableImageProviders(): List<Pair<String, String>> = runCatching {
    AiProviderStore.providers()
        .filter { it.enabled && it.apiKey.isNotBlank() }
        .map { it.id to it.name }
        .ifEmpty { listOf(AiDefaultProviders.AGNES_ID to "Agnes AI") }
}.getOrDefault(listOf(AiDefaultProviders.AGNES_ID to "Agnes AI"))

private fun providerLabel(id: String): String = runCatching {
    AiProviderStore.provider(id)?.name ?: id
}.getOrDefault(id)

