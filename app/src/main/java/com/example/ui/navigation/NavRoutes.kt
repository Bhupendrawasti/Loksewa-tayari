package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object SubjectsRoute

@Serializable
object BookmarksRoute

@Serializable
object SettingsRoute

@Serializable
data class SubjectDetailRoute(
    val subjectId: String
)

@Serializable
data class SourceFeedRoute(
    val sourceId: String,
    val title: String
)

@Serializable
data class NoteReaderRoute(
    val articleId: String
)

@Serializable
object QuizRoute

@Serializable
object AffairsRoute

@Serializable
object RiddlesRoute

@Serializable
object SearchRoute
