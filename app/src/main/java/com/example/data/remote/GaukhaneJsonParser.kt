package com.example.data.remote

import com.example.data.local.GaukhaneKathaEntity
import com.example.data.model.StableIdGenerator
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import okio.Buffer

data class GaukhaneKathaDto(
    val question: String = "",
    val answer: String = ""
)

data class GaukhaneParseReport(
    val riddles: List<GaukhaneKathaEntity>,
    val rejectedCount: Int
)

class GaukhaneJsonParser {
    private val itemAdapter: JsonAdapter<GaukhaneKathaDto> =
        RemoteNetworkClient.moshi.adapter(GaukhaneKathaDto::class.java)

    fun parse(
        jsonString: String,
        bookmarkedIds: Set<String> = emptySet()
    ): Result<GaukhaneParseReport> = runCatching {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) {
            throw IllegalStateException("Empty Gaukhane Katha JSON")
        }

        val buffer = Buffer().writeUtf8(trimmed)
        val reader = JsonReader.of(buffer)
        if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
            throw IllegalStateException("Expected top-level JSON array for Gaukhane Katha")
        }

        val seenIds = HashSet<String>()
        val result = mutableListOf<GaukhaneKathaEntity>()
        var rejected = 0

        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                reader.skipValue()
                rejected++
                continue
            }

            val dto = try {
                itemAdapter.fromJson(reader)
            } catch (_: Exception) {
                // Ensure reader advances past any partially-consumed object if needed
                runCatching {
                    while (reader.peek() != JsonReader.Token.END_OBJECT &&
                        reader.peek() != JsonReader.Token.END_ARRAY &&
                        reader.peek() != JsonReader.Token.END_DOCUMENT
                    ) {
                        reader.skipValue()
                    }
                    if (reader.peek() == JsonReader.Token.END_OBJECT) {
                        reader.endObject()
                    }
                }
                null
            }

            if (dto == null) {
                rejected++
                continue
            }

            val question = dto.question.trim()
            val answer = dto.answer.trim()
            if (question.isEmpty() || answer.isEmpty()) {
                rejected++
                continue
            }

            val id = StableIdGenerator.riddleId(question)
            if (!seenIds.add(id)) {
                rejected++
                continue
            }

            result.add(
                GaukhaneKathaEntity(
                    id = id,
                    question = question,
                    answer = answer,
                    isBookmarked = bookmarkedIds.contains(id)
                )
            )
        }
        reader.endArray()

        GaukhaneParseReport(riddles = result, rejectedCount = rejected)
    }
}
