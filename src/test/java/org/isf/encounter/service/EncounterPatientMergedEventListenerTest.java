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
package org.isf.encounter.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.isf.OHCoreTestCase;
import org.isf.encounter.TestEncounter;
import org.isf.encounter.TestEncounterClass;
import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.generaldata.GeneralData;
import org.isf.patient.TestPatient;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientMergedEvent;
import org.isf.patient.service.PatientIoOperationRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

class EncounterPatientMergedEventListenerTest extends OHCoreTestCase {

	@Autowired
	EncounterIoOperationRepository encounterIoOperationRepository;
	@Autowired
	EncounterClassIoOperationRepository encounterClassIoOperationRepository;
	@Autowired
	PatientIoOperationRepository patientIoOperationRepository;
	@Autowired
	ApplicationEventPublisher applicationEventPublisher;

	@BeforeAll
	static void setUpClass() {
		GeneralData.PATIENTPHOTOSTORAGE = "DB";
	}

	@BeforeEach
	void setUp() {
		cleanH2InMemoryDb();
	}

	@Test
	void handle_shouldMoveTheEncountersToTheMergedPatient_whenPatientMergedEventArrives() throws Exception {
		// given:
		Patient obsolete = patientIoOperationRepository.saveAndFlush(new TestPatient().setup(false));
		Patient merged = patientIoOperationRepository.saveAndFlush(new TestPatient().setup(false));
		EncounterClass encounterClass = encounterClassIoOperationRepository.saveAndFlush(new TestEncounterClass().setup(false));
		Encounter encounter = encounterIoOperationRepository.saveAndFlush(new TestEncounter().setup(obsolete, encounterClass, false));

		// when:
		applicationEventPublisher.publishEvent(new PatientMergedEvent(obsolete, merged));
		entityManager.flush();
		entityManager.clear();

		// then:
		assertThat(encounterIoOperationRepository.findById(encounter.getId()).orElseThrow().getPatient().getCode()).isEqualTo(merged.getCode());
		assertThat(encounterIoOperationRepository.findByPatient_CodeOrderByStartDateDesc(obsolete.getCode())).isEmpty();
	}

}
