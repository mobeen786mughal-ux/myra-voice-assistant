package com.myra.assistant.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "myra_chats")
data class ChatLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userCommand: String,
    val myraResponse: String,
    val actionTaken: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface ChatLogDao {
    @Insert
    suspend fun insert(log: ChatLogEntity)

    @Query("SELECT * FROM myra_chats ORDER BY timestampMs DESC")
    suspend fun getAll(): List<ChatLogEntity>

    @Query("DELETE FROM myra_chats")
    suspend fun clearAll()
}

@Database(entities = [ChatLogEntity::class], version = 1, exportSchema = false)
abstract class MyraDatabase : RoomDatabase() {
    abstract fun chatLogDao(): ChatLogDao

    companion object {
        @Volatile
        private var instance: MyraDatabase? = null

        fun get(context: Context): MyraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyraDatabase::class.java,
                    "myra_history.db"
                ).build().also { instance = it }
            }
    }
}
