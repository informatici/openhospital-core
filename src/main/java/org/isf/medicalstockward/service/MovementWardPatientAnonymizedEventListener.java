/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2026 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
 *
 * Open Hospital is a free and open source software for healthcare data management.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * https://www.gnu.org/licenses/gpl-3.0-standalone.html
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.isf.medicalstockward.service;

import org.isf.medicalstockward.model.MovementWard;
import org.isf.medicalstockward.model.MovementWardLog;
import org.isf.medicalstockward.model.MovementWardLogPii;
import org.isf.medicalstockward.model.MovementWardPii;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientAnonymizedEvent;
import org.isf.utils.pii.PersonallyIdentifiableInformation;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MovementWardPatientAnonymizedEventListener {

	private final MedicalStockWardIoOperations medicalStockWardIoOperations;

	private final MovementWardLogIoOperationRepository movementWardLogRepository;

	public MovementWardPatientAnonymizedEventListener(MedicalStockWardIoOperations medicalStockWardIoOperations,
		MovementWardLogIoOperationRepository movementWardLogRepository) {
		this.medicalStockWardIoOperations = medicalStockWardIoOperations;
		this.movementWardLogRepository = movementWardLogRepository;
	}

	@EventListener
	@Transactional
	public void handle(PatientAnonymizedEvent patientAnonymizedEvent) {
		Patient patient = patientAnonymizedEvent.patient();
		for (MovementWard movementWard : medicalStockWardIoOperations.findAllForPatient(patient)) {
			PersonallyIdentifiableInformation.anonymizeAll(MovementWardPii.class, movementWard);
		}
		for (MovementWardLog movementWardLog : movementWardLogRepository.findByPatientCode(patient.getCode())) {
			PersonallyIdentifiableInformation.anonymizeAll(MovementWardLogPii.class, movementWardLog);
		}
	}
}
