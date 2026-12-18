package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.ContentRepository
import com.example.data.PreferencesStore
import com.example.data.local.AppDatabase
import com.example.data.repository.CurrentAffairsRepository
import com.example.data.repository.GaukhaneKathaRepository
import com.example.data.repository.GorkhapatraRepository
import com.example.data.repository.IQNotesRepository
import com.example.data.repository.McqRepository
import com.example.data.repository.ObjectiveNotesRepository
import com.example.data.repository.OldQuestionPapersRepository
import com.example.data.repository.SubjectFeedRepository
import com.example.data.repository.SubjectiveNotesRepository
import com.example.data.sync.ContentSyncManager
import com.example.data.sync.ContentSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var preferences: PreferencesStore
        private set
    lateinit var repository: ContentRepository
        private set

    lateinit var subjectFeedRepository: SubjectFeedRepository
        private set
    lateinit var objectiveNotesRepository: ObjectiveNotesRepository
        private set
    lateinit var iqNotesRepository: IQNotesRepository
        private set
    lateinit var currentAffairsRepository: CurrentAffairsRepository
        private set
    lateinit var gorkhapatraRepository: GorkhapatraRepository
        private set
    lateinit var oldQuestionPapersRepository: OldQuestionPapersRepository
        private set
    lateinit var subjectiveNotesRepository: SubjectiveNotesRepository
        private set
    lateinit var mcqRepository: McqRepository
        private set
    lateinit var gaukhaneKathaRepository: GaukhaneKathaRepository
        private set
    lateinit var syncManager: ContentSyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            ContentSyncWorker.DATABASE_NAME
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

        preferences = PreferencesStore(this)
        repository = ContentRepository(database)

        subjectFeedRepository = SubjectFeedRepository(database)
        objectiveNotesRepository = ObjectiveNotesRepository(database, subjectFeedRepository)
        iqNotesRepository = IQNotesRepository(database)
        currentAffairsRepository = CurrentAffairsRepository(database)
        gorkhapatraRepository = GorkhapatraRepository(database)
        oldQuestionPapersRepository = OldQuestionPapersRepository(this, database)
        subjectiveNotesRepository = SubjectiveNotesRepository(database)
        mcqRepository = McqRepository(database)
        gaukhaneKathaRepository = GaukhaneKathaRepository(database)

        syncManager = ContentSyncManager(
            db = database,
            objectiveRepo = objectiveNotesRepository,
            iqRepo = iqNotesRepository,
            currentAffairsRepo = currentAffairsRepository,
            gorkhapatraRepo = gorkhapatraRepository,
            oldQuestionsRepo = oldQuestionPapersRepository,
            subjectiveRepo = subjectiveNotesRepository,
            mcqRepo = mcqRepository,
            gaukhaneRepo = gaukhaneKathaRepository,
            preferences = preferences
        )

        appScope.launch {
            syncManager.ensureSourceMetadataSeeded()
            // Perform initial non-blocking sync of real sources if database is empty
            if (database.articleDao().countBySource("objective_notes") == 0) {
                syncManager.syncAll()
            }
        }
        ContentSyncWorker.schedulePeriodicSync(this)
    }
}
