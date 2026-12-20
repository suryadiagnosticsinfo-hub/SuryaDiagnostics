package com.surya.diagnostics.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LabTestDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(test: LabTestEntity): Long

    @Update
    suspend fun update(test: LabTestEntity)

    @Delete
    suspend fun delete(test: LabTestEntity)

    @Query("DELETE FROM lab_tests WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM lab_tests ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LabTestEntity>>

    @Query("SELECT * FROM lab_tests WHERE patientId = :patientId")
    suspend fun getTestsForPatientSync(patientId: Long): List<LabTestEntity>

    @Query("DELETE FROM lab_tests")
    suspend fun deleteAll()
}
