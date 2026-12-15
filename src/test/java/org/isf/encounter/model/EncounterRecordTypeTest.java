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
package org.isf.encounter.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class EncounterRecordTypeTest {

	@Test
	void isEncounterDefining_shouldBeTrue_onlyForTheOpdAndTheAdmission() {
		// then:
		for (EncounterRecordType type : EncounterRecordType.values()) {
			assertThat(type.isEncounterDefining()).as(type.name())
							.isEqualTo(type == EncounterRecordType.OPD || type == EncounterRecordType.ADMISSION);
		}
	}

	@ParameterizedTest
	@EnumSource(EncounterRecordType.class)
	void encounterColumn_shouldBeOnTheTableOfTheRecord_whenAnyType(EncounterRecordType type) {
		// then:
		assertThat(type.getEncounterColumn()).endsWith("_ENC_ID");
		assertThat(type.getTable()).startsWith("OH_");
		assertThat(type.getPatientQuery()).contains("?1");
	}

}
