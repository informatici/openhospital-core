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
package org.isf.stat.dto;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * The values the user fills in to launch a stat report: a period ({@code dateFrom}/{@code dateTo}) for the reports expecting {@code fromdate}/{@code todate},
 * or a {@code month}/{@code year} for the others. Only the values expected by the launched report are used.
 */
public class ReportInputValuesDto implements Serializable {

	private LocalDate dateFrom;
	private LocalDate dateTo;
	private Integer month;
	private Integer year;

	public ReportInputValuesDto() {
	}

	public ReportInputValuesDto(LocalDate dateFrom, LocalDate dateTo, Integer month, Integer year) {
		this.dateFrom = dateFrom;
		this.dateTo = dateTo;
		this.month = month;
		this.year = year;
	}

	public LocalDate getDateFrom() {
		return dateFrom;
	}

	public void setDateFrom(LocalDate dateFrom) {
		this.dateFrom = dateFrom;
	}

	public LocalDate getDateTo() {
		return dateTo;
	}

	public void setDateTo(LocalDate dateTo) {
		this.dateTo = dateTo;
	}

	public Integer getMonth() {
		return month;
	}

	public void setMonth(Integer month) {
		this.month = month;
	}

	public Integer getYear() {
		return year;
	}

	public void setYear(Integer year) {
		this.year = year;
	}
}
