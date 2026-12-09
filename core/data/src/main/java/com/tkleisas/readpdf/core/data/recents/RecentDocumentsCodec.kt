package com.tkleisas.readpdf.core.data.recents

import com.tkleisas.readpdf.core.data.model.RecentDocument
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class RecentDocumentsCodec(
    private val json: Json = DEFAULT_JSON,
) {
    fun decode(raw: String?): List<RecentDocument> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val file = json.decodeFromString<RecentDocumentsFile>(raw)
            if (file.version > CURRENT_VERSION) return emptyList()
            file.documents
                .asSequence()
                .mapNotNull { it.toDomainOrNull() }
                .distinctBy { it.uri }
                .toList()
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun encode(documents: List<RecentDocument>): String {
        return json.encodeToString(
            RecentDocumentsFile(
                version = CURRENT_VERSION,
                documents = documents.map { it.toDto() },
            ),
        )
    }

    private fun RecentDocumentDto.toDomainOrNull(): RecentDocument? {
        if (uri.isBlank() || displayName.isBlank() || pageCount < 0) return null
        val safePage = if (pageCount == 0) 0 else lastPageIndex.coerceIn(0, pageCount - 1)
        return RecentDocument(
            uri = uri,
            displayName = displayName,
            pageCount = pageCount,
            lastPageIndex = safePage,
            lastOpenedAtEpochMillis = lastOpenedAtEpochMillis,
        )
    }

    private fun RecentDocument.toDto() = RecentDocumentDto(
        uri = uri,
        displayName = displayName,
        pageCount = pageCount,
        lastPageIndex = lastPageIndex,
        lastOpenedAtEpochMillis = lastOpenedAtEpochMillis,
    )

    companion object {
        private const val CURRENT_VERSION = 1

        private val DEFAULT_JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

@Serializable
private data class RecentDocumentsFile(
    val version: Int = 1,
    val documents: List<RecentDocumentDto> = emptyList(),
)

@Serializable
private data class RecentDocumentDto(
    val uri: String,
    val displayName: String,
    val pageCount: Int,
    val lastPageIndex: Int,
    val lastOpenedAtEpochMillis: Long,
)
