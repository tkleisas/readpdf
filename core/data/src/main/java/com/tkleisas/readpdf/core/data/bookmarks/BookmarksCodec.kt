package com.tkleisas.readpdf.core.data.bookmarks

import com.tkleisas.readpdf.core.data.model.PageBookmark
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class BookmarksCodec(
    private val json: Json = DEFAULT_JSON,
) {
    fun decode(raw: String?): List<PageBookmark> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val file = json.decodeFromString<BookmarksFile>(raw)
            if (file.version > CURRENT_VERSION) return emptyList()
            file.bookmarks
                .asSequence()
                .filter { it.documentUri.isNotBlank() && it.pageIndex >= 0 }
                .map { bookmark ->
                    PageBookmark(
                        documentUri = bookmark.documentUri,
                        pageIndex = bookmark.pageIndex,
                        createdAtEpochMillis = bookmark.createdAtEpochMillis,
                    )
                }
                .distinctBy { it.documentUri to it.pageIndex }
                .sortedWith(compareBy({ it.documentUri }, { it.pageIndex }))
                .toList()
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun encode(bookmarks: List<PageBookmark>): String {
        return json.encodeToString(
            BookmarksFile(
                version = CURRENT_VERSION,
                bookmarks = bookmarks.map {
                    BookmarkDto(
                        documentUri = it.documentUri,
                        pageIndex = it.pageIndex,
                        createdAtEpochMillis = it.createdAtEpochMillis,
                    )
                },
            ),
        )
    }

    companion object {
        private const val CURRENT_VERSION = 1

        private val DEFAULT_JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

@Serializable
private data class BookmarksFile(
    val version: Int = 1,
    val bookmarks: List<BookmarkDto> = emptyList(),
)

@Serializable
private data class BookmarkDto(
    val documentUri: String,
    val pageIndex: Int,
    val createdAtEpochMillis: Long,
)
