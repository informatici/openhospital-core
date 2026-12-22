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
package org.isf.encounter.service;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.model.EncounterRecordType;
import org.isf.encounter.model.EncounterStatus;
import org.isf.patient.model.Patient;
import org.isf.utils.db.TranslateOHServiceException;
import org.isf.utils.exception.OHServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(rollbackFor = OHServiceException.class)
@TranslateOHServiceException
public class EncounterIoOperations {

	private final EncounterIoOperationRepository repository;
	private final EncounterClassIoOperationRepository classRepository;

	@PersistenceContext
	private EntityManager entityManager;

	public EncounterIoOperations(EncounterIoOperationRepository encounterIoOperationRepository,
					EncounterClassIoOperationRepository encounterClassIoOperationRepository) {
		this.repository = encounterIoOperationRepository;
		this.classRepository = encounterClassIoOperationRepository;
	}

	/* encounter classes */

	public List<EncounterClass> getEncounterClasses() throws OHServiceException {
		return classRepository.findAllByOrderByCodeAsc();
	}

	public Optional<EncounterClass> getEncounterClass(int id) throws OHServiceException {
		return classRepository.findById(id);
	}

	public Optional<EncounterClass> getEncounterClass(String code) throws OHServiceException {
		return classRepository.findByCode(code);
	}

	public boolean isEncounterClassCodePresent(String code, int excludedId) throws OHServiceException {
		return classRepository.existsByCodeAndIdNot(code, excludedId);
	}

	public EncounterClass saveEncounterClass(EncounterClass encounterClass) throws OHServiceException {
		return classRepository.save(encounterClass);
	}

	/* encounters */

	public Optional<Encounter> getEncounter(int id) throws OHServiceException {
		return repository.findById(id);
	}

	public List<Encounter> getEncounters(int patientCode) throws OHServiceException {
		return repository.findByPatient_CodeOrderByStartDateDesc(patientCode);
	}

	public List<Encounter> getOpenEncounters(int patientCode) throws OHServiceException {
		return repository.findByPatient_CodeAndStatusOrderByStartDateAsc(patientCode, EncounterStatus.IN_PROGRESS);
	}

	/**
	 * Count the open encounters of one class for one patient, reading the database and not the persistence context: to be
	 * called after {@link #lockPatient(int)}, so that the count cannot change before the transaction ends.
	 */
	public long countOpenEncounters(int patientCode, int encounterClassId) throws OHServiceException {
		return repository.countByPatient_CodeAndEncounterClass_IdAndStatus(patientCode, encounterClassId, EncounterStatus.IN_PROGRESS);
	}

	public Encounter saveEncounter(Encounter encounter) throws OHServiceException {
		return repository.save(encounter);
	}

	/**
	 * Take a pessimistic write lock on the patient until the transaction ends. Every operation that changes how many
	 * encounters a patient has open takes it before counting them.
	 *
	 * @return the locked patient, or {@code null} if it does not exist.
	 */
	public Patient lockPatient(int patientCode) {
		entityManager.flush();
		return entityManager.find(Patient.class, patientCode, LockModeType.PESSIMISTIC_WRITE);
	}

	/**
	 * Take a pessimistic write lock on the encounter until the transaction ends, re-reading it from the database. Every
	 * operation that attaches or detaches records takes it, so that two concurrent attachments cannot both pass validation.
	 *
	 * Pending changes are flushed first, so that re-reading it does not discard them.
	 *
	 * @return the locked encounter, or {@code null} if it does not exist.
	 */
	public Encounter lockEncounter(int encounterId) {
		entityManager.flush();
		Encounter encounter = entityManager.find(Encounter.class, encounterId, LockModeType.PESSIMISTIC_WRITE);
		if (encounter != null) {
			entityManager.refresh(encounter, LockModeType.PESSIMISTIC_WRITE);
		}
		return encounter;
	}

	/* the records of an encounter */

	/**
	 * @return how many records of one type, still in force, belong to the encounter: neither deactivated, nor deleted,
	 * nor invalidated.
	 */
	public long countValidRecords(EncounterRecordType type, int encounterId) {
		entityManager.flush();
		return ((Number) entityManager
						.createNativeQuery("select count(*) from " + type.getTable() + " where " + type.getEncounterColumn() + " = ?1 and ("
										+ type.getValidCondition() + ")")
						.setParameter(1, encounterId).getSingleResult()).longValue();
	}

	/**
	 * @return {@code true} if the record exists.
	 */
	public boolean isRecordPresent(EncounterRecordType type, int recordId) {
		return !entityManager.createNativeQuery("select 1 from " + type.getTable() + " where " + type.getIdColumn() + " = ?1")
						.setParameter(1, recordId).getResultList().isEmpty();
	}

	/**
	 * @return the code of the patient the record belongs to, or {@code null} when the record does not name one.
	 */
	public Integer getRecordPatient(EncounterRecordType type, int recordId) {
		List<?> result = entityManager.createNativeQuery(type.getPatientQuery()).setParameter(1, recordId).getResultList();
		return result.isEmpty() || result.get(0) == null ? null : ((Number) result.get(0)).intValue();
	}

	/**
	 * @return the encounter the record belongs to, or {@code null} when it is standalone.
	 */
	public Integer getRecordEncounter(EncounterRecordType type, int recordId) {
		List<?> result = entityManager
						.createNativeQuery("select " + type.getEncounterColumn() + " from " + type.getTable() + " where " + type.getIdColumn() + " = ?1")
						.setParameter(1, recordId).getResultList();
		return result.isEmpty() || result.get(0) == null ? null : ((Number) result.get(0)).intValue();
	}

	/**
	 * @return the ids of the records of one type that belong to the encounter, in ascending order.
	 */
	public List<Integer> getRecords(EncounterRecordType type, int encounterId) {
		return entityManager
						.createNativeQuery("select " + type.getIdColumn() + " from " + type.getTable() + " where " + type.getEncounterColumn() + " = ?1 order by "
										+ type.getIdColumn())
						.setParameter(1, encounterId).getResultList().stream().map(id -> ((Number) id).intValue()).toList();
	}

	/**
	 * Set or clear the encounter of one record. Pending changes are flushed first, and the entities already loaded are not
	 * refreshed: read the record again to see its new encounter.
	 *
	 * @param encounterId the encounter, or {@code null} to make the record standalone
	 */
	public void setRecordEncounter(EncounterRecordType type, int recordId, Integer encounterId) {
		entityManager.flush();
		entityManager.createNativeQuery("update " + type.getTable() + " set " + type.getEncounterColumn() + " = ?1 where " + type.getIdColumn() + " = ?2")
						.setParameter(1, encounterId).setParameter(2, recordId).executeUpdate();
	}

}
