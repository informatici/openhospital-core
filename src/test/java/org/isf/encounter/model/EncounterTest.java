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

import java.time.LocalDateTime;

import org.isf.encounter.TestEncounter;
import org.isf.encounter.TestEncounterClass;
import org.isf.patient.TestPatient;
import org.isf.patient.model.Patient;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class EncounterTest {

	@ParameterizedTest(name = "usingSet={0}")
	@ValueSource(booleans = { false, true })
	void setup_shouldBuildAnEncounterInProgress_whenBuiltEitherWay(boolean usingSet) throws Exception {
		// given:
		Patient patient = new TestPatient().setup(false);
		EncounterClass encounterClass = new TestEncounterClass().setup(false);

		// when:
		Encounter encounter = new TestEncounter().setup(patient, encounterClass, usingSet);

		// then:
		new TestEncounter().check(encounter);
		assertThat(encounter.isOpen()).isTrue();
	}

	@Test
	void isOpen_shouldBeFalse_whenFinishedOrCancelled() {
		// given:
		Encounter encounter = new Encounter();

		// when:
		encounter.setStatus(EncounterStatus.FINISHED);

		// then:
		assertThat(encounter.isOpen()).isFalse();
		encounter.setStatus(EncounterStatus.CANCELLED);
		assertThat(encounter.isOpen()).isFalse();
	}

	@Test
	void setters_shouldStoreTheClosingAndAuditFields_whenSet() {
		// given:
		Encounter encounter = new Encounter();
		LocalDateTime end = LocalDateTime.of(2026, 1, 6, 10, 0);

		// when:
		encounter.setId(7);
		encounter.setEndDate(end);
		encounter.setCloseReason(EncounterCloseReason.MANUAL);
		encounter.setClosedBy("admin");
		encounter.setCancelReason("opened in error");
		encounter.setVersion(3);

		// then:
		assertThat(encounter.getId()).isEqualTo(7);
		assertThat(encounter.getEndDate()).isEqualTo(end);
		assertThat(encounter.getCloseReason()).isEqualTo(EncounterCloseReason.MANUAL);
		assertThat(encounter.getClosedBy()).isEqualTo("admin");
		assertThat(encounter.getCancelReason()).isEqualTo("opened in error");
		assertThat(encounter.getVersion()).isEqualTo(3);
	}

	@Test
	void toString_shouldNameThePatientAndTheClass_whenSet() throws Exception {
		// given:
		Patient patient = new TestPatient().setup(false);
		patient.setCode(42);
		Encounter encounter = new TestEncounter().setup(patient, new TestEncounterClass().setup(false), false);

		// when:
		String text = encounter.toString();

		// then:
		assertThat(text).contains("patient=42").contains("class=TST").contains("status=IN_PROGRESS");
		assertThat(new Encounter().toString()).contains("patient=null").contains("class=null");
	}

}
