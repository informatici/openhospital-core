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
package org.isf.operation.service;

import java.util.ArrayList;
import java.util.List;

import org.isf.admission.model.Admission;
import org.isf.admission.service.AdmissionIoOperations;
import org.isf.opd.model.Opd;
import org.isf.opd.service.OpdIoOperations;
import org.isf.operation.model.OperationRow;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.utils.exception.OHServiceException;
import org.springframework.stereotype.Component;

@Component
public class OperationRowNotesProvider implements PatientNotesProvider {

	private final OperationRowIoOperations operationRowIoOperations;
	private final AdmissionIoOperations admissionIoOperations;
	private final OpdIoOperations opdIoOperations;

	public OperationRowNotesProvider(OperationRowIoOperations operationRowIoOperations, AdmissionIoOperations admissionIoOperations,
		OpdIoOperations opdIoOperations) {
		this.operationRowIoOperations = operationRowIoOperations;
		this.admissionIoOperations = admissionIoOperations;
		this.opdIoOperations = opdIoOperations;
	}

	@Override
	public List<PatientNote> getNotes(Patient patient) throws OHServiceException {
		List<OperationRow> operations = new ArrayList<>();
		for (Admission admission : admissionIoOperations.getAdmissions(patient)) {
			operations.addAll(operationRowIoOperations.getOperationRowByAdmission(admission));
		}
		for (Opd opd : opdIoOperations.getOpdList(patient.getCode())) {
			operations.addAll(operationRowIoOperations.getOperationRowByOpd(opd));
		}
		List<PatientNote> notes = new ArrayList<>();
		for (OperationRow operation : operations) {
			PatientNote.addIfPresent(notes, Source.OPERATION, operation.getId(), operation.getOpDate(), operation.getRemarks());
		}
		return notes;
	}
}
