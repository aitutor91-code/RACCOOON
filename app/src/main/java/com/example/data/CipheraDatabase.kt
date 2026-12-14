package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RoomEntity::class, EnvelopeEntity::class, IdentityEntity::class],
    version = 2,
    exportSchema = false
)
abstract class CipheraDatabase : RoomDatabase() {
    abstract fun cipheraDao(): CipheraDao

    companion object {
        @Volatile
        private var INSTANCE: CipheraDatabase? = null

        fun getInstance(context: Context): CipheraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CipheraDatabase::class.java,
                    "ciphera_encrypted_vault.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
