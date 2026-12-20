package com.surya.diagnostics.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PatientDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(patient: PatientEntity): Long

    @Update
    suspend fun update(patient: PatientEntity)

    @Delete
    suspend fun delete(patient: PatientEntity)

    @Query("DELETE FROM patients WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM patients")
    suspend fun deleteAll()

    @Query("SELECT * FROM patients WHERE id = :id LIMIT 1")
    suspend fun getPatientByIdSync(id: Long): PatientEntity?
    
    @Query("SELECT * FROM patients WHERE registeredAt < :timestamp")
    suspend fun getPatientsOlderThanSync(timestamp: Long): List<PatientEntity>
    
    @Query("DELETE FROM patients WHERE registeredAt < :timestamp")
    suspend fun deletePatientsOlderThan(timestamp: Long)

    @Query("SELECT * FROM patients ORDER BY registeredAt DESC")
    fun observeAll(): Flow<List<PatientEntity>>
}