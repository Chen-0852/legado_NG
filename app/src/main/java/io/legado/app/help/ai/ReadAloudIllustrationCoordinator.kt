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
 * 职责：
 *  1. 判断当前段落是否应该出图（频率、限额、章节变化）
 *  2. 用「段落正文 + 章节标题 + 角色信息」拼出画面提示词
 *  3. 调 [ReadAloudIllustrationClient] 出图并落盘
 *  4. 按 (书, 章, 段落) 缓存结果，翻回原处不重复花钱
 *
 * 设计上刻意做成"失败静默"：任何异常都不影响朗读主流程，
 * 只让图片区域保留上一张或不显示。
 */
object ReadAloudIllustrationCoordinator {

    /** 一段正文生成的插图，file 为 null 表示正在生成中。 */
    data class Illustration(
        val chapterIndex: Int,
        val paragraphIndex: Int,
        val prompt: String,
        val file: File?,
        val failed: Boolean = false,
    )

    private const val MAX_PROMPT_SOURCE_CHARS = 180

    private val cache = ConcurrentHashMap<String, Illustration>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val generatedPerChapter = ConcurrentHashMap<String, Int>()

    /** 清空内存缓存（切换书籍时调用）。 */
    fun reset() {
        cache.clear()
        inFlight.clear()
        generatedPerChapter.clear()
    }

    fun cached(bookKey: String, chapterIndex: Int, paragraphIndex: Int): Illustration? =
        cache[key(bookKey, chapterIndex, paragraphIndex)]

    /**
     * 判断该段落是否需要触发出图。
     * 返回 true 时调用方应启动一次 [generate]。
     */
    fun shouldTrigger(
        bookKey: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        paragraphText: String,
    ): Boolean {
        val settings = ReadAloudIllustrationConfig.current()
        if (!settings.enabled) return false
        if (paragraphText.isBlank()) return false

        val k = key(bookKey, chapterIndex, paragraphIndex)
        if (cache.containsKey(k) || k in inFlight) return false

        // 控制频率：每 N 段触发一次
        if (paragraphIndex % settings.paragraphInterval != 0) return false

        // 控制额度：每章最多 N 张
        val chapterKey = "$bookKey#$chapterIndex"
        val used = generatedPerChapter[chapterKey] ?: 0
        if (used >= settings.perChapterLimit) return false

        return true
    }

    /**
     * 生成一张插图。调用方应在后台协程中调用本方法。
     *
     * @return 成功返回 [Illustration]，失败返回带 failed 标记的对象（不抛异常）
     */
    suspend fun generate(
        book: Book,
        chapterIndex: Int,
        chapterTitle: String,
        paragraphIndex: Int,
        paragraphText: String,
        characterNames: List<String>,
    ): Illustration = withContext(Dispatchers.IO) {
        val settings = ReadAloudIllustrationConfig.current()
        val bookKey = book.bookUrl
        val k = key(bookKey, chapterIndex, paragraphIndex)
        if (!inFlight.add(k)) {
            return@withContext cache[k] ?: Illustration(
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
                prompt = "",
                file = null,
                failed = true,
            )
        }
        val prompt = buildPrompt(
            bookName = book.name,
            chapterTitle = chapterTitle,
            paragraphText = paragraphText,
            characterNames = characterNames,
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
                paragraphIndex = paragraphIndex,
                prompt = prompt,
                file = file,
            )
        } catch (e: Exception) {
            result = Illustration(
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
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

    /**
     * 拼提示词。参考 Agnes 官方推荐结构：
     * [主体] + [场景/环境] + [风格] + [光照] + [构图] + [质量要求]
     */
    internal fun buildPrompt(
        bookName: String,
        chapterTitle: String,
        paragraphText: String,
        characterNames: List<String>,
        stylePrompt: String,
    ): String {
        val scene = paragraphText
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_PROMPT_SOURCE_CHARS)
        val who = characterNames
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString("、")
        return buildString {
            append(scene)
            if (who.isNotBlank()) {
                append("。画面主体：").append(who)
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

    private fun key(bookKey: String, chapterIndex: Int, paragraphIndex: Int): String =
        "$bookKey#$chapterIndex#$paragraphIndex"

    /** 删除某本书的全部插图缓存。 */
    fun clearBook(bookKey: String) {
        val safeKey = bookKey.hashCode().toUInt().toString(16)
        File(appCtx.filesDir, "read-aloud-illustrations/$safeKey").deleteRecursively()
        cache.keys.removeAll { it.startsWith("$bookKey#") }
        generatedPerChapter.keys.removeAll { it.startsWith("$bookKey#") }
    }
}
