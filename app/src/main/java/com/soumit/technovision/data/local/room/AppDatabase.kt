package com.soumit.technovision.data.local.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SchoolEntity::class,
        StudentEntity::class,
        FeePaymentEntity::class,
        AttendanceEntity::class,
        TeacherAttendanceEntity::class,
        SyncMetadataEntity::class,
        EnquiryEntity::class,
        CallLogEntity::class
    ],
    version = 14,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun schoolDao(): SchoolDao
    abstract fun studentDao(): StudentDao
    abstract fun feePaymentDao(): FeePaymentDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun teacherAttendanceDao(): TeacherAttendanceDao
    abstract fun syncMetadataDao(): SyncMetadataDao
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
                    // Room is strictly a read-through cache of Firestore (no offline write queue).
                    // Pre-v14 schema JSONs were not exported; fallback remains for legacy installs
                    // until schema 14.json is committed and explicit migrations start at 14 -> 15.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
