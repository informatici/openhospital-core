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
package org.isf.encounter.manager;

import java.util.ArrayList;
import java.util.List;

import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.service.EncounterIoOperations;
import org.isf.generaldata.MessageBundle;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.model.OHExceptionMessage;
import org.springframework.stereotype.Component;

/**
 * The classes of encounter: the six Open Hospital ships with and those the hospital defines.
 */
@Component
public class EncounterClassBrowserManager {

	private final EncounterIoOperations ioOperations;

	public EncounterClassBrowserManager(EncounterIoOperations encounterIoOperations) {
		this.ioOperations = encounterIoOperations;
	}

	/**
	 * @return every {@link EncounterClass}, inactive ones included, ordered by code.
	 * @throws OHServiceException
	 */
	public List<EncounterClass> getEncounterClasses() throws OHServiceException {
		return ioOperations.getEncounterClasses();
	}

	/**
	 * @param code the code of the class
	 * @return the {@link EncounterClass} with that code, or {@code null} if there is none.
	 * @throws OHServiceException
	 */
	public EncounterClass getEncounterClass(String code) throws OHServiceException {
		return ioOperations.getEncounterClass(code).orElse(null);
	}

	/**
	 * Define a new {@link EncounterClass}. A class the hospital defines is never built in.
	 *
	 * @param encounterClass the class to define
	 * @return the saved class.
	 * @throws OHServiceException if the class is not valid
	 */
	public EncounterClass newEncounterClass(EncounterClass encounterClass) throws OHServiceException {
		encounterClass.setId(0);
		encounterClass.setBuiltIn(false);
		validate(encounterClass, null);
		return ioOperations.saveEncounterClass(trim(encounterClass));
	}

	/**
	 * Update an {@link EncounterClass}. The code and the FHIR code of a built-in class cannot change, and no class can
	 * become built in or stop being one.
	 *
	 * @param encounterClass the class to update
	 * @return the saved class.
	 * @throws OHServiceException if the class is not valid or does not exist
	 */
	public EncounterClass updateEncounterClass(EncounterClass encounterClass) throws OHServiceException {
		EncounterClass stored = ioOperations.getEncounterClass(encounterClass.getId()).orElseThrow(() -> new OHDataValidationException(
						new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.theencounterclassdoesnotexist.msg"))));
		encounterClass.setBuiltIn(stored.isBuiltIn());
		validate(encounterClass, stored);
		return ioOperations.saveEncounterClass(trim(encounterClass));
	}

	private void validate(EncounterClass encounterClass, EncounterClass stored) throws OHServiceException {
		List<OHExceptionMessage> errors = new ArrayList<>();
		String code = encounterClass.getCode();
		if (code == null || code.isBlank()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.thecodeismandatory.msg")));
		} else if (code.trim().length() > EncounterClass.CODE_LENGTH) {
			errors.add(new OHExceptionMessage(MessageBundle.formatMessage("angal.encounter.thecodeistoolongmaxchars.fmt.msg", EncounterClass.CODE_LENGTH)));
		} else if (ioOperations.isEncounterClassCodePresent(code.trim(), encounterClass.getId())) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.thecodeisalreadyinuse.msg")));
		}
		String description = encounterClass.getDescription();
		if (description == null || description.isBlank()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.thedescriptionismandatory.msg")));
		} else if (description.trim().length() > EncounterClass.DESCRIPTION_LENGTH) {
			errors.add(new OHExceptionMessage(
							MessageBundle.formatMessage("angal.encounter.thedescriptionistoolongmaxchars.fmt.msg", EncounterClass.DESCRIPTION_LENGTH)));
		}
		String fhirCode = encounterClass.getFhirCode();
		if (fhirCode == null || fhirCode.isBlank()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.thefhircodeismandatory.msg")));
		} else if (fhirCode.trim().length() > EncounterClass.FHIR_CODE_LENGTH) {
			errors.add(new OHExceptionMessage(
							MessageBundle.formatMessage("angal.encounter.thefhircodeistoolongmaxchars.fmt.msg", EncounterClass.FHIR_CODE_LENGTH)));
		}
		if (encounterClass.getMaxOpen() < 0) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.themaximumopenencounterscannotbenegative.msg")));
		}
		if (stored != null && stored.isBuiltIn()
						&& (!stored.getCode().equals(trimmed(code)) || !stored.getFhirCode().equals(trimmed(fhirCode)))) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.encounter.thecodesofabuiltinclasscannotchange.msg")));
		}
		if (!errors.isEmpty()) {
			throw new OHDataValidationException(errors);
		}
	}

	private static String trimmed(String value) {
		return value == null ? null : value.trim();
	}

	private static EncounterClass trim(EncounterClass encounterClass) {
		encounterClass.setCode(encounterClass.getCode().trim());
		encounterClass.setDescription(encounterClass.getDescription().trim());
		encounterClass.setFhirCode(encounterClass.getFhirCode().trim());
		return encounterClass;
	}

}
