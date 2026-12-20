package com.surya.diagnostics.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "test_parameters",
    foreignKeys = [
        ForeignKey(
            entity = LabTestEntity::class,
            parentColumns = ["id"],
            childColumns = ["testId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["testId"])]
)
data class TestParameterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val testId: Long,
    val parameterName: String,
    val resultValue: String,
    val unit: String,
    val referenceRange: String,
    val methodology: String,
    val createdAt: Long
)
