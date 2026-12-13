/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2025 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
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
package org.isf.medicals.model;

import java.util.Objects;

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
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotNull;

import org.isf.medtype.model.MedicalType;
import org.isf.utils.db.Auditable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Table(name = "OH_MEDICALDSR")
@EntityListeners(AuditingEntityListener.class)
@AttributeOverride(name = "createdBy", column = @Column(name = "MDSR_CREATED_BY", updatable = false))
@AttributeOverride(name = "createdDate", column = @Column(name = "MDSR_CREATED_DATE", updatable = false))
@AttributeOverride(name = "lastModifiedBy", column = @Column(name = "MDSR_LAST_MODIFIED_BY"))
@AttributeOverride(name = "active", column = @Column(name = "MDSR_ACTIVE"))
@AttributeOverride(name = "lastModifiedDate", column = @Column(name = "MDSR_LAST_MODIFIED_DATE"))
public class Medical extends Auditable<String> implements Comparable<Medical>, Cloneable {

	/**
	 * Code of the medical
	 */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "MDSR_ID")
	private Integer code;

	/**
	 * Code of the product
	 */
	@NotNull
	@Column(name = "MDSR_CODE")
	private String prod_code;

	/**
	 * Type of the medical
	 */
	@NotNull
	@ManyToOne
	@JoinColumn(name = "MDSR_MDSRT_ID_A")
	private MedicalType type;

	/**
	 * Description of the medical
	 */
	@NotNull
	@Column(name = "MDSR_DESC")
	private String description;

	/**
	 * Initial quantity
	 */
	@NotNull
	@Column(name = "MDSR_INI_STOCK_QTI")
	@Deprecated
	private double initialqty;

	/**
	 * Pieces per packet
	 */
	@NotNull
	@Column(name = "MDSR_PCS_X_PCK")
	private Integer pcsperpck;

	/**
	 * Input quantity
	 */
	@NotNull
	@Column(name = "MDSR_IN_QTI")
	private int inqty;

	/**
	 * Out quantity
	 */
	@NotNull
	@Column(name = "MDSR_OUT_QTI")
	private int outqty;

	/**
	 * Minimum quantity
	 */
	@NotNull
	@Column(name = "MDSR_MIN_STOCK_QTI")
	private int minqty;

	/**
	 * Lock control
	 */
	@Version
	@Column(name = "MDSR_LOCK")
	private Integer lock;

	@NotNull
	@Column(name = "MDSR_DELETED", columnDefinition = "char(1) default 'N'")
	private char deleted = 'N'; // flag record deleted ; values are 'Y' OR 'N' default is 'N'

	@Transient
	private volatile int hashCode;

	public Medical() {
	}

	public Medical(Integer code) {
		super();
		this.code = code;
	}
	/**
	 * Constructor
	 */
	public Medical(Integer code, MedicalType type, String prodCode, String description, Integer pcsperpck, int minqty, int inqty, int outqty) {
		super();
		this.code = code;
		this.type = type;
		this.prod_code = prodCode;
		this.description = description;
		this.initialqty = 0.;
		this.pcsperpck = pcsperpck;
		this.minqty = minqty;
		this.inqty = inqty;
		this.outqty = outqty;
	}

	public double getTotalQuantity() {
		return initialqty + inqty - outqty;
	}

	public Integer getCode() {
		return code;
	}

	public void setCode(Integer code) {
		this.code = code;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	@Deprecated
	public double getInitialqty() {
		return initialqty;
	}

	public int getInqty() {
		return inqty;
	}

	public void setInqty(int inqty) {
		this.inqty = inqty;
	}
	public int getMinqty() {
		return minqty;
	}

	public void setMinqty(int minqty) {
		this.minqty = minqty;
	}

	public Integer getLock() {
		return lock;
	}

	public void setLock(Integer lock) {
		this.lock = lock;
	}

	public int getOutqty() {
		return outqty;
	}

	public void setOutqty(int outqty) {
		this.outqty = outqty;
	}

	public MedicalType getType() {
		return type;
	}

	public void setType(MedicalType type) {
		this.type = type;
	}

	public String getProdCode() {
		return prod_code;
	}

	public void setProdCode(String prodCode) {
		this.prod_code = prodCode;
	}

	public Integer getPcsperpck() {
		return pcsperpck;
	}

	public void setPcsperpck(Integer pcsperpck) {
		this.pcsperpck = pcsperpck;
	}

	public char getDeleted() {
		return deleted;
	}

	public void setDeleted(char deleted) {
		this.deleted = deleted;
	}

	@Override
	public boolean equals(Object anObject) {
        if (this == anObject) {
            return true;
        }
        if (!(anObject instanceof Medical other)) {
            return false;
        }
        if (!Objects.equals(getProdCode(), other.getProdCode())) {
            return false;
        }
        boolean descEqual = (getDescription() == null && other.getDescription() == null)
                || (getDescription() != null && getDescription().equalsIgnoreCase(other.getDescription()));
        return Objects.equals(getCode(), other.getCode())
                && descEqual
                && Objects.equals(getType(), other.getType())
                && getInitialqty() == other.getInitialqty()
                && getInqty() == other.getInqty()
                && getOutqty() == other.getOutqty();
    }

	@Override
	public String toString() {
		return getDescription();
	}

	@Override
	public int compareTo(Medical o) {
		return this.description.compareTo(o.getDescription());
	}

	@Override
	public int hashCode() {
		if (this.hashCode == 0) {
			final int m = 23;
			int c = 133;

			c = m * c + Objects.hashCode(code);

			this.hashCode = c;
		}

		return this.hashCode;
	}

	@Override
	public Object clone() throws CloneNotSupportedException {
		return super.clone();
	}
}
