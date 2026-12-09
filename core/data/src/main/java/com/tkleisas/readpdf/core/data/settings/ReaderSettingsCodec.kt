package com.tkleisas.readpdf.core.data.settings

import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class ReaderSettingsCodec(
    private val json: Json = DEFAULT_JSON,
) {
    fun decode(raw: String?): ReaderSettings {
        if (raw.isNullOrBlank()) return ReaderSettings()
        return try {
            val dto = json.decodeFromString<ReaderSettingsDto>(raw)
            if (dto.version > CURRENT_VERSION) return ReaderSettings()
            ReaderSettings(
                readerMode = when (dto.readerMode) {
                    ReaderMode.PAGED.name -> ReaderMode.PAGED
                    else -> ReaderMode.CONTINUOUS
                },
                keepScreenOn = dto.keepScreenOn,
                invertPageColors = dto.invertPageColors,
                showTabletThumbnailRail = dto.showTabletThumbnailRail,
            )
        } catch (_: SerializationException) {
            ReaderSettings()
        } catch (_: IllegalArgumentException) {
            ReaderSettings()
        }
    }

    fun encode(settings: ReaderSettings): String {
        return json.encodeToString(
            ReaderSettingsDto(
                version = CURRENT_VERSION,
                readerMode = settings.readerMode.name,
                keepScreenOn = settings.keepScreenOn,
                invertPageColors = settings.invertPageColors,
                showTabletThumbnailRail = settings.showTabletThumbnailRail,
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
private data class ReaderSettingsDto(
    val version: Int = 1,
    val readerMode: String = ReaderMode.CONTINUOUS.name,
    val keepScreenOn: Boolean = false,
    val invertPageColors: Boolean = false,
    val showTabletThumbnailRail: Boolean = true,
)
