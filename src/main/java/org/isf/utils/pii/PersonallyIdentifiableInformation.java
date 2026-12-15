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
package org.isf.utils.pii;

/**
 * A field of an entity that can identify a patient: it is overwritten when the patient is anonymized.
 * Each module lists its own fields in an enum implementing this interface.
 *
 * @param <T> the entity holding the field
 */
public interface PersonallyIdentifiableInformation<T> {

	/** Written over the free-text fields when a patient is anonymized. */
	String ANONYMIZED_TEXT = "ANONYMIZED";

	String get(T entity);

	void set(T entity, String value);

	/** The value written by {@link #anonymize(Object)}. */
	default String anonymizedValue() {
		return ANONYMIZED_TEXT;
	}

	default void anonymize(T entity) {
		set(entity, anonymizedValue());
	}

	/** Anonymizes every field listed by the given enum. */
	static <T, E extends Enum<E> & PersonallyIdentifiableInformation<T>> void anonymizeAll(Class<E> fields, T entity) {
		for (E field : fields.getEnumConstants()) {
			field.anonymize(entity);
		}
	}
}
