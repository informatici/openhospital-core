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
package org.isf.therapy.service;

import java.util.ArrayList;
import java.util.List;

import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.therapy.model.TherapyRow;
import org.isf.utils.exception.OHServiceException;
import org.springframework.stereotype.Component;

@Component
public class TherapyNotesProvider implements PatientNotesProvider {

	private final TherapyIoOperations therapyIoOperations;

	public TherapyNotesProvider(TherapyIoOperations therapyIoOperations) {
		this.therapyIoOperations = therapyIoOperations;
	}

	@Override
	public List<PatientNote> getNotes(Patient patient) throws OHServiceException {
		List<PatientNote> notes = new ArrayList<>();
		for (TherapyRow therapy : therapyIoOperations.getTherapyRows(patient.getCode())) {
			PatientNote.addIfPresent(notes, Source.THERAPY, therapy.getTherapyID(), therapy.getStartDate(), therapy.getNote());
		}
		return notes;
	}
}
