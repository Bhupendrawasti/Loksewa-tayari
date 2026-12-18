package com.example.data.remote

import com.example.data.local.McqOptionEntity
import com.example.data.local.McqQuestionEntity
import com.example.data.model.StableIdGenerator
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import okio.Buffer

data class McqQuestionDto(
    val question: String = "",
    val subject: String = "",
    val options: List<String> = emptyList(),
    val answer: String = "",
    val description: String? = null
)

data class McqParseReport(
    val questions: List<McqQuestionEntity>,
    val options: List<McqOptionEntity>,
    val rejectedCount: Int
)

data class ExistingMcqMeta(
    val isBookmarked: Boolean,
    val attemptsCount: Int,
    val correctCount: Int,
    val incorrectCount: Int
)

class McqJsonParser {
    private val itemAdapter: JsonAdapter<McqQuestionDto> =
        RemoteNetworkClient.moshi.adapter(McqQuestionDto::class.java)

    fun parse(
        jsonString: String,
        subjectKey: String,
        defaultSubjectLabel: String,
        existingMetaById: Map<String, ExistingMcqMeta> = emptyMap()
    ): Result<McqParseReport> = runCatching {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) {
            throw IllegalStateException("Empty MCQ JSON")
        }

        val buffer = Buffer().writeUtf8(trimmed)
        val reader = JsonReader.of(buffer)
        if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
            throw IllegalStateException("Expected top-level JSON array for MCQ data")
        }

        val seenIds = HashSet<String>()
        val validQuestions = mutableListOf<McqQuestionEntity>()
        val validOptions = mutableListOf<McqOptionEntity>()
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

            val questionText = dto.question.trim()
            val cleanOptions = dto.options
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (questionText.isEmpty() || cleanOptions.size < 2) {
                rejected++
                continue
            }

            val resolvedIndex = resolveAnswerIndex(
                options = cleanOptions,
                answerText = dto.answer
            )
            if (resolvedIndex < 0 || resolvedIndex >= cleanOptions.size) {
                rejected++
                continue
            }

            val id = StableIdGenerator.mcqId(subjectKey, questionText)
            if (!seenIds.add(id)) {
                rejected++
                continue
            }

            val subjectLabel = dto.subject.trim().takeIf { it.isNotEmpty() }
                ?: defaultSubjectLabel
            val explanation = dto.description?.trim().orEmpty()
            val existingMeta = existingMetaById[id]

            validQuestions.add(
                McqQuestionEntity(
                    id = id,
                    subjectKey = subjectKey,
                    subjectLabel = subjectLabel,
                    question = questionText,
                    answerText = cleanOptions[resolvedIndex],
                    answerIndex = resolvedIndex,
                    explanation = explanation,
                    imageUrl = "",
                    isBookmarked = existingMeta?.isBookmarked ?: false,
                    attemptsCount = existingMeta?.attemptsCount ?: 0,
                    correctCount = existingMeta?.correctCount ?: 0,
                    incorrectCount = existingMeta?.incorrectCount ?: 0
                )
            )
            cleanOptions.forEachIndexed { optIdx, optText ->
                validOptions.add(
                    McqOptionEntity(
                        questionId = id,
                        optionIndex = optIdx,
                        optionText = optText
                    )
                )
            }
        }
        reader.endArray()

        McqParseReport(
            questions = validQuestions,
            options = validOptions,
            rejectedCount = rejected
        )
    }

    private fun resolveAnswerIndex(
        options: List<String>,
        answerText: String
    ): Int {
        val cleanAnswer = answerText.trim()
        if (cleanAnswer.isEmpty()) return -1
        val exactIdx = options.indexOfFirst { it.trim() == cleanAnswer }
        if (exactIdx >= 0) return exactIdx
        return options.indexOfFirst { it.trim().equals(cleanAnswer, ignoreCase = true) }
    }
}

class McqRemoteDataSource(
    private val api: RawFeedApiService = RemoteNetworkClient.rawApi
) {
    suspend fun fetchSubjectJson(fileKey: String): Result<String> = runCatching {
        val url = ContentSourceConfig.mcqEndpointUrl(fileKey)
        val response = api.fetchRaw(url)
        if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code()} fetching $url")
        }
        response.body()?.string()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty response body from $url")
    }
}
