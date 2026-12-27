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
package org.isf.anamnesis.service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.isf.anamnesis.model.PatientHistory;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Field;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.utils.exception.OHServiceException;
import org.springframework.stereotype.Component;

@Component
public class PatientHistoryNotesProvider implements PatientNotesProvider {

	private static final Map<Field, Function<PatientHistory, String>> FIELDS = new EnumMap<>(Field.class);

	static {
		FIELDS.put(Field.FAMILY_NOTE, PatientHistory::getFamilyNote);
		FIELDS.put(Field.PAT_CLOSED_NOTE, PatientHistory::getPatClosedNote);
		FIELDS.put(Field.PAT_OPEN_NOTE, PatientHistory::getPatOpenNote);
		FIELDS.put(Field.PAT_SURGERY, PatientHistory::getPatSurgery);
		FIELDS.put(Field.PAT_ALLERGY, PatientHistory::getPatAllergy);
		FIELDS.put(Field.PAT_THERAPY, PatientHistory::getPatTherapy);
		FIELDS.put(Field.PAT_MEDICINE, PatientHistory::getPatMedicine);
		FIELDS.put(Field.PAT_NOTE, PatientHistory::getPatNote);
		FIELDS.put(Field.PHY_NUTRITION_ABNORMAL, PatientHistory::getPhyNutritionAbnormal);
		FIELDS.put(Field.PHY_BOWEL_ABNORMAL, PatientHistory::getPhyBowelAbnormal);
		FIELDS.put(Field.PHY_DIURESIS_ABNORMAL, PatientHistory::getPhyDiuresisAbnormal);
		FIELDS.put(Field.PHY_PERIOD_ABNORMAL, PatientHistory::getPhyPeriodAbnormal);
		FIELDS.put(Field.PHY_HRT_ABNORMAL, PatientHistory::getPhyHrtAbnormal);
	}

	private final PatientHistoryIoOperations patientHistoryIoOperations;

	public PatientHistoryNotesProvider(PatientHistoryIoOperations patientHistoryIoOperations) {
		this.patientHistoryIoOperations = patientHistoryIoOperations;
	}

	@Override
	public List<PatientNote> getNotes(Patient patient) throws OHServiceException {
		List<PatientNote> notes = new ArrayList<>();
		PatientHistory history = patientHistoryIoOperations.getByPatientId(patient.getCode());
		if (history != null) {
			FIELDS.forEach((field, getter) -> PatientNote.addIfPresent(notes, Source.ANAMNESIS, history.getId(), null, getter.apply(history), field));
		}
		return notes;
	}
}
