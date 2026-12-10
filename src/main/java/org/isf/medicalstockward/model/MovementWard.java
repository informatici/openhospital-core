/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2024 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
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

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotNull;

import org.isf.medicals.model.Medical;
import org.isf.medicalstock.model.Lot;
import org.isf.patient.model.Patient;
import org.isf.utils.db.Auditable;
import org.isf.utils.time.TimeTools;
import org.isf.ward.model.Ward;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Table(name = "OH_MEDICALDSRSTOCKMOVWARD")
@EntityListeners(AuditingEntityListener.class)
@AttributeOverride(name = "createdBy", column = @Column(name = "MMVN_CREATED_BY", updatable = false))
@AttributeOverride(name = "createdDate", column = @Column(name = "MMVN_CREATED_DATE", updatable = false))
@AttributeOverride(name = "lastModifiedBy", column = @Column(name = "MMVN_LAST_MODIFIED_BY"))
@AttributeOverride(name = "active", column = @Column(name = "MMVN_ACTIVE"))
@AttributeOverride(name = "lastModifiedDate", column = @Column(name = "MMVN_LAST_MODIFIED_DATE"))
public class MovementWard extends Auditable<String> {

	/**
	 * The {@link org.isf.encounter.model.Encounter} this ward movement belongs to, or {@code null} when it is standalone.
	 * Read only: the association is set and removed only through {@code EncounterBrowserManager}, so that an ordinary
	 * update of the ward movement never detaches it.
	 */
	@Column(name = "MMVN_ENC_ID", insertable = false, updatable = false)
	private Integer encounterId;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "MMVN_ID")
	private int code;

	@NotNull
	@ManyToOne
	@JoinColumn(name = "MMVN_WRD_ID_A")
	private Ward ward;

	@ManyToOne
	@JoinColumn(name = "MMVN_LT_ID")
	private Lot lot;

	@NotNull
	@Column(name = "MMVN_DATE") // SQL type: datetime
	private LocalDateTime date;

	@NotNull
	@Column(name = "MMVN_IS_PATIENT")
	private boolean isPatient;

	@ManyToOne
	@JoinColumn(name = "MMVN_PAT_ID")
	private Patient patient;

	@Column(name = "MMVN_PAT_AGE")
	private int age;

	@Column(name = "MMVN_PAT_WEIGHT")
	private float weight;

	@NotNull
	@Column(name = "MMVN_DESC")
	private String description;

	@ManyToOne
	@JoinColumn(name = "MMVN_MDSR_ID")
	private Medical medical;

	@NotNull
	@Column(name = "MMVN_MDSR_QTY", precision = 19, scale = 2)
	private BigDecimal quantity;

	@NotNull
	@Column(name = "MMVN_MDSR_UNITS")
	private String units;

	@Transient
	private volatile int hashCode;

	@ManyToOne
	@JoinColumn(name = "MMVN_WRD_ID_A_TO")
	private Ward wardTo;

	@ManyToOne
	@JoinColumn(name = "MMVN_WRD_ID_A_FROM")
	private Ward wardFrom;

	public MovementWard() {
	}

	/**
	 * 
	 * @param ward
	 * @param date
	 * @param isPatient
	 * @param patient
	 * @param age
	 * @param weight
	 * @param description
	 * @param medical
	 * @param quantity
	 * @param units
	 */
	public MovementWard(Ward ward, LocalDateTime date, boolean isPatient, Patient patient, int age, float weight, String description, Medical medical,
					BigDecimal quantity, String units) {
		super();
		this.ward = ward;
		this.date = TimeTools.truncateToSeconds(date);
		this.isPatient = isPatient;
		this.patient = patient;
		this.age = age;
		this.weight = weight;
		this.description = description;
		this.medical = medical;
		this.quantity = quantity;
		this.units = units;
	}

	public MovementWard(Ward ward, LocalDateTime date, boolean isPatient, Patient patient, int age, float weight, String description, Medical medical,
					BigDecimal quantity, String units, Lot lot) {
		super();
		this.ward = ward;
		this.date = TimeTools.truncateToSeconds(date);
		this.isPatient = isPatient;
		this.patient = patient;
		this.age = age;
		this.weight = weight;
		this.description = description;
		this.medical = medical;
		this.quantity = quantity;
		this.units = units;
		this.lot = lot;
	}

	/**
	 * 
	 * @param ward
	 * @param date
	 * @param isPatient
	 * @param patient
	 * @param age
	 * @param weight
	 * @param description
	 * @param medical
	 * @param quantity
	 * @param units
	 * @param wardTo
	 * @param wardFrom
	 */
	public MovementWard(Ward ward, LocalDateTime date, boolean isPatient, Patient patient, int age, float weight, String description, Medical medical,
					BigDecimal quantity, String units, Ward wardTo, Ward wardFrom, Lot lot) {
		super();
		this.ward = ward;
		this.date = TimeTools.truncateToSeconds(date);
		this.isPatient = isPatient;
		this.patient = patient;
		this.age = age;
		this.weight = weight;
		this.description = description;
		this.medical = medical;
		this.quantity = quantity;
		this.units = units;
		this.wardTo = wardTo;
		this.wardFrom = wardFrom;
		this.lot = lot;
	}

	public MovementWard(LocalDateTime date, Ward ward, Lot lot, String description, Medical medical, BigDecimal quantity, String units) {
		super();
		this.date = date;
		this.ward = ward;
		this.lot = lot;
		this.description = description;
		this.medical = medical;
		this.quantity = quantity;
		this.units = units;
	}

	public int getCode() {
		return code;
	}

	public Medical getMedical() {
		return medical;
	}

	public LocalDateTime getDate() {
		return date;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public Ward getWard() {
		return ward;
	}

	public void setWard(Ward ward) {
		this.ward = ward;
	}

	public Lot getLot() {
		return lot;
	}

	public void setlot(Lot lot) {
		this.lot = lot;
	}

	public boolean isPatient() {
		return isPatient;
	}

	public void setPatient(boolean isPatient) {
		this.isPatient = isPatient;
	}

	public Patient getPatient() {
		return patient;
	}

	public void setPatient(Patient patient) {
		this.patient = patient;
	}

	public int getAge() {
		return age;
	}

	public void setAge(int age) {
		this.age = age;
	}

	public float getWeight() {
		return weight;
	}

	public void setWeight(float weight) {
		this.weight = weight;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getUnits() {
		return units;
	}

	public void setUnits(String units) {
		this.units = units;
	}

	public void setDate(LocalDateTime date) {
		this.date = TimeTools.truncateToSeconds(date);
	}

	public void setQuantity(BigDecimal quantity) {
		this.quantity = quantity;
	}

	public void setCode(int aCode) {
		code = aCode;
	}

	public void setMedical(Medical aMedical) {
		medical = aMedical;
	}

	public Ward getWardTo() {
		return wardTo;
	}

	public void setWardTo(Ward wardTo) {
		this.wardTo = wardTo;
	}

	public Ward getWardFrom() {
		return wardFrom;
	}

	public void setWardFrom(Ward wardFrom) {
		this.wardFrom = wardFrom;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof MovementWard movement)) {
			return false;
		}
		return (this.getCode() == movement.getCode());
	}

	@Override
	public int hashCode() {
		if (this.hashCode == 0) {
			final int m = 23;
			int c = 133;

			c = m * c + code;

			this.hashCode = c;
		}
		return this.hashCode;
	}

	public Integer getEncounterId() {
		return encounterId;
	}

}
