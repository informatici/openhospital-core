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
package org.isf.encounter;

import static org.assertj.core.api.Assertions.assertThat;

import org.isf.encounter.model.EncounterClass;

public class TestEncounterClass {

	private static final String CODE = "TST";
	private static final String DESCRIPTION = "TestDescription";
	private static final String FHIR_CODE = "AMB";
	private static final int MAX_OPEN = 1;

	public EncounterClass setup(boolean usingSet) {
		return setup(CODE, true, false, usingSet);
	}

	public EncounterClass setup(String code, boolean allowOpd, boolean allowAdmission, boolean usingSet) {
		EncounterClass encounterClass;
		if (usingSet) {
			encounterClass = new EncounterClass();
			setParameters(encounterClass, code, allowOpd, allowAdmission);
		} else {
			// Create EncounterClass with all parameters
			encounterClass = new EncounterClass(code, DESCRIPTION, FHIR_CODE, MAX_OPEN, allowOpd, allowAdmission);
		}
		return encounterClass;
	}

	public void setParameters(EncounterClass encounterClass, String code, boolean allowOpd, boolean allowAdmission) {
		encounterClass.setCode(code);
		encounterClass.setDescription(DESCRIPTION);
		encounterClass.setFhirCode(FHIR_CODE);
		encounterClass.setMaxOpen(MAX_OPEN);
		encounterClass.setAllowOpd(allowOpd);
		encounterClass.setAllowAdmission(allowAdmission);
	}

	public void check(EncounterClass encounterClass) {
		assertThat(encounterClass.getCode()).isEqualTo(CODE);
		assertThat(encounterClass.getDescription()).isEqualTo(DESCRIPTION);
		assertThat(encounterClass.getFhirCode()).isEqualTo(FHIR_CODE);
		assertThat(encounterClass.getMaxOpen()).isEqualTo(MAX_OPEN);
		assertThat(encounterClass.isAllowOpd()).isTrue();
		assertThat(encounterClass.isAllowAdmission()).isFalse();
		assertThat(encounterClass.isBuiltIn()).isFalse();
	}

}
