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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.isf.OHCoreTestCase;
import org.isf.encounter.TestEncounterClass;
import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.service.EncounterClassIoOperationRepository;
import org.isf.generaldata.GeneralData;
import org.isf.patient.TestPatient;
import org.isf.patient.model.Patient;
import org.isf.patient.service.PatientIoOperationRepository;
import org.isf.utils.exception.OHDataValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Opens encounters from several threads at once. The test runs outside a test transaction, so that every opening runs in
 * its own transaction and they really compete for the patient lock.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EncounterBrowserManagerConcurrencyTest extends OHCoreTestCase {

	private static final int THREADS = 8;

	@Autowired
	EncounterBrowserManager encounterBrowserManager;
	@Autowired
	EncounterClassIoOperationRepository encounterClassIoOperationRepository;
	@Autowired
	PatientIoOperationRepository patientIoOperationRepository;
	@Autowired
	PlatformTransactionManager transactionManager;

	@BeforeAll
	static void setUpClass() {
		GeneralData.PATIENTPHOTOSTORAGE = "DB";
	}

	@BeforeEach
	@AfterEach
	void cleanUp() {
		new TransactionTemplate(transactionManager).executeWithoutResult(status -> cleanH2InMemoryDb());
	}

	@Test
	void openEncounter_shouldNotExceedTheClassLimit_whenOpenedConcurrently() throws Exception {
		// given:
		Patient patient = patientIoOperationRepository.saveAndFlush(new TestPatient().setup(false));
		EncounterClass ambulatory = encounterClassIoOperationRepository.saveAndFlush(new TestEncounterClass().setup("AMB", true, false, false));
		assertThat(ambulatory.getMaxOpen()).isEqualTo(1);

		// when:
		ExecutorService executor = Executors.newFixedThreadPool(THREADS);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Boolean>> results = new ArrayList<>();
		try {
			for (int i = 0; i < THREADS; i++) {
				results.add(executor.submit(() -> {
					start.await();
					try {
						encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
						return true;
					} catch (OHDataValidationException e) {
						return false;
					}
				}));
			}
			start.countDown();
			int opened = 0;
			for (Future<Boolean> result : results) {
				if (result.get(30, TimeUnit.SECONDS)) {
					opened++;
				}
			}

			// then:
			assertThat(opened).isEqualTo(1);
			assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).hasSize(1);
		} finally {
			executor.shutdownNow();
		}
	}

}
