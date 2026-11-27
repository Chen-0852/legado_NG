package io.legado.app.help.ai

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString
import okio.ByteString.Companion.decodeBase64
import splitties.init.appCtx
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 听书分镜绘图的出图客户端。
 *
 * 走 Agnes AI 的 OpenAI 风格文生图接口：
 *   POST {baseUrl}/images/generations
 *   { "model": "agnes-image-2.5-flash", "prompt": "...", "size": "1K", "ratio": "16:9" }
 * 返回值可能是 data[0].url 或 data[0].b64_json 两种形态，这里统一落成 ByteString。
 *
 * 注意：NG 自带的 AiCodexImages 只认 ChatGPT Codex 订阅，无法复用；
 * 这里是独立的通用 OpenAI 兼容出图链路，不要求任何订阅。
 */
internal object ReadAloudIllustrationClient {

    private const val MAX_IMAGE_BYTES = 32L * 1024 * 1024

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            // 文档建议 60s-360s，生图本身较慢
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** 出图失败的原因，用于在 UI 上给出可读提示。 */
    class IllustrationException(val userMessage: String, cause: Throwable? = null) :
        Exception(userMessage, cause)

    /**
     * 生成一张图并返回图片字节。
     */
    suspend fun generate(
        providerId: String,
        modelId: String,
        prompt: String,
        sizeTier: String,
        ratio: String,
    ): ByteString = withContext(Dispatchers.IO) {
        val provider = AiProviderStore.provider(providerId)
            ?: throw IllustrationException("未找到 provider：$providerId")
        if (!provider.enabled) {
            throw IllustrationException("provider 未启用：${provider.name}")
        }
        val apiKey = provider.apiKey.trim()
        if (apiKey.isBlank()) {
            throw IllustrationException("请先在 AI 设置中为 ${provider.name} 填写 API Key")
        }
        val endpoint = buildString {
            append(provider.baseUrl.trimEnd('/'))
            append("/images/generations")
        }
        val body = JsonObject().apply {
            addProperty("model", modelId)
            addProperty("prompt", prompt.trim())
            addProperty("size", sizeTier)
            addProperty("ratio", ratio)
            // 优先让服务端返回 URL；官方文档要求 response_format 放在 extra_body 内
            add("extra_body", JsonObject().apply {
                addProperty("response_format", "url")
            })
        }
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        val payload = try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllustrationException(
                        "出图请求失败 HTTP ${response.code}：${text.take(180)}"
                    )
                }
                text
            }
        } catch (e: IllustrationException) {
            throw e
        } catch (e: Exception) {
            throw IllustrationException("出图请求异常：${e.message}", e)
        }

        val json = runCatching { JsonParser.parseString(payload).asJsonObject }.getOrNull()
            ?: throw IllustrationException("出图返回不是合法 JSON")
        val data = json.arrayOrNull("data")?.firstOrNull()?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: throw IllustrationException("出图返回缺少 data 字段")

        val b64 = data.stringOrNull("b64_json")
        val url = data.stringOrNull("url")

        when {
            !b64.isNullOrBlank() -> b64.decodeBase64()
                ?: throw IllustrationException("出图 base64 解码失败")

            !url.isNullOrBlank() -> downloadImage(url)
                ?: throw IllustrationException("出图结果图片下载失败")

            else -> throw IllustrationException("出图返回既无 url 也无 b64_json")
        }
    }

    private fun downloadImage(url: String): ByteString? {
        val request = Request.Builder().url(url).get().build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                if (body.contentLength() > MAX_IMAGE_BYTES) return null
                ByteString.of(*body.bytes())
            }
        }.getOrNull()
    }

    /**
     * 把出图结果落盘到听书插图专用目录，返回文件路径。
     * 与 AI 对话的 ai-image-assets 分开，避免相互干扰。
     */
    fun saveToBookDir(bookKey: String, bytes: ByteString): File {
        val dir = bookDir(bookKey)
        check(dir.mkdirs() || dir.isDirectory)
        val file = File(dir, "${UUID.randomUUID()}.img")
        file.writeBytes(bytes.toByteArray())
        return file
    }

    /** 某本书已生成的数量，用于按章限额。 */
    fun countForBook(bookKey: String): Int = bookDir(bookKey).listFiles()?.size ?: 0

    fun bookDir(bookKey: String): File {
        val safeKey = bookKey.hashCode().toUInt().toString(16)
        return File(File(appCtx.filesDir, "read-aloud-illustrations"), safeKey)
    }
}
