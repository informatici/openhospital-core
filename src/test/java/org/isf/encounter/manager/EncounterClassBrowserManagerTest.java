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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.isf.OHCoreTestCase;
import org.isf.encounter.TestEncounterClass;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.service.EncounterClassIoOperationRepository;
import org.isf.utils.exception.OHDataValidationException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EncounterClassBrowserManagerTest extends OHCoreTestCase {

	private static TestEncounterClass testEncounterClass;

	@Autowired
	EncounterClassBrowserManager encounterClassBrowserManager;
	@Autowired
	EncounterClassIoOperationRepository encounterClassIoOperationRepository;

	@BeforeAll
	static void setUpClass() {
		testEncounterClass = new TestEncounterClass();
	}

	@BeforeEach
	void setUp() {
		cleanH2InMemoryDb();
	}

	@Test
	void newEncounterClass_shouldSaveItTrimmedAndNotBuiltIn_whenValid() throws Exception {
		// given:
		EncounterClass encounterClass = testEncounterClass.setup("  DAY ", true, false, false);
		encounterClass.setBuiltIn(true);

		// when:
		EncounterClass saved = encounterClassBrowserManager.newEncounterClass(encounterClass);

		// then:
		assertThat(saved.getId()).isPositive();
		assertThat(saved.getCode()).isEqualTo("DAY");
		assertThat(saved.isBuiltIn()).isFalse();
		assertThat(encounterClassBrowserManager.getEncounterClass("DAY")).isNotNull();
		assertThat(encounterClassBrowserManager.getEncounterClass("NONE")).isNull();
	}

	@Test
	void newEncounterClass_shouldReportEveryError_whenFieldsAreMissing() {
		// given:
		EncounterClass encounterClass = new EncounterClass(" ", null, "", -1, false, false);

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.newEncounterClass(encounterClass))
						.isInstanceOf(OHDataValidationException.class)
						.satisfies(e -> assertThat(((OHDataValidationException) e).getMessages()).hasSize(4));
	}

	@Test
	void newEncounterClass_shouldFail_whenFieldsAreTooLong() {
		// given:
		EncounterClass encounterClass = new EncounterClass("C".repeat(EncounterClass.CODE_LENGTH + 1), "D".repeat(EncounterClass.DESCRIPTION_LENGTH + 1),
						"F".repeat(EncounterClass.FHIR_CODE_LENGTH + 1), 1, false, false);

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.newEncounterClass(encounterClass))
						.isInstanceOf(OHDataValidationException.class)
						.satisfies(e -> assertThat(((OHDataValidationException) e).getMessages()).hasSize(3));
	}

	@Test
	void newEncounterClass_shouldFail_whenTheCodeIsInUse() throws Exception {
		// given:
		encounterClassBrowserManager.newEncounterClass(testEncounterClass.setup("DAY", true, false, false));

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.newEncounterClass(testEncounterClass.setup("DAY", false, true, false)))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void getEncounterClasses_shouldOrderByCode_whenSeveral() throws Exception {
		// given:
		encounterClassBrowserManager.newEncounterClass(testEncounterClass.setup("VR", false, false, false));
		encounterClassBrowserManager.newEncounterClass(testEncounterClass.setup("AMB", true, false, false));

		// then:
		assertThat(encounterClassBrowserManager.getEncounterClasses()).extracting(EncounterClass::getCode).containsExactly("AMB", "VR");
	}

	@Test
	void updateEncounterClass_shouldChangeTheRules_whenBuiltIn() throws Exception {
		// given:
		EncounterClass builtIn = builtIn("AMB");
		entityManager.detach(builtIn);
		builtIn.setMaxOpen(0);
		builtIn.setDescription("Outpatient");
		builtIn.setBuiltIn(false);

		// when:
		EncounterClass saved = encounterClassBrowserManager.updateEncounterClass(builtIn);

		// then:
		assertThat(saved.getMaxOpen()).isZero();
		assertThat(saved.getDescription()).isEqualTo("Outpatient");
		assertThat(saved.isBuiltIn()).isTrue();
	}

	@Test
	void updateEncounterClass_shouldFail_whenTheCodeOfABuiltInClassChanges() throws Exception {
		// given:
		EncounterClass builtIn = builtIn("AMB");
		entityManager.detach(builtIn);
		builtIn.setCode("AMB2");

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.updateEncounterClass(builtIn)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void updateEncounterClass_shouldFail_whenTheFhirCodeOfABuiltInClassChanges() throws Exception {
		// given:
		EncounterClass builtIn = builtIn("AMB");
		entityManager.detach(builtIn);
		builtIn.setFhirCode("EMER");

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.updateEncounterClass(builtIn)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void updateEncounterClass_shouldAllowRenamingTheCode_whenDefinedByTheHospital() throws Exception {
		// given:
		EncounterClass own = encounterClassBrowserManager.newEncounterClass(testEncounterClass.setup("DAY", true, false, false));
		own.setCode("DAYSURG");

		// when:
		EncounterClass saved = encounterClassBrowserManager.updateEncounterClass(own);

		// then:
		assertThat(saved.getCode()).isEqualTo("DAYSURG");
	}

	@Test
	void updateEncounterClass_shouldFail_whenTheClassDoesNotExist() {
		// given:
		EncounterClass missing = testEncounterClass.setup(false);
		missing.setId(424242);

		// then:
		assertThatThrownBy(() -> encounterClassBrowserManager.updateEncounterClass(missing)).isInstanceOf(OHDataValidationException.class);
	}

	private EncounterClass builtIn(String code) {
		EncounterClass encounterClass = testEncounterClass.setup(code, true, false, false);
		encounterClass.setFhirCode(code);
		encounterClass.setBuiltIn(true);
		return encounterClassIoOperationRepository.saveAndFlush(encounterClass);
	}

}
