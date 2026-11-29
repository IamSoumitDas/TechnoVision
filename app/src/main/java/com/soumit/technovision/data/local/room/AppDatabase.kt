package com.soumit.technovision.data.local.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StudentEntity::class,
        FeePaymentEntity::class,
        AttendanceEntity::class,
        TeacherAttendanceEntity::class,
        SyncMetadataEntity::class,
        SyncQueueEntity::class,
        EnquiryEntity::class,
        CallLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun studentDao(): StudentDao
    abstract fun feePaymentDao(): FeePaymentDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun teacherAttendanceDao(): TeacherAttendanceDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun enquiryDao(): EnquiryDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        private const val DATABASE_NAME = "technovision_room.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
