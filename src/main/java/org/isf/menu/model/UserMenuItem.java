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

import jakarta.persistence.Column;
import jakarta.persistence.ColumnResult;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityResult;
import jakarta.persistence.FieldResult;
import jakarta.persistence.Id;
import jakarta.persistence.SqlResultSetMapping;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;

import org.hibernate.type.YesNoConverter;
import org.isf.generaldata.MessageBundle;
import org.springframework.data.annotation.Transient;

@Entity
@Table(name="OH_MENUITEM")
@SqlResultSetMapping(name="UserMenuItemWithStatus",
	entities={
	    @EntityResult(entityClass=UserMenuItem.class, fields={
                @FieldResult(name="code", column="MNI_ID_A"),
                @FieldResult(name="buttonLabel", column="MNI_BTN_LABEL"), 
                @FieldResult(name="altLabel", column="MNI_LABEL"),
                @FieldResult(name="tooltip", column="MNI_TOOLTIP"),
                @FieldResult(name="shortcut", column="MNI_SHORTCUT"),
                @FieldResult(name="mySubmenu", column="MNI_SUBMENU"),
                @FieldResult(name="myClass", column="MNI_CLASS"),
                @FieldResult(name="isASubMenu", column="MNI_IS_SUBMENU"),
                @FieldResult(name="isActive", column="IS_ACTIVE"),
                @FieldResult(name="position", column="MNI_POSITION")})},
	columns={
	    @ColumnResult(name="is_active")}
	)
public class UserMenuItem {

	@Id 
	@Column(name="MNI_ID_A")	
	private String 	code;

	@NotNull
	@Column(name="MNI_BTN_LABEL")
	private String 	buttonLabel;

	@NotNull
	@Column(name="MNI_LABEL")
	private String 	altLabel;

	@Column(name="MNI_TOOLTIP")
	private String 	tooltip;

	@Column(name="MNI_SHORTCUT")
	private char	shortcut;

	@NotNull
	@Column(name="MNI_SUBMENU")
	private String	mySubmenu;

	@NotNull
	@Column(name="MNI_CLASS")
	private String	myClass;

	@Convert(converter = YesNoConverter.class)
	@NotNull
	@Column(name="MNI_IS_SUBMENU")
	private boolean	isASubMenu;

	@NotNull
	@Column(name="MNI_POSITION")
	private int 	position;

	@Transient
	private boolean isActive;
	
	@Transient
	private volatile int hashCode;
	
	public UserMenuItem() {
		super();
	}

	public UserMenuItem(String code, String buttonLabel, String altLabel, String tooltip, char shortcut, String mySubmenu, String myClass, boolean isASubMenu,
			int position, boolean isActive) {
		super();
		this.code = code;
		this.buttonLabel = buttonLabel;
		this.altLabel = altLabel;
		this.tooltip = tooltip;
		this.shortcut = shortcut;
		this.mySubmenu = mySubmenu;
		this.myClass = myClass;
		this.isASubMenu = isASubMenu;
		this.position = position;
		this.isActive = isActive;
	}
	
	public String getAltLabel() {
		return MessageBundle.getMessage(altLabel); 
	}
	public void setAltLabel(String altLabel) {
		this.altLabel = altLabel;
	}
	public String getButtonLabel() {
		return MessageBundle.getMessage(buttonLabel);
	}
	public void setButtonLabel(String buttonLabel) {
		this.buttonLabel = buttonLabel;
	}
	public String getCode() {
		return code;
	}
	public void setCode(String code) {
		this.code = code;
	}
	public boolean isActive() {
		return isActive;
	}
	public void setActive(boolean isActive) {
		this.isActive = isActive;
	}
	public boolean isASubMenu() {
		return isASubMenu;
	}
	public void setASubMenu(boolean isASubMenu) {
		this.isASubMenu = isASubMenu;
	}
	public String getMyClass() {
		return myClass;
	}
	public void setMyClass(String myClass) {
		this.myClass = myClass;
	}
	public String getMySubmenu() {
		return mySubmenu;
	}
	public void setMySubmenu(String mySubmenu) {
		this.mySubmenu = mySubmenu;
	}
	public int getPosition() {
		return position;
	}
	public void setPosition(int position) {
		this.position = position;
	}
	public char getShortcut() {
		return shortcut;
	}
	public void setShortcut(char shortcut) {
		this.shortcut = shortcut;
	}
	public String getTooltip() {
		return tooltip;
	}
	public void setTooltip(String tooltip) {
		this.tooltip = tooltip;
	}

	@Override
	public boolean equals(Object anObject) {
        if (this == anObject) {
            return true;
        }
        if (!(anObject instanceof UserMenuItem other)) {
            return false;
        }
        boolean labelEqual = (getButtonLabel() == null && other.getButtonLabel() == null)
                || (getButtonLabel() != null && getButtonLabel().equalsIgnoreCase(other.getButtonLabel()));
        return Objects.equals(getCode(), other.getCode())
                && labelEqual
                && Objects.equals(getAltLabel(), other.getAltLabel())
                && Objects.equals(getTooltip(), other.getTooltip())
                && getShortcut() == other.getShortcut()
                && Objects.equals(getMySubmenu(), other.getMySubmenu())
                && Objects.equals(getMyClass(), other.getMyClass())
                && isASubMenu() == other.isASubMenu()
                && getPosition() == other.getPosition()
                && isActive() == other.isActive();
    }

	@Override
	public String toString() {
		return getButtonLabel();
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

}
