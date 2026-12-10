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

import java.time.LocalDateTime;

import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.model.EncounterCreationSource;
import org.isf.encounter.model.EncounterStatus;
import org.isf.patient.model.Patient;

public class TestEncounter {

	public static final LocalDateTime START_DATE = LocalDateTime.of(2026, 1, 5, 8, 30);

	/**
	 * @return an encounter in progress since {@link #START_DATE}, ready to be saved directly through the repository.
	 */
	public Encounter setup(Patient patient, EncounterClass encounterClass, boolean usingSet) {
		Encounter encounter;
		if (usingSet) {
			encounter = new Encounter();
			encounter.setPatient(patient);
			encounter.setEncounterClass(encounterClass);
		} else {
			// Create Encounter with all parameters
			encounter = new Encounter(patient, encounterClass);
		}
		encounter.setStatus(EncounterStatus.IN_PROGRESS);
		encounter.setStartDate(START_DATE);
		encounter.setLastActivity(START_DATE);
		encounter.setCreationSource(EncounterCreationSource.MANUAL);
		return encounter;
	}

	public void check(Encounter encounter) {
		assertThat(encounter.getPatient()).isNotNull();
		assertThat(encounter.getEncounterClass()).isNotNull();
		assertThat(encounter.getStatus()).isEqualTo(EncounterStatus.IN_PROGRESS);
		assertThat(encounter.getStartDate()).isEqualTo(START_DATE);
		assertThat(encounter.getEndDate()).isNull();
		assertThat(encounter.getLastActivity()).isEqualTo(START_DATE);
		assertThat(encounter.getCreationSource()).isEqualTo(EncounterCreationSource.MANUAL);
	}

}
