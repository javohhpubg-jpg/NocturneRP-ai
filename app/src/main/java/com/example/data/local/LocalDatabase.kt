package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.MessageStatus
import com.example.data.model.RpCharacter
import com.example.data.model.UserPersona
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

class StringListConverter {
    @TypeConverter
    fun fromList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toList(raw: String): List<String> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotEmpty() } }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val photoPath: String?,
    val bio: String,
    val firstGreeting: String,
    val personality: String,
    val scenario: String,
    val exampleDialogues: String,
    val systemPrompt: String,
    val tags: List<String>,
    val speakingStyle: String,
    val tone: String,
    val temperature: Float,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "personas")
data class PersonaEntity(
    @PrimaryKey val id: String,
    val name: String,
    val photoPath: String?,
    val tags: List<String>,
    val personality: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val personaId: String?,
    val role: String,
    val content: String,
    val status: String,
    val greeting: Boolean,
    val timestampMillis: Long
)

fun CharacterEntity.toDomain() = RpCharacter(
    id = id,
    name = name,
    photoPath = photoPath,
    bio = bio,
    firstGreeting = firstGreeting,
    personality = personality,
    scenario = scenario,
    exampleDialogues = exampleDialogues,
    systemPrompt = systemPrompt,
    tags = tags,
    speakingStyle = speakingStyle,
    tone = tone,
    temperature = temperature,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun RpCharacter.toEntity() = CharacterEntity(
    id = id,
    name = name,
    photoPath = photoPath,
    bio = bio,
    firstGreeting = firstGreeting,
    personality = personality,
    scenario = scenario,
    exampleDialogues = exampleDialogues,
    systemPrompt = systemPrompt,
    tags = tags,
    speakingStyle = speakingStyle,
    tone = tone,
    temperature = temperature,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun PersonaEntity.toDomain() = UserPersona(
    id = id,
    name = name,
    photoPath = photoPath,
    tags = tags,
    personality = personality,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun UserPersona.toEntity() = PersonaEntity(
    id = id,
    name = name,
    photoPath = photoPath,
    tags = tags,
    personality = personality,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun ChatMessageEntity.toDomain() = ChatMessage(
    id = id,
    characterId = characterId,
    personaId = personaId,
    role = MessageRole.fromRaw(role),
    content = content,
    status = MessageStatus.fromRaw(status),
    greeting = greeting,
    timestampMillis = timestampMillis
)

fun ChatMessage.toEntity() = ChatMessageEntity(
    id = id,
    characterId = characterId,
    personaId = personaId,
    role = role.raw,
    content = content,
    status = status.raw,
    greeting = greeting,
    timestampMillis = timestampMillis
)

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CharacterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CharacterEntity>)

    @Query("DELETE FROM characters WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PersonaDao {
    @Query("SELECT * FROM personas ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<PersonaEntity>>

    @Query("SELECT * FROM personas WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PersonaEntity?

    @Query("SELECT COUNT(*) FROM personas")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PersonaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PersonaEntity>)

    @Query("DELETE FROM personas WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE characterId = :characterId ORDER BY timestampMillis ASC")
    fun observeForCharacter(characterId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis DESC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE characterId = :characterId ORDER BY timestampMillis ASC")
    suspend fun getForCharacter(characterId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM chat_messages WHERE characterId = :characterId")
    suspend fun deleteAllForCharacter(characterId: String)
}

@Database(
    entities = [CharacterEntity::class, PersonaEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(StringListConverter::class)
abstract class NocturneDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun personaDao(): PersonaDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var instance: NocturneDatabase? = null

        fun getInstance(context: Context): NocturneDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NocturneDatabase::class.java,
                    "nocturne_rp.db"
                ).build().also { instance = it }
            }
        }
    }
}
