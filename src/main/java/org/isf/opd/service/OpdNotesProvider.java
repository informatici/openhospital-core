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
package org.isf.opd.service;

import java.util.ArrayList;
import java.util.List;

import org.isf.opd.model.Opd;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.utils.exception.OHServiceException;
import org.springframework.stereotype.Component;

@Component
public class OpdNotesProvider implements PatientNotesProvider {

	private final OpdIoOperations opdIoOperations;

	public OpdNotesProvider(OpdIoOperations opdIoOperations) {
		this.opdIoOperations = opdIoOperations;
	}

	@Override
	public List<PatientNote> getNotes(Patient patient) throws OHServiceException {
		List<PatientNote> notes = new ArrayList<>();
		for (Opd opd : opdIoOperations.getOpdList(patient.getCode())) {
			PatientNote.addIfPresent(notes, Source.OPD, opd.getCode(), opd.getDate(), opd.getNote());
			PatientNote.addIfPresent(notes, Source.OPD_PRESCRIPTION, opd.getCode(), opd.getDate(), opd.getPrescription());
		}
		return notes;
	}
}
