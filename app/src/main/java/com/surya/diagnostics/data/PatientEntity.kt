package com.surya.diagnostics.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "patients",
    indices = [
        Index(value = ["registeredAt"]),
        Index(value = ["name"]),
        Index(value = ["mobile"])
    ]
)
data class PatientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val umrNo: String = "",
    val age: String,
    val gender: String,
    val mobile: String,
    val referringDoctor: String,
    val registeredAt: Long
)
