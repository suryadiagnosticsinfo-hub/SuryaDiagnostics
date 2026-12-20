package com.surya.diagnostics.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TestParameterDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(parameter: TestParameterEntity): Long

    @Update
    suspend fun update(parameter: TestParameterEntity)

    @Delete
    suspend fun delete(parameter: TestParameterEntity)

    @Query("SELECT * FROM test_parameters ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<TestParameterEntity>>

    @Query("SELECT * FROM test_parameters WHERE testId = :testId")
    suspend fun getParametersForTestSync(testId: Long): List<TestParameterEntity>

    @Query("SELECT * FROM test_parameters")
    suspend fun getAllParametersSync(): List<TestParameterEntity>

    @Query("DELETE FROM test_parameters")
    suspend fun deleteAll()
}
