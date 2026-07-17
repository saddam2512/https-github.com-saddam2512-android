package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {
    @Query("SELECT * FROM employee_locations ORDER BY created_at DESC")
    fun getAllLocationsFlow(): Flow<List<LocationRecord>>

    @Query("SELECT * FROM employee_locations ORDER BY created_at DESC LIMIT 1")
    fun getLatestLocationFlow(): Flow<LocationRecord?>

    @Query("SELECT * FROM employee_locations WHERE is_synced = 0")
    suspend fun getUnsyncedLocations(): List<LocationRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(record: LocationRecord): Long

    @Query("UPDATE employee_locations SET is_synced = 1 WHERE id IN (:ids)")
    suspend fun markLocationsSynced(ids: List<Long>)

    @Query("DELETE FROM employee_locations")
    suspend fun clearAll()
}

@Dao
interface VisitDao {
    @Query("SELECT * FROM customer_visits ORDER BY created_at DESC")
    fun getAllVisitsFlow(): Flow<List<VisitRecord>>

    @Query("SELECT * FROM customer_visits WHERE is_synced = 0")
    suspend fun getUnsyncedVisits(): List<VisitRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisit(visit: VisitRecord): Long

    @Query("UPDATE customer_visits SET is_synced = 1 WHERE id IN (:ids)")
    suspend fun markVisitsSynced(ids: List<Long>)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY created_at DESC")
    fun getAllAttendanceFlow(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance ORDER BY created_at DESC LIMIT 1")
    suspend fun getLatestAttendance(): AttendanceRecord?

    @Query("SELECT * FROM attendance ORDER BY created_at DESC LIMIT 1")
    fun getLatestAttendanceFlow(): Flow<AttendanceRecord?>

    @Query("SELECT * FROM attendance WHERE is_synced = 0")
    suspend fun getUnsyncedAttendance(): List<AttendanceRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceRecord): Long

    @Query("UPDATE attendance SET is_synced = 1 WHERE id IN (:ids)")
    suspend fun markAttendanceSynced(ids: List<Long>)
}
