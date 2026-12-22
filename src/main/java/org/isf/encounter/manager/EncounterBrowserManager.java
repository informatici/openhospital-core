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
package org.isf.encounter.manager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.model.EncounterCreationSource;
import org.isf.encounter.model.EncounterRecordType;
import org.isf.encounter.model.EncounterStatus;
import org.isf.encounter.service.EncounterIoOperations;
import org.isf.generaldata.MessageBundle;
import org.isf.patient.model.Patient;
import org.isf.utils.exception.OHDataLockFailureException;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.model.OHExceptionMessage;
import org.isf.utils.time.TimeTools;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The encounters of the patients, and the one place where activity records are attached to them or detached from them.
 * <p>
 * Every rule an association follows is checked here, from the configuration of the class of the encounter: the record
 * belongs to the patient of the encounter, an encounter holds at most one OPD or one admission and never both, and only
 * if its class accepts it. The activity entities expose their encounter read only, so no other path can change it.
 * </p>
 */
@Component
public class EncounterBrowserManager {

	private final EncounterIoOperations ioOperations;

	public EncounterBrowserManager(EncounterIoOperations encounterIoOperations) {
		this.ioOperations = encounterIoOperations;
	}

	/**
	 * @param id the encounter id
	 * @return the {@link Encounter}, or {@code null} if it does not exist.
	 * @throws OHServiceException
	 */
	public Encounter getEncounter(int id) throws OHServiceException {
		return ioOperations.getEncounter(id).orElse(null);
	}

	/**
	 * @param patientCode the patient code
	 * @return every {@link Encounter} of the patient, cancelled ones included, the most recent first.
	 * @throws OHServiceException
	 */
	public List<Encounter> getEncounters(int patientCode) throws OHServiceException {
		return ioOperations.getEncounters(patientCode);
	}

	/**
	 * @param patientCode the patient code
	 * @return the {@link Encounter}s of the patient still in progress, the oldest first.
	 * @throws OHServiceException
	 */
	public List<Encounter> getOpenEncounters(int patientCode) throws OHServiceException {
		return ioOperations.getOpenEncounters(patientCode);
	}

	/**
	 * Open a new {@link Encounter} for its patient, in progress from its start date, or from now when it has none.
	 * <p>
	 * The patient is locked while the open encounters of the class are counted, so concurrent openings cannot exceed the
	 * limit of the class.
	 * </p>
	 *
	 * @param encounter the encounter to open, with its patient and class; its creation source is {@code MANUAL} unless
	 * set to {@code AUTOMATIC}
	 * @return the opened encounter.
	 * @throws OHServiceException if the encounter is not valid or the class limit is reached
	 */
	@Transactional(rollbackFor = OHServiceException.class)
	public Encounter openEncounter(Encounter encounter) throws OHServiceException {
		List<OHExceptionMessage> errors = new ArrayList<>();
		Patient patient = null;
		if (encounter.getPatient() == null || encounter.getPatient().getCode() == null) {
			errors.add(message("angal.encounter.thepatientismandatory.msg"));
		} else {
			patient = ioOperations.lockPatient(encounter.getPatient().getCode());
			if (patient == null || patient.getDeleted() == 'Y') {
				errors.add(message("angal.encounter.thepatientdoesnotexist.msg"));
			}
		}
		EncounterClass encounterClass = null;
		if (encounter.getEncounterClass() == null) {
			errors.add(message("angal.encounter.theclassismandatory.msg"));
		} else {
			encounterClass = ioOperations.getEncounterClass(encounter.getEncounterClass().getId()).orElse(null);
			if (encounterClass == null || encounterClass.getActive() != 1) {
				errors.add(message("angal.encounter.theclassisnotavailable.msg"));
			}
		}
		LocalDateTime now = TimeTools.getNow();
		LocalDateTime start = encounter.getStartDate() == null ? now : encounter.getStartDate();
		if (start.isAfter(now)) {
			errors.add(message("angal.encounter.thestartdatecannotbeinthefuture.msg"));
		}
		if (encounter.getCreationSource() == EncounterCreationSource.MIGRATION) {
			errors.add(message("angal.encounter.onlythemigrationcancreateamigratedencounter.msg"));
		}
		throwIfAny(errors);

		int maxOpen = encounterClass.getMaxOpen();
		if (maxOpen != EncounterClass.UNLIMITED_OPEN && ioOperations.countOpenEncounters(patient.getCode(), encounterClass.getId()) >= maxOpen) {
			throw new OHDataValidationException(new OHExceptionMessage(
							MessageBundle.formatMessage("angal.encounter.thepatientalreadyhasthemaximumopenencountersofthisclass.fmt.msg", maxOpen)));
		}
		encounter.setId(0);
		encounter.setPatient(patient);
		encounter.setEncounterClass(encounterClass);
		encounter.setStatus(EncounterStatus.IN_PROGRESS);
		encounter.setStartDate(start);
		encounter.setEndDate(null);
		encounter.setCloseReason(null);
		encounter.setClosedBy(null);
		encounter.setCancelReason(null);
		encounter.setLastActivity(start);
		if (encounter.getCreationSource() == null) {
			encounter.setCreationSource(EncounterCreationSource.MANUAL);
		}
		return ioOperations.saveEncounter(encounter);
	}

	/**
	 * Cancel an {@link Encounter} opened in error, or for an interaction that never occurred. It is kept on record, never
	 * deleted. Every record still in force must be detached or cancelled first.
	 *
	 * @param encounter the encounter, as last read: cancelling fails if it has been changed since
	 * @param reason why the encounter is cancelled, mandatory
	 * @return the cancelled encounter.
	 * @throws OHServiceException if the reason is missing, or the encounter is already cancelled or still holds records in
	 * force
	 */
	@Transactional(rollbackFor = OHServiceException.class)
	public Encounter cancelEncounter(Encounter encounter, String reason) throws OHServiceException {
		String cancelReason = reason == null ? "" : reason.trim();
		if (cancelReason.isEmpty()) {
			throw validation("angal.encounter.thecancelreasonismandatory.msg");
		}
		if (cancelReason.length() > Encounter.CANCEL_REASON_LENGTH) {
			throw new OHDataValidationException(new OHExceptionMessage(
							MessageBundle.formatMessage("angal.encounter.thecancelreasonistoolong.fmt.msg", Encounter.CANCEL_REASON_LENGTH)));
		}
		Encounter locked = lockForLifecycle(encounter);
		if (locked.getStatus() == EncounterStatus.CANCELLED) {
			throw validation("angal.encounter.theencounterisalreadycancelled.msg");
		}
		for (EncounterRecordType type : EncounterRecordType.values()) {
			if (ioOperations.countValidRecords(type, locked.getId()) > 0) {
				throw validation("angal.encounter.anencounterholdingrecordsinforcecannotbecancelled.msg");
			}
		}
		locked.setStatus(EncounterStatus.CANCELLED);
		locked.setCancelReason(cancelReason);
		return ioOperations.saveEncounter(locked);
	}

	/**
	 * @param encounter the encounter
	 * @param type the kind of record
	 * @return the ids of the records of that kind that belong to the encounter, in ascending order.
	 * @throws OHServiceException
	 */
	public List<Integer> getRecords(Encounter encounter, EncounterRecordType type) throws OHServiceException {
		return ioOperations.getRecords(type, encounter.getId());
	}

	/**
	 * Attach an activity record to an {@link Encounter}. Attaching a record to the encounter it already belongs to changes
	 * nothing; a record that belongs to another encounter must be detached from it first.
	 *
	 * @param encounter the encounter, which must not be cancelled
	 * @param type the kind of record
	 * @param recordId the id of the record
	 * @throws OHServiceException if the record cannot belong to the encounter
	 */
	@Transactional(rollbackFor = OHServiceException.class)
	public void attach(Encounter encounter, EncounterRecordType type, int recordId) throws OHServiceException {
		Encounter locked = lock(encounter);
		if (locked.getStatus() == EncounterStatus.CANCELLED) {
			throw validation("angal.encounter.arecordcannotbeattachedtoacancelledencounter.msg");
		}
		if (!ioOperations.isRecordPresent(type, recordId)) {
			throw validation("angal.encounter.therecorddoesnotexist.msg");
		}
		Integer current = ioOperations.getRecordEncounter(type, recordId);
		if (current != null) {
			if (current == locked.getId()) {
				return;
			}
			throw validation("angal.encounter.therecordalreadybelongstoanotherencounter.msg");
		}
		Integer recordPatient = ioOperations.getRecordPatient(type, recordId);
		if (!Objects.equals(recordPatient, locked.getPatient().getCode())) {
			throw validation("angal.encounter.therecorddoesnotbelongtothepatientoftheencounter.msg");
		}
		if (type.isEncounterDefining()) {
			EncounterClass encounterClass = locked.getEncounterClass();
			boolean allowed = type == EncounterRecordType.OPD ? encounterClass.isAllowOpd() : encounterClass.isAllowAdmission();
			if (!allowed) {
				throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.formatMessage(
								"angal.encounter.theclassdoesnotacceptthiskindofrecord.fmt.msg", encounterClass.getCode())));
			}
			if (!ioOperations.getRecords(EncounterRecordType.OPD, locked.getId()).isEmpty()
							|| !ioOperations.getRecords(EncounterRecordType.ADMISSION, locked.getId()).isEmpty()) {
				throw validation("angal.encounter.anencounterholdsatmostoneopdoroneadmission.msg");
			}
		}
		ioOperations.setRecordEncounter(type, recordId, locked.getId());
	}

	/**
	 * Detach an activity record from an {@link Encounter}: the record stays valid, standalone.
	 *
	 * @param encounter the encounter the record belongs to
	 * @param type the kind of record
	 * @param recordId the id of the record
	 * @throws OHServiceException if the record does not belong to the encounter
	 */
	@Transactional(rollbackFor = OHServiceException.class)
	public void detach(Encounter encounter, EncounterRecordType type, int recordId) throws OHServiceException {
		Encounter locked = lock(encounter);
		Integer current = ioOperations.isRecordPresent(type, recordId) ? ioOperations.getRecordEncounter(type, recordId) : null;
		if (current == null || current != locked.getId()) {
			throw validation("angal.encounter.therecorddoesnotbelongtothisencounter.msg");
		}
		ioOperations.setRecordEncounter(type, recordId, null);
	}

	private Encounter lock(Encounter encounter) throws OHServiceException {
		Encounter locked = encounter == null ? null : ioOperations.lockEncounter(encounter.getId());
		if (locked == null) {
			throw validation("angal.encounter.theencounterdoesnotexist.msg");
		}
		return locked;
	}

	/**
	 * Lock the patient of the encounter, then the encounter, as every operation that changes how many encounters the
	 * patient has open must, and fail if the encounter has been changed since it was read.
	 */
	private Encounter lockForLifecycle(Encounter encounter) throws OHServiceException {
		Encounter current = encounter == null ? null : ioOperations.getEncounter(encounter.getId()).orElse(null);
		if (current == null) {
			throw validation("angal.encounter.theencounterdoesnotexist.msg");
		}
		ioOperations.lockPatient(current.getPatient().getCode());
		Encounter locked = lock(current);
		if (encounter.getLock() != locked.getLock()) {
			throw new OHDataLockFailureException(message("angal.sql.thedatahasbeenupdatedbysomeoneelse.msg"));
		}
		return locked;
	}

	private static OHExceptionMessage message(String key) {
		return new OHExceptionMessage(MessageBundle.getMessage(key));
	}

	private static OHDataValidationException validation(String key) {
		return new OHDataValidationException(message(key));
	}

	private static void throwIfAny(List<OHExceptionMessage> errors) throws OHDataValidationException {
		if (!errors.isEmpty()) {
			throw new OHDataValidationException(errors);
		}
	}

}
