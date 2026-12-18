package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        RemoteSourceEntity::class,
        SubjectEntity::class,
        ArticleEntity::class,
        McqQuestionEntity::class,
        McqOptionEntity::class,
        McqQuizHistoryEntity::class,
        GaukhaneKathaEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        AttachmentEntity::class,
        PaginationStateEntity::class,
        SourceSyncStatusEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sourceAndSubjectDao(): SourceAndSubjectDao
    abstract fun articleDao(): ArticleDao
    abstract fun mcqDao(): McqDao
    abstract fun gaukhaneKathaDao(): GaukhaneKathaDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun paginationDao(): PaginationDao
    abstract fun syncStatusDao(): SyncStatusDao
}
