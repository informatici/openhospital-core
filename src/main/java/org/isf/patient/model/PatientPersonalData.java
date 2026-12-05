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

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The personal data of a {@link Patient} that is overwritten when the patient is anonymized and cannot be changed afterwards.
 * Notes are free text and are not listed: the user has to review them by hand.
 */
public enum PatientPersonalData {

	FIRST_NAME("PAT_FNAME", Patient::getFirstName, Patient::setFirstName, PatientPersonalData.ANONYMIZED_TEXT),
	SECOND_NAME("PAT_SNAME", Patient::getSecondName, Patient::setSecondName, PatientPersonalData.ANONYMIZED_TEXT),
	MOTHER_NAME("PAT_MOTH_NAME", Patient::getMotherName, Patient::setMotherName, PatientPersonalData.ANONYMIZED_TEXT),
	FATHER_NAME("PAT_FATH_NAME", Patient::getFatherName, Patient::setFatherName, PatientPersonalData.ANONYMIZED_TEXT),
	NEXT_KIN("PAT_NEXT_KIN", Patient::getNextKin, Patient::setNextKin, PatientPersonalData.ANONYMIZED_TEXT),
	ADDRESS("PAT_ADDR", Patient::getAddress, Patient::setAddress, PatientPersonalData.ANONYMIZED_TEXT),
	CITY("PAT_CITY", Patient::getCity, Patient::setCity, PatientPersonalData.ANONYMIZED_TEXT),
	TELEPHONE("PAT_TELE", Patient::getTelephone, Patient::setTelephone, PatientPersonalData.ANONYMIZED_TEXT),
	TAX_CODE("PAT_TAXCODE", Patient::getTaxCode, Patient::setTaxCode, PatientPersonalData.ANONYMIZED_TEXT),
	// marital status and profession are keys of a list: with sex and birth year they can single a patient out
	MARITAL_STATUS("PAT_MAR_STAT", Patient::getMaritalStatus, Patient::setMaritalStatus, PatientPersonalData.UNKNOWN_KEY),
	PROFESSION("PAT_PROFESSION", Patient::getProfession, Patient::setProfession, PatientPersonalData.UNKNOWN_KEY);

	/** Written over the personal data in free text when a patient is anonymized (GDPR right to erasure). */
	public static final String ANONYMIZED_TEXT = "ANONYMIZED";

	private static final String UNKNOWN_KEY = "unknown";

	private final String column;
	private final Function<Patient, String> getter;
	private final BiConsumer<Patient, String> setter;
	private final String anonymizedValue;

	PatientPersonalData(String column, Function<Patient, String> getter, BiConsumer<Patient, String> setter, String anonymizedValue) {
		this.column = column;
		this.getter = getter;
		this.setter = setter;
		this.anonymizedValue = anonymizedValue;
	}

	public String getColumn() {
		return column;
	}

	public String get(Patient patient) {
		return getter.apply(patient);
	}

	public void set(Patient patient, String value) {
		setter.accept(patient, value);
	}

	public void anonymize(Patient patient) {
		setter.accept(patient, anonymizedValue);
	}
}
