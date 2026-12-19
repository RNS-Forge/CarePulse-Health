package com.meditrack.app.di

import com.meditrack.app.alarm.AlarmScheduler
import com.meditrack.app.data.local.dao.DoseLogDao
import com.meditrack.app.data.local.dao.MedicineDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.remote.EmailService
import com.meditrack.app.data.remote.SupabaseSyncRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReceiverEntryPoint {
    fun doseLogDao(): DoseLogDao
    fun medicineDao(): MedicineDao
    fun userDao(): UserDao
    fun alarmScheduler(): AlarmScheduler
    fun appPreferences(): AppPreferences
    fun emailService(): EmailService
    fun supabaseSyncRepository(): SupabaseSyncRepository
}
