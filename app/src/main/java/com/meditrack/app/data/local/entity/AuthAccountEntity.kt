package com.meditrack.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "auth_accounts")
data class AuthAccountEntity(
    @PrimaryKey
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
