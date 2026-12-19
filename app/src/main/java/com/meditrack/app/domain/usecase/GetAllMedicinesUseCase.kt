package com.meditrack.app.domain.usecase

import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.repository.MedicineRepository
import com.meditrack.app.domain.model.Medicine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

class GetAllMedicinesUseCase @Inject constructor(
    private val medicineRepository: MedicineRepository,
    private val appPreferences: AppPreferences
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(includeInactive: Boolean = false): Flow<List<Medicine>> {
        if (includeInactive) {
            return medicineRepository.getAllMedicines()
        }
        return appPreferences.state.flatMapLatest { prefs ->
            val email = prefs.loggedInEmail?.trim()
            if (!email.isNullOrBlank()) {
                medicineRepository.getActiveMedicinesForUser(email)
            } else {
                medicineRepository.getAllActiveMedicines()
            }
        }
    }
}
