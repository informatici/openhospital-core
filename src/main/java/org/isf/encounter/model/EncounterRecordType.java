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

/**
 * The kinds of activity record that can belong to an {@link Encounter}, each with the table and columns that hold it.
 * <p>
 * {@code patientQuery} returns the patient a record belongs to, or nothing when the record has no patient: such a record
 * can never be attached, because whether it belongs to the patient of the encounter cannot be checked.
 * {@code validCondition} tells a record still in force from one deactivated, deleted or invalidated.
 * </p>
 */
public enum EncounterRecordType {

	OPD("OH_OPD", "OPD_ID", "OPD_ENC_ID", "select OPD_PAT_ID from OH_OPD where OPD_ID = ?1",
					"OPD_ACTIVE = 1"),

	ADMISSION("OH_ADMISSION", "ADM_ID", "ADM_ENC_ID", "select ADM_PAT_ID from OH_ADMISSION where ADM_ID = ?1",
					"ADM_ACTIVE = 1 and ADM_DELETED = 'N'"),

	LABORATORY("OH_LABORATORY", "LAB_ID", "LAB_ENC_ID", "select LAB_PAT_ID from OH_LABORATORY where LAB_ID = ?1",
					"LAB_ACTIVE = 1 and lower(coalesce(LAB_STATUS, '')) not in ('deleted', 'invalid')"),

	THERAPY("OH_THERAPIES", "THR_ID", "THR_ENC_ID", "select THR_PAT_ID from OH_THERAPIES where THR_ID = ?1",
					"THR_ACTIVE = 1"),

	/** An operation names its patient through the OPD or the admission it was recorded in. */
	OPERATION("OH_OPERATIONROW", "OPER_ID_A", "OPER_ENC_ID",
					"select coalesce(a.ADM_PAT_ID, o.OPD_PAT_ID) from OH_OPERATIONROW r"
									+ " left join OH_ADMISSION a on a.ADM_ID = r.OPER_ADMISSION_ID"
									+ " left join OH_OPD o on o.OPD_ID = r.OPER_OPD_ID"
									+ " where r.OPER_ID_A = ?1",
					"OPER_ACTIVE = 1"),

	/** A ward movement has a patient only when the medical was given to one. */
	WARD_MOVEMENT("OH_MEDICALDSRSTOCKMOVWARD", "MMVN_ID", "MMVN_ENC_ID",
					"select MMVN_PAT_ID from OH_MEDICALDSRSTOCKMOVWARD where MMVN_ID = ?1",
					"MMVN_ACTIVE = 1"),

	/** A bill line names its patient through its bill. */
	BILL_ITEM("OH_BILLITEMS", "BLI_ID", "BLI_ENC_ID",
					"select b.BLL_ID_PAT from OH_BILLITEMS i join OH_BILLS b on b.BLL_ID = i.BLI_ID_BILL where i.BLI_ID = ?1",
					"BLI_ACTIVE = 1 and exists (select 1 from OH_BILLS b where b.BLL_ID = BLI_ID_BILL and coalesce(b.BLL_STATUS, '') <> 'D')"),

	EXAMINATION("OH_PATIENTEXAMINATION", "PEX_ID", "PEX_ENC_ID", "select PEX_PAT_ID from OH_PATIENTEXAMINATION where PEX_ID = ?1",
					"PEX_ACTIVE = 1");

	private final String table;
	private final String idColumn;
	private final String encounterColumn;
	private final String patientQuery;
	private final String validCondition;

	EncounterRecordType(String table, String idColumn, String encounterColumn, String patientQuery, String validCondition) {
		this.table = table;
		this.idColumn = idColumn;
		this.encounterColumn = encounterColumn;
		this.patientQuery = patientQuery;
		this.validCondition = validCondition;
	}

	public String getTable() {
		return table;
	}

	public String getIdColumn() {
		return idColumn;
	}

	public String getEncounterColumn() {
		return encounterColumn;
	}

	public String getPatientQuery() {
		return patientQuery;
	}

	/**
	 * @return the SQL condition, on the columns of {@link #getTable()}, that a record still in force meets: one neither
	 * deactivated, nor deleted, nor invalidated. Such a record keeps its encounter from being cancelled.
	 */
	public String getValidCondition() {
		return validCondition;
	}

	/**
	 * @return {@code true} for the OPD and the admission, which are the encounter itself in their setting: an encounter
	 * holds at most one of them, never both.
	 */
	public boolean isEncounterDefining() {
		return this == OPD || this == ADMISSION;
	}

}
