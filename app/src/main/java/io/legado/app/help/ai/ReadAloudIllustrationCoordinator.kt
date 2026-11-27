package io.legado.app.help.ai

import io.legado.app.data.entities.Book
import io.legado.app.help.config.ReadAloudIllustrationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 听书 AI 分镜绘图的编排器。
 *
 * 出图单位是「分镜场景」而不是段落：分镜已经按语义把章节切成若干场景，
 * 每个场景自带标题、概要、出场人物与导演层上下文，是比原始段落更干净的构图素材。
 * 同一场景内的多个段落共用一张图。
 */
object ReadAloudIllustrationCoordinator {

    /** 一张已生成的场景插图；file 为 null 表示失败。 */
    data class Illustration(
        val chapterIndex: Int,
        val sceneIndex: Int,
        val prompt: String,
        val file: File?,
        val failed: Boolean = false,
    )

    private const val MAX_SUMMARY_CHARS = 160
    private const val MAX_CONTEXT_CHARS = 120
    private const val MAX_CONTEXT_LINES = 3

    private val cache = ConcurrentHashMap<String, Illustration>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val generatedPerChapter = ConcurrentHashMap<String, Int>()

    /** 清空内存缓存（切换书籍时调用）。 */
    fun reset() {
        cache.clear()
        inFlight.clear()
        generatedPerChapter.clear()
    }

    fun cached(bookKey: String, chapterIndex: Int, sceneIndex: Int): Illustration? =
        cache[key(bookKey, chapterIndex, sceneIndex)]

    /**
     * 判断该场景是否需要触发出图。
     */
    fun shouldTrigger(
        bookKey: String,
        chapterIndex: Int,
        sceneIndex: Int,
        sceneHasContent: Boolean,
    ): Boolean {
        val settings = ReadAloudIllustrationConfig.current()
        if (!settings.enabled) return false
        if (!sceneHasContent) return false
        if (sceneIndex < 0) return false

        val k = key(bookKey, chapterIndex, sceneIndex)
        if (cache.containsKey(k) || k in inFlight) return false

        val chapterKey = "$bookKey#$chapterIndex"
        val used = generatedPerChapter[chapterKey] ?: 0
        if (used >= settings.perChapterLimit) return false

        return true
    }

    /**
     * 为一个分镜场景生成插图。调用方应在后台协程中调用。
     *
     * @return 成功返回文件，失败返回 failed 标记（不抛异常）
     */
    suspend fun generate(
        book: Book,
        chapterIndex: Int,
        chapterTitle: String,
        sceneIndex: Int,
        scene: ScenePromptSource,
        fallbackText: String = "",
    ): Illustration = withContext(Dispatchers.IO) {
        val settings = ReadAloudIllustrationConfig.current()
        val bookKey = book.bookUrl
        val k = key(bookKey, chapterIndex, sceneIndex)
        if (!inFlight.add(k)) {
            return@withContext cache[k] ?: Illustration(
                chapterIndex = chapterIndex,
                sceneIndex = sceneIndex,
                prompt = "",
                file = null,
                failed = true,
            )
        }
        val prompt = buildScenePrompt(
            bookName = book.name,
            chapterTitle = chapterTitle,
            scene = scene,
            fallbackText = fallbackText,
            stylePrompt = settings.stylePrompt,
        )
        var result: Illustration
        try {
            val bytes = ReadAloudIllustrationClient.generate(
                providerId = settings.providerId,
                modelId = settings.modelId,
                prompt = prompt,
                sizeTier = settings.sizeTier,
                ratio = settings.ratio,
            )
            val file = ReadAloudIllustrationClient.saveToBookDir(
                bookKey = bookKey,
                bytes = bytes,
            )
            val chapterKey = "$bookKey#$chapterIndex"
            generatedPerChapter[chapterKey] = (generatedPerChapter[chapterKey] ?: 0) + 1
            result = Illustration(
                chapterIndex = chapterIndex,
                sceneIndex = sceneIndex,
                prompt = prompt,
                file = file,
            )
        } catch (e: Exception) {
            result = Illustration(
                chapterIndex = chapterIndex,
                sceneIndex = sceneIndex,
                prompt = prompt,
                file = null,
                failed = true,
            )
        } finally {
            inFlight.remove(k)
        }
        cache[k] = result
        result
    }

    /** 分镜场景中用于构图的信息。 */
    data class ScenePromptSource(
        val title: String = "",
        val summary: String = "",
        val characters: List<String> = emptyList(),
        val context: List<String> = emptyList(),
    )

    /**
     * 拼场景提示词。按 Agnes 推荐结构：
     * [主体] + [场景/环境] + [风格] + [光照] + [构图] + [质量要求]
     */
    internal fun buildScenePrompt(
        bookName: String,
        chapterTitle: String,
        scene: ScenePromptSource,
        fallbackText: String,
        stylePrompt: String,
    ): String {
        val summary = scene.summary
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_SUMMARY_CHARS)
            .ifBlank {
                fallbackText.replace(Regex("\\s+"), " ").trim().take(MAX_SUMMARY_CHARS)
            }
        val who = scene.characters
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
            .joinToString("、")
        val contextText = scene.context
            .filter { it.isNotBlank() }
            .take(MAX_CONTEXT_LINES)
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_CONTEXT_CHARS)

        return buildString {
            if (summary.isNotBlank()) append(summary)
            if (who.isNotBlank()) {
                if (isNotEmpty()) append("。")
                append("画面主体：").append(who)
            }
            if (contextText.isNotBlank()) {
                append("。氛围与动作：").append(contextText)
            }
            if (scene.title.isNotBlank()) {
                append("。场景：").append(scene.title.trim())
            }
            append("。出自《").append(bookName).append("》")
            if (chapterTitle.isNotBlank()) {
                append("「").append(chapterTitle).append("」")
            }
            append("的场景插画。")
            append(stylePrompt.ifBlank { "电影感写实插画，柔和光影，构图完整" })
            append("。画面中不要出现任何文字、字幕、水印或边框。")
        }
    }

    /** 从正文里粗略抽取可能的人名，用于提升提示词指向性。 */
    internal fun guessCharacterNames(
        paragraphText: String,
        knownCharacters: List<String>,
    ): List<String> = knownCharacters
        .filter { it.isNotBlank() && paragraphText.contains(it) }
        .distinct()

    private fun key(bookKey: String, chapterIndex: Int, sceneIndex: Int): String =
        "$bookKey#$chapterIndex#$sceneIndex"

    /** 删除某本书的全部插图缓存。 */
    fun clearBook(bookKey: String) {
        val safeKey = bookKey.hashCode().toUInt().toString(16)
        File(appCtx.filesDir, "read-aloud-illustrations/$safeKey").deleteRecursively()
        cache.keys.removeAll { it.startsWith("$bookKey#") }
        generatedPerChapter.keys.removeAll { it.startsWith("$bookKey#") }
    }
}
