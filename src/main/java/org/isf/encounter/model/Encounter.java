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

import java.time.LocalDateTime;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.isf.patient.model.Patient;
import org.isf.utils.db.Auditable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One attendance or one admission of a patient: the identity everything done during it points to (the OPD or the
 * admission, laboratory tests, therapies, operations, ward dispensing, charge lines, examinations).
 * <p>
 * The activity records point to the encounter, never the reverse, and may also stay standalone. An encounter holds at most
 * one OPD or one admission, never both, and only records of its own patient. It is never physically deleted: an encounter
 * opened in error is {@link EncounterStatus#CANCELLED}.
 * </p>
 * <p>
 * {@link #getEndDate()} is the observed end of the encounter. It is {@code null} while the encounter is in progress, and
 * also on a finished encounter whose end is not known, such as an OPD migrated from before encounters existed: an unknown
 * end is never stood in for by a guessed date.
 * </p>
 */
@Entity
@Table(name = "OH_ENCOUNTER")
@EntityListeners(AuditingEntityListener.class)
@AttributeOverride(name = "createdBy", column = @Column(name = "ENC_CREATED_BY", updatable = false))
@AttributeOverride(name = "createdDate", column = @Column(name = "ENC_CREATED_DATE", updatable = false))
@AttributeOverride(name = "lastModifiedBy", column = @Column(name = "ENC_LAST_MODIFIED_BY"))
@AttributeOverride(name = "active", column = @Column(name = "ENC_ACTIVE"))
@AttributeOverride(name = "lastModifiedDate", column = @Column(name = "ENC_LAST_MODIFIED_DATE"))
public class Encounter extends Auditable<String> {

	public static final int CANCEL_REASON_LENGTH = 255;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ENC_ID")
	private int id;

	@ManyToOne(optional = false)
	@JoinColumn(name = "ENC_PAT_ID", referencedColumnName = "PAT_ID", nullable = false)
	private Patient patient;

	@ManyToOne(optional = false)
	@JoinColumn(name = "ENC_ENCL_ID", referencedColumnName = "ENCL_ID", nullable = false)
	private EncounterClass encounterClass;

	@Enumerated(EnumType.STRING)
	@Column(name = "ENC_STATUS", length = 20, nullable = false)
	private EncounterStatus status;

	@Column(name = "ENC_DATE_START", nullable = false)
	private LocalDateTime startDate;

	@Column(name = "ENC_DATE_END")
	private LocalDateTime endDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "ENC_CLOSE_REASON", length = 20)
	private EncounterCloseReason closeReason;

	@Column(name = "ENC_CLOSED_BY", length = 50)
	private String closedBy;

	@Column(name = "ENC_CANCEL_REASON", length = CANCEL_REASON_LENGTH)
	private String cancelReason;

	@Enumerated(EnumType.STRING)
	@Column(name = "ENC_CREATION_SOURCE", length = 20, nullable = false)
	private EncounterCreationSource creationSource;

	/** The last relevant activity recorded in the encounter, which is not the last update of this row. */
	@Column(name = "ENC_LAST_ACTIVITY", nullable = false)
	private LocalDateTime lastActivity;

	@Version
	@Column(name = "ENC_VERSION", nullable = false)
	private int version;

	public Encounter() {
		super();
	}

	public Encounter(Patient patient, EncounterClass encounterClass) {
		super();
		this.patient = patient;
		this.encounterClass = encounterClass;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public Patient getPatient() {
		return patient;
	}

	public void setPatient(Patient patient) {
		this.patient = patient;
	}

	public EncounterClass getEncounterClass() {
		return encounterClass;
	}

	public void setEncounterClass(EncounterClass encounterClass) {
		this.encounterClass = encounterClass;
	}

	public EncounterStatus getStatus() {
		return status;
	}

	public void setStatus(EncounterStatus status) {
		this.status = status;
	}

	public LocalDateTime getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDateTime startDate) {
		this.startDate = startDate;
	}

	public LocalDateTime getEndDate() {
		return endDate;
	}

	public void setEndDate(LocalDateTime endDate) {
		this.endDate = endDate;
	}

	public EncounterCloseReason getCloseReason() {
		return closeReason;
	}

	public void setCloseReason(EncounterCloseReason closeReason) {
		this.closeReason = closeReason;
	}

	public String getClosedBy() {
		return closedBy;
	}

	public void setClosedBy(String closedBy) {
		this.closedBy = closedBy;
	}

	public String getCancelReason() {
		return cancelReason;
	}

	public void setCancelReason(String cancelReason) {
		this.cancelReason = cancelReason;
	}

	public EncounterCreationSource getCreationSource() {
		return creationSource;
	}

	public void setCreationSource(EncounterCreationSource creationSource) {
		this.creationSource = creationSource;
	}

	public LocalDateTime getLastActivity() {
		return lastActivity;
	}

	public void setLastActivity(LocalDateTime lastActivity) {
		this.lastActivity = lastActivity;
	}

	public int getVersion() {
		return version;
	}

	public void setVersion(int version) {
		this.version = version;
	}

	/**
	 * @return {@code true} while the encounter is in progress.
	 */
	public boolean isOpen() {
		return status == EncounterStatus.IN_PROGRESS;
	}

	@Override
	public String toString() {
		return "Encounter [id=" + id + ", patient=" + (patient == null ? null : patient.getCode()) + ", class="
						+ (encounterClass == null ? null : encounterClass.getCode()) + ", status=" + status + ", startDate=" + startDate + ", endDate="
						+ endDate + ", closeReason=" + closeReason + ", creationSource=" + creationSource + "]";
	}

}
