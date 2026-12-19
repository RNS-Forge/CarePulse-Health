package com.meditrack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.meditrack.app.data.local.entity.AuthAccountEntity

@Dao
interface AuthAccountDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AuthAccountEntity)

    @Query("SELECT * FROM auth_accounts WHERE email = :email LIMIT 1")
    suspend fun getAccountByEmail(email: String): AuthAccountEntity?

    @Query("UPDATE auth_accounts SET passwordHash = :passwordHash WHERE email = :email")
    suspend fun updatePasswordHash(email: String, passwordHash: String)

    @Query("UPDATE auth_accounts SET isVerified = 1 WHERE email = :email")
    suspend fun markVerified(email: String)

    @Query("DELETE FROM auth_accounts")
    suspend fun deleteAllAccounts()
}
