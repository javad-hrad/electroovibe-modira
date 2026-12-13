package com.modira.app

import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Message

// Shim: expose Message.text for LocalLlm.kt token streaming
val Message.text: String
    get() {
        val sb = StringBuilder()
        for (c in contents.contents) {
            if (c is Content.Text) sb.append(c.text)
        }
        return sb.toString()
    }
