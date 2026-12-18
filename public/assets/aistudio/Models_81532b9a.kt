package com.bhupendra.hamroloksewa.data

import androidx.room.*

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String, val title: String, val category: String,
    val summary: String, val html: String, val imageUrl: String = "",
    val keywords: String = "", val updatedAt: Long = System.currentTimeMillis()
)
@Entity(tableName = "mcqs")
data class McqEntity(@PrimaryKey val id: String, val subject: String, val question: String,
                     val options: String, val answerIndex: Int, val explanation: String = "")
@Entity(tableName = "current_affairs")
data class CurrentAffairEntity(@PrimaryKey val id: String, val title: String, val body: String, val imageUrl: String = "")
@Entity(tableName = "riddles")
data class RiddleEntity(@PrimaryKey val id: String, val question: String, val answer: String, val explanation: String = "")
@Entity(tableName = "bookmarks")
data class BookmarkEntity(@PrimaryKey val contentId: String, val type: String, val savedAt: Long = System.currentTimeMillis())
@Entity(tableName = "reading_history")
data class HistoryEntity(@PrimaryKey val contentId: String, val title: String, val readAt: Long = System.currentTimeMillis())

@Dao interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC") fun observeAll(): kotlinx.coroutines.flow.Flow<List<NoteEntity>>
    @Query("SELECT * FROM notes WHERE id=:id") suspend fun get(id: String): NoteEntity?
    @Query("SELECT * FROM notes WHERE category=:category ORDER BY updatedAt DESC") fun byCategory(category: String): kotlinx.coroutines.flow.Flow<List<NoteEntity>>
    @Query("SELECT * FROM notes WHERE title LIKE '%' || :q || '%' OR category LIKE '%' || :q || '%' OR keywords LIKE '%' || :q || '%' OR html LIKE '%' || :q || '%' ORDER BY updatedAt DESC") fun search(q: String): kotlinx.coroutines.flow.Flow<List<NoteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(items: List<NoteEntity>)
}
@Dao interface McqDao {
    @Query("SELECT * FROM mcqs WHERE subject=:subject") suspend fun bySubject(subject: String): List<McqEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(items: List<McqEntity>)
}
@Dao interface AffairDao {
    @Query("SELECT * FROM current_affairs ORDER BY rowid DESC") fun observeAll(): kotlinx.coroutines.flow.Flow<List<CurrentAffairEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(items: List<CurrentAffairEntity>)
}
@Dao interface RiddleDao {
    @Query("SELECT * FROM riddles") fun observeAll(): kotlinx.coroutines.flow.Flow<List<RiddleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(items: List<RiddleEntity>)
}
@Dao interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC") fun observeAll(): kotlinx.coroutines.flow.Flow<List<BookmarkEntity>>
    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE contentId=:id)") fun isSaved(id: String): kotlinx.coroutines.flow.Flow<Boolean>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(item: BookmarkEntity)
    @Query("DELETE FROM bookmarks WHERE contentId=:id") suspend fun remove(id: String)
}
@Dao interface HistoryDao {
    @Query("SELECT * FROM reading_history ORDER BY readAt DESC LIMIT 12") fun recent(): kotlinx.coroutines.flow.Flow<List<HistoryEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(item: HistoryEntity)
}
@Database(entities=[NoteEntity::class, McqEntity::class, CurrentAffairEntity::class, RiddleEntity::class, BookmarkEntity::class, HistoryEntity::class], version=1, exportSchema=true)
abstract class AppDatabase: RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun mcqs(): McqDao
    abstract fun affairs(): AffairDao
    abstract fun riddles(): RiddleDao
    abstract fun bookmarks(): BookmarkDao
    abstract fun history(): HistoryDao
}

suspend fun AppDatabase.seedIfEmpty() {
    if (notes().get("constitution") == null) {
        notes().upsertAll(listOf(
            NoteEntity("constitution","नेपालको संविधान: परिचय","संविधान","नेपालको संविधानका मुख्य विशेषता र संरचनाको संक्षिप्त परिचय।","<h2>नेपालको संविधान</h2><p>नेपालको संविधान देशको मूल कानून हो। यसले राज्यको संरचना, नागरिकका मौलिक हक र शासन प्रणाली निर्धारण गर्छ।</p><ul><li>संघीय लोकतान्त्रिक गणतन्त्र</li><li>मौलिक हक र कर्तव्य</li><li>तीन तहको सरकार</li></ul>","", "constitution,law,नेपाल"),
            NoteEntity("geography","नेपालको भूगोल","भूगोल","नेपालको भौगोलिक अवस्थिति, प्रदेश र प्राकृतिक विविधता।","<h2>नेपालको भूगोल</h2><p>नेपाल दक्षिण एसियामा अवस्थित भूपरिवेष्ठित देश हो। यहाँ हिमाल, पहाड र तराई गरी तीन मुख्य भौगोलिक क्षेत्र छन्।</p>","","geography,nepal"),
            NoteEntity("governance","सार्वजनिक प्रशासन","प्रशासन","सार्वजनिक प्रशासनका आधारभूत अवधारणा।","<h2>सार्वजनिक प्रशासन</h2><p>सार्वजनिक प्रशासनले राज्यका नीति तथा कार्यक्रम कार्यान्वयन गर्न सहयोग गर्छ।</p>","","administration")
        ))
        mcqs().upsertAll(listOf(
            McqEntity("q1","सामान्य ज्ञान","नेपालको संविधान कहिले जारी भयो?","२०७२ असोज ३|२०७२ वैशाख १|२०६३ माघ १|२०४७ कात्तिक २३",0,"नेपालको संविधान २०७२ असोज ३ गते जारी भएको हो।"),
            McqEntity("q2","सामान्य ज्ञान","नेपालमा कति प्रदेश छन्?","५|६|७|८",2,"नेपालमा सात प्रदेश छन्।"),
            McqEntity("q3","भूगोल","नेपालको सबैभन्दा अग्लो हिमाल कुन हो?","कञ्चनजङ्घा|सगरमाथा|धौलागिरि|मकालु",1,"सगरमाथा नेपालको सबैभन्दा अग्लो हिमाल हो।")
        ))
        affairs().upsertAll(listOf(CurrentAffairEntity("demo-affair","आजको अध्ययन: समसामयिक विषय","यो नमुना सामग्री हो। वास्तविक समसामयिक सामग्रीका लागि Settings मा आफ्नो प्रमाणित RSS/JSON स्रोत जडान गर्नुहोस्।")))
        riddles().upsertAll(listOf(RiddleEntity("r1","जति धेरै निकाल्यो, उति ठूलो हुँदै जाने कुरा के हो?","खाल्डो","माटो निकाल्दै जाँदा खाल्डो ठूलो हुन्छ।"), RiddleEntity("r2","मुख छ तर बोल्दैन, ओछ्यान छ तर सुत्दैन। के हो?","नदी","नदीको मुहान र नदीको पिँधलाई रूपकका रूपमा भनिएको हो।")))
    }
}
