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
package org.isf.medicalstockward.model;

import org.isf.utils.pii.PersonallyIdentifiableInformation;

/**
 * The patient data copied in a {@link MovementWard}, overwritten when the patient is anonymized: the description of a
 * movement to a patient is the patient name.
 */
public enum MovementWardPii implements PersonallyIdentifiableInformation<MovementWard> {

	DESCRIPTION;

	@Override
	public String get(MovementWard movementWard) {
		return movementWard.getDescription();
	}

	@Override
	public void set(MovementWard movementWard, String value) {
		movementWard.setDescription(value);
	}
}
