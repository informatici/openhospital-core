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
 * The patient data copied in a {@link MovementWardLog}, overwritten when the patient is anonymized: the log keeps the
 * description of the deleted movement, which for a movement to a patient is the patient name.
 */
public enum MovementWardLogPii implements PersonallyIdentifiableInformation<MovementWardLog> {

	DESCRIPTION;

	@Override
	public String get(MovementWardLog movementWardLog) {
		return movementWardLog.getDescription();
	}

	@Override
	public void set(MovementWardLog movementWardLog, String value) {
		movementWardLog.setDescription(value);
	}
}
