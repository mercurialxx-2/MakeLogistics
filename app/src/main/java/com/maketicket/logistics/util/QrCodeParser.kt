package com.maketicket.logistics.util

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Extrae el identificador único (serial o ID) de un código QR escaneado.
 * Soporta:
 * - Texto plano: "TK08863-001", "3367", "HA21FJ64"
 * - URLs con segmento final: "https://administrador.maketicket.com.ve/qr/TK08863-001"
 * - URLs con barra final: "https://maketicket.com.ve/items/3367/"
 * - URLs con query params: "https://maketicket.com.ve/scan?codigo=TK08863-001"
 */
object QrCodeParser {

    private val queryKeys = listOf("codigo", "code", "serial", "id", "qr", "item")

    fun extractCode(rawQr: String): String {
        val trimmed = rawQr.trim()
        if (trimmed.isEmpty()) return ""

        // Soporte básico para payloads JSON simples como {"serial":"TK08863-001"}
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val jsonRegex = Regex("\"(?:serial|codigo|code|id)\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
            jsonRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()?.let {
                if (it.isNotEmpty()) return it
            }
        }

        // Si parece URL, extraemos parámetro conocido o último segmento del path
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            runCatching {
                val uri = URI(trimmed)
                val query = uri.rawQuery
                if (!query.isNullOrBlank()) {
                    val params = query.split("&").mapNotNull { pair ->
                        val idx = pair.indexOf('=')
                        if (idx > 0) {
                            val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                            val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                            k.lowercase() to v.trim()
                        } else null
                    }.toMap()

                    for (key in queryKeys) {
                        val value = params[key]
                        if (!value.isNullOrBlank()) return value
                    }
                }

                val pathSegments = uri.path
                    ?.split('/')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()

                if (pathSegments.isNotEmpty()) {
                    return URLDecoder.decode(pathSegments.last(), StandardCharsets.UTF_8.name()).trim()
                }
            }
        }

        // Limpieza de barras finales en cadenas tipo "items/TK08863-001/"
        val cleaned = trimmed.trimEnd('/')
        if (cleaned.contains('/')) {
            return cleaned.substringAfterLast('/').trim()
        }

        return cleaned
    }
}
