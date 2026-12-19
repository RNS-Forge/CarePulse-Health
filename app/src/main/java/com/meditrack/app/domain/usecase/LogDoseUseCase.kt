package com.meditrack.app.domain.usecase

import android.content.Context
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.remote.EmailService
import com.meditrack.app.data.repository.DoseLogRepository
import com.meditrack.app.data.repository.MedicineRepository
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.notification.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class LogDoseUseCase @Inject constructor(
    private val doseLogRepository: DoseLogRepository,
    private val medicineRepository: MedicineRepository,
    private val appPreferences: AppPreferences,
    private val userDao: UserDao,
    private val emailService: EmailService,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(
        logId: Int,
        status: DoseStatus,
        loggedTimeMillis: Long
    ): Result<Unit> {
        return try {
            doseLogRepository.updateDoseStatus(logId, status, loggedTimeMillis)

            if (status == DoseStatus.TAKEN) {
                val doseLog = doseLogRepository.getDoseLogById(logId)
                if (doseLog != null) {
                    val medicine = medicineRepository.getMedicineById(doseLog.medicineId)
                    if (medicine != null) {
                        val previousStock = medicine.remainingStock
                        val newStock = (previousStock - 1).coerceAtLeast(0)
                        medicineRepository.updateRemainingStock(medicine.id, newStock)

                        if (newStock <= medicine.refillThreshold) {
                            NotificationHelper.showRefillAlert(
                                context,
                                medicine.name,
                                newStock
                            )
                        }

                        if (previousStock > 0 && newStock == 0) {
                            val prefs = appPreferences.state.first()
                            val email = prefs.loggedInEmail ?: userDao.getUserSync()?.email
                            if (!email.isNullOrBlank()) {
                                emailService.sendOutOfStockEmail(
                                    toEmail = email,
                                    medicineName = medicine.name,
                                    dosage = medicine.dosage
                                )
                            }
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
