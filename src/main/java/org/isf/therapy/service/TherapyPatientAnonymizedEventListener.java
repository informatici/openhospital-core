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
package org.isf.therapy.service;

import org.isf.patient.model.PatientAnonymizedEvent;
import org.isf.sms.service.SmsOperations;
import org.isf.utils.exception.OHServiceException;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TherapyPatientAnonymizedEventListener {

	private final SmsOperations smsOperations;

	public TherapyPatientAnonymizedEventListener(SmsOperations smsOperations) {
		this.smsOperations = smsOperations;
	}

	@EventListener
	@Transactional
	public void handle(PatientAnonymizedEvent patientAnonymizedEvent) throws OHServiceException {
		smsOperations.anonymizeByModuleModuleID("therapy", String.valueOf(patientAnonymizedEvent.patient().getCode()));
	}
}
