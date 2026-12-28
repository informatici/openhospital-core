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

import org.isf.encounter.TestEncounterClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EncounterClassTest {

	@ParameterizedTest(name = "usingSet={0}")
	@ValueSource(booleans = { false, true })
	void setup_shouldBuildTheClass_whenBuiltEitherWay(boolean usingSet) {
		// when:
		EncounterClass encounterClass = new TestEncounterClass().setup(usingSet);

		// then:
		new TestEncounterClass().check(encounterClass);
	}

	@Test
	void newClass_shouldAllowOneOpenEncounterAndNoRecord_whenNothingIsSet() {
		// when:
		EncounterClass encounterClass = new EncounterClass();

		// then:
		assertThat(encounterClass.getMaxOpen()).isEqualTo(1);
		assertThat(encounterClass.isAllowOpd()).isFalse();
		assertThat(encounterClass.isAllowAdmission()).isFalse();
		assertThat(encounterClass.isBuiltIn()).isFalse();
	}

	@Test
	void toString_shouldNameTheCodeAndTheRules_whenSet() {
		// given:
		EncounterClass encounterClass = new TestEncounterClass().setup(false);
		encounterClass.setBuiltIn(true);

		// when:
		String text = encounterClass.toString();

		// then:
		assertThat(text).contains("code=TST").contains("maxOpen=1").contains("allowOpd=true").contains("builtIn=true");
	}

}
