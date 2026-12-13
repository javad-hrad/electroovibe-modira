package com.modira.app

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.File

/** Real on-device LiteRT-LM inference. Model weights stay inside app-private storage. */
object LocalLlm {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null
    private val lock = Any()

    @JvmStatic
    fun isReady(context: Context): Boolean {
        val file = File(context.filesDir, "ai_models/${AiModelDownloader.MODEL_FILE}")
        return file.isFile && file.length() == 584417280L
    }

    @JvmStatic
    fun generate(context: Context, prompt: String, callback: AiResponseCallback) {
        scope.launch {
            try {
                val activeConversation = synchronized(lock) {
                    if (engine == null) {
                        val model = File(context.applicationContext.filesDir, "ai_models/${AiModelDownloader.MODEL_FILE}")
                        require(model.isFile && model.length() == 584417280L) { "مدل آفلاین نصب نیست یا فایل آن ناقص است." }
                        val created = Engine(EngineConfig(modelPath = model.absolutePath, backend = Backend.CPU(), cacheDir = context.cacheDir.absolutePath))
                        created.initialize()
                        engine = created
                    }
                    if (conversation == null) {
                        conversation = engine!!.createConversation(
                            ConversationConfig(
                                systemInstruction = Contents.of(
                                    "You are MODIRA, a concise personal planning assistant. Understand Persian colloquial language and English. " +
                                    "Answer in the user's language. For ordinary conversation, prefix your answer with CHAT:. " +
                                    "For schedule creation, output ONLY CREATE_PLAN followed by one line per activity: JalaliYear/JalaliMonth/JalaliDay | HH:mm | HH:mm | title. " +
                                    "Use the supplied current Jalali date to resolve relative dates. If date or time is missing, output QUESTION: followed by one concise question. " +
                                    "For a delete request, output only DELETE_RANGE: JalaliStartDate|JalaliEndDate using YYYY/MM/DD. Never claim that data was deleted or saved. " +
                                    "All destructive operations require the user's explicit confirmation in MODIRA."
                                )
                            )
                        )
                    }
                    conversation!!
                }
                activeConversation.sendMessageAsync(prompt)
                    .collect { message -> callback.onToken(message.text) }
                callback.onComplete()
            } catch (t: Throwable) {
                callback.onError(t.message ?: t.toString())
            }
        }
    }

    @JvmStatic
    fun close() {
        synchronized(lock) {
            try { conversation?.close() } catch (_: Exception) {}
            try { engine?.close() } catch (_: Exception) {}
            conversation = null
            engine = null
        }
    }
}
