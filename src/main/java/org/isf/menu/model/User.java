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
package org.isf.menu.model;

import java.util.Objects;

import java.time.LocalDateTime;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotNull;

import org.isf.utils.db.SoftDeletableAuditable;

@Entity
@Table(name = "OH_USER")
@AttributeOverride(name = "createdBy", column = @Column(name = "US_CREATED_BY", updatable = false))
@AttributeOverride(name = "createdDate", column = @Column(name = "US_CREATED_DATE", updatable = false))
@AttributeOverride(name = "lastModifiedBy", column = @Column(name = "US_LAST_MODIFIED_BY"))
@AttributeOverride(name = "lastModifiedDate", column = @Column(name = "US_LAST_MODIFIED_DATE"))
@AttributeOverride(name = "active", column = @Column(name = "US_ACTIVE"))
@AttributeOverride(name = "deletedBy", column = @Column(name = "US_DELETED_BY"))
@AttributeOverride(name = "deletedDate", column = @Column(name = "US_DELETED_DATE"))
public class User extends SoftDeletableAuditable<String> {

	@Id
	@Column(name = "US_ID_A", nullable = false, length = 50)
	private String userName;

	@NotNull
	@ManyToOne
	@JoinColumn(name = "US_UG_ID_A", nullable = false)
	private UserGroup userGroupName;

	@NotNull
	// 60 is the BCrypt hash output length; the GUI caps the raw password at 72 chars, the maximum BCrypt processes
	@Column(name = "US_PASSWD", nullable = false, length = 60)
	private String passwd;

	@Column(name = "US_DESC")
	private String desc;

	@Column(name = "US_FAILED_ATTEMPTS")
	private int failedAttempts;

	@Column(name = "US_ACCOUNT_LOCKED")
	private boolean isAccountLocked;

	@Column(name = "US_LOCK_TIME")
	private LocalDateTime lockedTime;

	@Column(name = "US_LAST_LOGIN")
	private LocalDateTime lastLogin;

	@Column(name = "US_DELETED")
	private boolean deleted;

	@Column(name = "US_PASSWD_LAST_CHANGED")
	private LocalDateTime passwdLastChanged;

	@Column(name = "US_PASSWD_MUST_CHANGE")
	private boolean passwdMustChange;

	@Transient
	private volatile int hashCode;

	public User() {
	}

	public User(String aName, UserGroup aGroup, String aPasswd, String aDesc) {
		this.userName = aName;
		this.userGroupName = aGroup;
		this.passwd = aPasswd;
		this.desc = aDesc;
		this.failedAttempts = 0;
		this.isAccountLocked = false;
	}

	public String getDesc() {
		return desc;
	}

	public void setDesc(String desc) {
		this.desc = desc;
	}

	public String getPasswd() {
		return passwd;
	}

	public void setPasswd(String passwd) {
		this.passwd = passwd;
	}

	public UserGroup getUserGroupName() {
		return userGroupName;
	}

	public void setUserGroupName(UserGroup userGroupName) {
		this.userGroupName = userGroupName;
	}

	public String getUserName() {
		return userName;
	}

	public void setUserName(String userName) {
		this.userName = userName;
	}

	public int getFailedAttempts() {
		return failedAttempts;
	}

	public void setFailedAttempts(int failedAttempts) {
		this.failedAttempts = failedAttempts;
	}

	public boolean isAccountLocked() {
		return isAccountLocked;
	}

	public void setAccountLocked(boolean accountLocked) {
		isAccountLocked = accountLocked;
	}

	public LocalDateTime getLockedTime() {
		return lockedTime;
	}

	public void setLockedTime(LocalDateTime lockedTime) {
		this.lockedTime = lockedTime;
	}

	public LocalDateTime getLastLogin() {
		return lastLogin;
	}

	public void setLastLogin(LocalDateTime lastLogin) {
		this.lastLogin = lastLogin;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public void setDeleted(boolean deleted) {
		this.deleted = deleted;
	}

	public LocalDateTime getPasswdLastChanged() {
		return passwdLastChanged;
	}

	public void setPasswdLastChanged(LocalDateTime passwdLastChanged) {
		this.passwdLastChanged = passwdLastChanged;
	}

	public boolean isPasswdMustChange() {
		return passwdMustChange;
	}

	public void setPasswdMustChange(boolean passwdMustChange) {
		this.passwdMustChange = passwdMustChange;
	}

	@Override
	public String toString() {
		return getUserName();
	}

	@Override
	public boolean equals(Object anObject) {
        if (this == anObject) {
            return true;
        }
        if (!(anObject instanceof User other)) {
            return false;
        }
        boolean userEqual = (getUserName() == null && other.getUserName() == null)
                || (getUserName() != null && getUserName().equalsIgnoreCase(other.getUserName()));
        boolean descEqual = (getDesc() == null && other.getDesc() == null)
                || (getDesc() != null && getDesc().equalsIgnoreCase(other.getDesc()));
        return userEqual && descEqual;
    }

	@Override
	public int hashCode() {
		if (this.hashCode == 0) {
			final int m = 23;
			int c = 133;

			c = m * c + Objects.hashCode(userName);

			this.hashCode = c;
		}

		return this.hashCode;
	}

}//class User
