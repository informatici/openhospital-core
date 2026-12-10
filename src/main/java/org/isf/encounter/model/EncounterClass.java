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

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.isf.utils.db.Auditable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * A kind of {@link Encounter}: ambulatory, inpatient, emergency, or one the hospital defines. The rules an encounter follows
 * come from its class, never from its code: how many may be open at once for one patient, and whether it may hold an OPD or
 * an admission. A new kind of encounter is a new row, not a new table.
 */
@Entity
@Table(name = "OH_ENCOUNTER_CLASS")
@EntityListeners(AuditingEntityListener.class)
@AttributeOverride(name = "createdBy", column = @Column(name = "ENCL_CREATED_BY", updatable = false))
@AttributeOverride(name = "createdDate", column = @Column(name = "ENCL_CREATED_DATE", updatable = false))
@AttributeOverride(name = "lastModifiedBy", column = @Column(name = "ENCL_LAST_MODIFIED_BY"))
@AttributeOverride(name = "active", column = @Column(name = "ENCL_ACTIVE"))
@AttributeOverride(name = "lastModifiedDate", column = @Column(name = "ENCL_LAST_MODIFIED_DATE"))
public class EncounterClass extends Auditable<String> {

	public static final int CODE_LENGTH = 20;
	public static final int DESCRIPTION_LENGTH = 100;
	public static final int FHIR_CODE_LENGTH = 20;

	/** The value of {@link #getMaxOpen()} that sets no limit. */
	public static final int UNLIMITED_OPEN = 0;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ENCL_ID")
	private int id;

	@Column(name = "ENCL_CODE", length = CODE_LENGTH, nullable = false, unique = true)
	private String code;

	@Column(name = "ENCL_DESC", length = DESCRIPTION_LENGTH, nullable = false)
	private String description;

	@Column(name = "ENCL_FHIR_CODE", length = FHIR_CODE_LENGTH, nullable = false)
	private String fhirCode;

	@Column(name = "ENCL_MAX_OPEN", nullable = false)
	private int maxOpen = 1;

	@Column(name = "ENCL_ALLOW_OPD", nullable = false)
	private boolean allowOpd;

	@Column(name = "ENCL_ALLOW_ADMISSION", nullable = false)
	private boolean allowAdmission;

	@Column(name = "ENCL_BUILTIN", nullable = false)
	private boolean builtIn;

	public EncounterClass() {
		super();
	}

	public EncounterClass(String code, String description, String fhirCode, int maxOpen, boolean allowOpd, boolean allowAdmission) {
		super();
		this.code = code;
		this.description = description;
		this.fhirCode = fhirCode;
		this.maxOpen = maxOpen;
		this.allowOpd = allowOpd;
		this.allowAdmission = allowAdmission;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getFhirCode() {
		return fhirCode;
	}

	public void setFhirCode(String fhirCode) {
		this.fhirCode = fhirCode;
	}

	/**
	 * @return how many encounters of this class one patient may have open at once; {@link #UNLIMITED_OPEN} for no limit.
	 */
	public int getMaxOpen() {
		return maxOpen;
	}

	public void setMaxOpen(int maxOpen) {
		this.maxOpen = maxOpen;
	}

	public boolean isAllowOpd() {
		return allowOpd;
	}

	public void setAllowOpd(boolean allowOpd) {
		this.allowOpd = allowOpd;
	}

	public boolean isAllowAdmission() {
		return allowAdmission;
	}

	public void setAllowAdmission(boolean allowAdmission) {
		this.allowAdmission = allowAdmission;
	}

	/**
	 * @return {@code true} for the classes Open Hospital ships with, whose code and FHIR code cannot change.
	 */
	public boolean isBuiltIn() {
		return builtIn;
	}

	public void setBuiltIn(boolean builtIn) {
		this.builtIn = builtIn;
	}

	@Override
	public String toString() {
		return "EncounterClass [id=" + id + ", code=" + code + ", description=" + description + ", fhirCode=" + fhirCode + ", maxOpen=" + maxOpen
						+ ", allowOpd=" + allowOpd + ", allowAdmission=" + allowAdmission + ", builtIn=" + builtIn + "]";
	}

}
