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
package org.isf.patient.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A free-text note about a patient, in the patient record or in a record linked to it. Notes are not anonymized: the
 * user reviews them by hand.
 *
 * @param source where the note is
 * @param recordId the id of that record
 * @param date the date of that record, {@code null} if it has none
 * @param text the note
 * @param field the field of the anamnesis that holds the note, {@code null} for the other sources
 */
public record PatientNote(Source source, Integer recordId, LocalDateTime date, String text, Field field) {

	/** A note of a record with a single note field. */
	public PatientNote(Source source, Integer recordId, LocalDateTime date, String text) {
		this(source, recordId, date, text, null);
	}

	/** Where a note is: the kind of record; the OPD prescription has its own value, to tell it apart from the OPD note. */
	public enum Source {
		PATIENT,
		ADMISSION,
		OPD,
		OPD_PRESCRIPTION,
		LABORATORY,
		THERAPY,
		VISIT,
		EXAMINATION,
		ANAMNESIS,
		OPERATION,
		ADMINISTRATIVE_ISSUE
	}

	/** The free-text field of the anamnesis that holds a note. */
	public enum Field {
		FAMILY_NOTE,
		PAT_CLOSED_NOTE,
		PAT_OPEN_NOTE,
		PAT_SURGERY,
		PAT_ALLERGY,
		PAT_THERAPY,
		PAT_MEDICINE,
		PAT_NOTE,
		PHY_NUTRITION_ABNORMAL,
		PHY_BOWEL_ABNORMAL,
		PHY_DIURESIS_ABNORMAL,
		PHY_PERIOD_ABNORMAL,
		PHY_HRT_ABNORMAL
	}

	/** Adds the note to the list unless it is empty. */
	public static void addIfPresent(List<PatientNote> notes, Source source, Integer recordId, LocalDateTime date, String text) {
		addIfPresent(notes, source, recordId, date, text, null);
	}

	/** Adds the note, held in the given field of the record, to the list unless it is empty. */
	public static void addIfPresent(List<PatientNote> notes, Source source, Integer recordId, LocalDateTime date, String text, Field field) {
		if (text != null && !text.isBlank()) {
			notes.add(new PatientNote(source, recordId, date, text, field));
		}
	}
}
