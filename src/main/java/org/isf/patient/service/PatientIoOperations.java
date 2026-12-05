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
package org.isf.patient.service;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;

import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.isf.generaldata.GeneralData;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientMergedEvent;
import org.isf.patient.model.PatientPersonalData;
import org.isf.patient.model.PatientProfilePhoto;
import org.isf.utils.db.AuditorAwareInterface;
import org.isf.utils.db.TranslateOHServiceException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.model.OHExceptionMessage;
import org.isf.utils.pagination.PageInfo;
import org.isf.utils.pagination.PagedResponse;
import org.isf.utils.time.TimeTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(rollbackFor = OHServiceException.class)
@TranslateOHServiceException
public class PatientIoOperations {

	private static final Logger LOGGER = LoggerFactory.getLogger(PatientIoOperations.class);

	public static final String LOAD_FROM_DB = "DB";

	public static final char NOT_DELETED_STATUS = 'N';

	public static final String ANONYMIZED_TEXT = PatientPersonalData.ANONYMIZED_TEXT;

	/** Copies of the patient name kept in other tables, overwritten too: add a table here when another one copies personal data. */
	private static final List<LinkedPersonalData> LINKED_PERSONAL_DATA = List.of(
		new LinkedPersonalData("OH_BILLS", "BLL_PAT_NAME", "BLL_ID_PAT", "BLL_LOCK"),
		new LinkedPersonalData("OH_LABORATORY", "LAB_PAT_NAME", "LAB_PAT_ID", "LAB_LOCK"));

	/** The SMS reminders of visits and therapies hold the patient telephone; their module id is the patient code. */
	private static final String SMS_OF_PATIENT = "SMS_MOD IN ('visit', 'therapy') AND SMS_MOD_ID = :patientCode";

	private record LinkedPersonalData(String table, String column, String patientColumn, String lockColumn) {
	}

	private final PatientIoOperationRepository repository;

	private final ApplicationEventPublisher applicationEventPublisher;

	private final FileSystemPatientPhotoRepository fileSystemPatientPhotoRepository;

	private final EntityManager entityManager;

	private final AuditorAwareInterface auditorAware;

	public PatientIoOperations(PatientIoOperationRepository repository, ApplicationEventPublisher applicationEventPublisher, FileSystemPatientPhotoRepository fileSystemPatientPhotoRepository, EntityManager entityManager, AuditorAwareInterface auditorAware) {
		this.repository = repository;
		this.applicationEventPublisher = applicationEventPublisher;
		this.fileSystemPatientPhotoRepository = fileSystemPatientPhotoRepository;
		this.entityManager = entityManager;
		this.auditorAware = auditorAware;
	}
	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted,
	 *
	 * @return the list of {@link Patient}s
	 * @throws OHServiceException
	 */
	public List<Patient> getPatients() throws OHServiceException {
		return repository.findByDeletedOrDeletedIsNull(NOT_DELETED_STATUS);
	}

	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted by page.
	 *
	 * @return the list of {@link Patient}s
	 * @throws OHServiceException
	 */
	public List<Patient> getPatients(Pageable pageable) throws OHServiceException {
		return repository.findAllByDeletedIsNullOrDeletedEqualsOrderByName('N', pageable).getContent();
	}
	
	public PagedResponse<Patient> getPatientsPageable(Pageable pageable) throws OHServiceException {
		Page<Patient> pagedResult = repository.findAllByDeletedIsNullOrDeletedEqualsOrderByName('N', pageable);
		return setPaginationData(pagedResult);
	}

	/**
	 * Method that returns the full list of {@link Patient}s with specified parameters.
	 *
	 * @param parameters
	 * @return the list of {@link Patient}s.
	 * @throws OHServiceException
	 */
	public List<Patient> getPatients(Map<String, Object> parameters) throws OHServiceException {
		return repository.getPatientsByParams(parameters);
	}

	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted, having
	 * the passed String in:<br>
	 * - code<br>
	 * - firstName<br>
	 * - secondName<br>
	 * - taxCode<br>
	 * - note<br>
	 *
	 * @param keyword - String to search, use {@code null} for full list
	 * @return the list of {@link Patient}s (could be empty),
	 * @throws OHServiceException
	 */
	public List<Patient> getPatientsByOneOfFieldsLike(String keyword) throws OHServiceException {
		return repository.findByFieldsContainingWordsFromLiteral(keyword);
	}

	/**
	 * Method that gets a {@link Patient}s by his/her ID.
	 *
	 * @param code
	 * @return the {@link Patient} that matches the specified ID or {@code null}.
	 * @throws OHServiceException
	 */
	public Patient getPatient(Integer code) throws OHServiceException {
		List<Patient> patients = repository.findAllWhereIdAndDeleted(code, NOT_DELETED_STATUS);
		if (!patients.isEmpty()) {
			Patient patient = patients.get(patients.size() - 1);
			retrievePatientProfilePhoto(patient);
			return patient;
		}
		return null;
	}

	/**
	 * Method that gets a {@link Patient} by his/her name.
	 * 
	 * @param name
	 * @return the {@link Patient} that matches the specified ID or {@code null}.
	 * @throws OHServiceException
	 */
	public Patient getPatient(String name) throws OHServiceException {
		List<Patient> patients = repository.findByNameAndDeletedOrderByName(name, NOT_DELETED_STATUS);
		if (!patients.isEmpty()) {
			Patient patient = patients.get(patients.size() - 1);
			retrievePatientProfilePhoto(patient);
			return patient;
		}
		return null;
	}

	/**
	 * Get a {@link Patient} by his/her ID, even if he/her has been logically deleted.
	 *
	 * @param code
	 * @return  the {@link Patient} that matches the specified ID or {@code null}.
	 * @throws OHServiceException
	 */
	public Patient getPatientAll(Integer code) throws OHServiceException {
		Patient patient = repository.findById(code).orElse(null);
		if (patient != null) {
			retrievePatientProfilePhoto(patient);
		}
		return patient;
	}

	/**
	 * Save / update a {@link Patient}.
	 *
	 * @param patient the recently saved {@link Patient}.
	 * @return saved / updated patient
	 */
	public Patient savePatient(Patient patient) {
		boolean isLoadProfilePhotoFromDB = LOAD_FROM_DB.equals(GeneralData.PATIENTPHOTOSTORAGE);
		if (isLoadProfilePhotoFromDB) {
			return repository.save(patient);
		}
		try {
			PatientProfilePhoto photo = patient.getPatientProfilePhoto();
			patient.setPatientProfilePhoto(null);
			Patient patientSaved = repository.save(patient);
			((Session) this.entityManager.getDelegate()).evict(patient);
			if (photo != null && photo.getPhoto() != null) {
				fileSystemPatientPhotoRepository.save(GeneralData.PATIENTPHOTOSTORAGE, patient.getCode(), photo.getPhoto());
			} else if (this.fileSystemPatientPhotoRepository.exist(GeneralData.PATIENTPHOTOSTORAGE, patient.getCode())) {
				this.fileSystemPatientPhotoRepository.delete(GeneralData.PATIENTPHOTOSTORAGE, patient.getCode());
			}
			return patientSaved;
		} catch (OHServiceException e) {
			LOGGER.error("Exception in savePatient method.", e);
		}
		return null;
	}

	/**
	 * Method that updates an existing {@link Patient}.
	 *
	 * @param patient - the {@link Patient} to update
	 * @return the updated {@link Patient} object.
	 * @throws OHServiceException
	 */
	public Patient updatePatient(Patient patient) throws OHServiceException {
		return repository.save(patient);
	}

	/**
	 * Irreversibly anonymizes the personal identification data of a {@link Patient}, keeping the clinical
	 * records (admissions, lab, OPD, therapies, ...) for statistical use (GDPR right to erasure). The
	 * {@link PatientPersonalData} is anonymized, its copies in other tables are overwritten with {@link #ANONYMIZED_TEXT}, the SMS
	 * reminders not sent yet are removed, the profile photo is removed and the {@code anonymized} flag is set. Notes are
	 * left as they are. The caller is responsible for removing any linked DICOM images.
	 *
	 * @param patient the {@link Patient} to anonymize.
	 * @return the anonymized {@link Patient}.
	 * @throws OHServiceException
	 */
	public Patient anonymizePatient(Patient patient) throws OHServiceException {
		for (PatientPersonalData data : PatientPersonalData.values()) {
			data.anonymize(patient);
		}
		if (patient.getBirthDate() != null) {
			// Keep only the birth year (needed for age statistics) and drop the exact day/month, which would
			// otherwise remain a re-identifying detail.
			patient.setBirthDate(patient.getBirthDate().withDayOfYear(1));
		}
		// Remove the profile photo: when photos are stored on the filesystem delete the file too, but always
		// detach the DB relation so no profile photo remains linked to the record (GDPR erasure).
		if (!LOAD_FROM_DB.equals(GeneralData.PATIENTPHOTOSTORAGE)) {
			fileSystemPatientPhotoRepository.delete(GeneralData.PATIENTPHOTOSTORAGE, patient.getCode());
		}
		patient.setPatientProfilePhoto(null);
		patient.setAnonymized(true);
		anonymizeLinkedPersonalData(patient.getCode());
		return repository.saveAndFlush(patient);
	}

	/**
	 * Returns the personal data of an anonymized {@link Patient} as stored in the database, ignoring the changes not saved yet.
	 *
	 * @param code the patient code
	 * @return the stored birth date and {@link PatientPersonalData}, or {@code null} if the patient does not exist or is not anonymized
	 */
	public Patient getStoredAnonymizedPatient(Integer code) {
		String columns = Arrays.stream(PatientPersonalData.values()).map(PatientPersonalData::getColumn).collect(Collectors.joining(", "));
		// no flush before reading: the changes about to be validated must not reach the database
		List<?> rows = entityManager.createNativeQuery("SELECT PAT_BDATE, " + columns + " FROM OH_PATIENT WHERE PAT_ANONYMIZED = 1 AND PAT_ID = :code")
			.setParameter("code", code)
			.setFlushMode(FlushModeType.COMMIT)
			.getResultList();
		if (rows.isEmpty()) {
			return null;
		}
		Object[] row = (Object[]) rows.get(0);
		Patient stored = new Patient();
		stored.setBirthDate(row[0] instanceof Date date ? date.toLocalDate() : (LocalDate) row[0]);
		PatientPersonalData[] personalData = PatientPersonalData.values();
		for (int i = 0; i < personalData.length; i++) {
			personalData[i].set(stored, (String) row[i + 1]);
		}
		stored.setAnonymized(true);
		return stored;
	}

	private void anonymizeLinkedPersonalData(Integer patientCode) {
		for (LinkedPersonalData data : LINKED_PERSONAL_DATA) {
			// the lock is raised so that a record opened before the anonymization cannot be saved back with the real name
			String setColumns = data.column() + " = :text, " + data.lockColumn() + " = " + data.lockColumn() + " + 1";
			entityManager.createNativeQuery("UPDATE " + data.table() + " SET " + setColumns + " WHERE " + data.patientColumn() + " = :patientCode")
				.setParameter("text", ANONYMIZED_TEXT)
				.setParameter("patientCode", patientCode)
				.executeUpdate();
		}
		// reminders not sent yet would still reach the patient: they are removed, the sent ones only lose the number
		String smsModuleId = String.valueOf(patientCode);
		entityManager.createNativeQuery("DELETE FROM OH_SMS WHERE SMS_DATE_SENT IS NULL AND " + SMS_OF_PATIENT)
			.setParameter("patientCode", smsModuleId)
			.executeUpdate();
		entityManager.createNativeQuery("UPDATE OH_SMS SET SMS_NUMBER = :text WHERE " + SMS_OF_PATIENT)
			.setParameter("text", ANONYMIZED_TEXT)
			.setParameter("patientCode", smsModuleId)
			.executeUpdate();
	}

	/**
	 * Method that logically deletes a {@link Patient} (not physically deleted).
	 *
	 * @param patient
	 * @throws OHServiceException
	 */
	public void deletePatient(Patient patient) throws OHServiceException {
		boolean isLoadProfilePhotoFromDB = LOAD_FROM_DB.equals(GeneralData.PATIENTPHOTOSTORAGE);
		if (isLoadProfilePhotoFromDB) {
			Optional<Patient> foundPatient = repository.findById(patient.getCode());
			if (foundPatient.isPresent()) {
				foundPatient.get().setPatientProfilePhoto(null);
			} else {
				LOGGER.error("Patient not found to delete with code {}.", patient.getCode());
				throw new OHServiceException(new OHExceptionMessage("Patient not found to delete with code " + patient.getCode()));
			}
		} else {
			fileSystemPatientPhotoRepository.delete(GeneralData.PATIENTPHOTOSTORAGE, patient.getCode());
		}
		repository.updateDeleted(patient.getCode(), auditorAware.getCurrentAuditor().orElse(null), TimeTools.getNow());
	}

	/**
	 * Method that check if a {@link Patient}  is already present in the DB by his/her name
	 * (the passed string 'name' should be a concatenation of firstName + " " + secondName),
	 *
	 * @param name
	 * @return true - if the patient is already present
	 * @throws OHServiceException
	 */
	public boolean isPatientPresentByName(String name) throws OHServiceException {
		return !repository.findByNameAndDeleted(name, NOT_DELETED_STATUS).isEmpty();
	}

	/**
	 * Method that gets the next PAT_ID that is going to be used.
	 *
	 * @return code
	 * @throws OHServiceException
	 */
	public int getNextPatientCode() throws OHServiceException {
		return repository.findMaxCode() + 1;
	}

	/**
	 * Method that merges all clinic details under the same PAT_ID.
	 *
	 * @param mergedPatient
	 * @param obsoletePatient
	 * @throws OHServiceException
	 */
	public void mergePatientHistory(Patient mergedPatient, Patient obsoletePatient) throws OHServiceException {
		repository.updateDeleted(obsoletePatient.getCode(), auditorAware.getCurrentAuditor().orElse(null), TimeTools.getNow());
		applicationEventPublisher.publishEvent(new PatientMergedEvent(obsoletePatient, mergedPatient));
	}

	/**
	 * Checks if the code is already in use.
	 *
	 * @param code - the patient code
	 * @return {@code true} if the code is already in use, {@code false} otherwise
	 * @throws OHServiceException
	 */
	public boolean isCodePresent(Integer code) throws OHServiceException {
		return repository.existsById(code);
	}

	/**
	 * Method that returns a list of cities to be used.
	 *
	 * @return list of Cities
	 * @throws OHServiceException
	 */
	public List<String> getCities() throws OHServiceException {
		return repository.findCities();
	}

	public PatientProfilePhoto retrievePatientProfilePhoto(Patient patient) throws OHServiceException {
		boolean isLoadProfilePhotoFromDB = LOAD_FROM_DB.equals(GeneralData.PATIENTPHOTOSTORAGE);
		if (isLoadProfilePhotoFromDB) {
			Hibernate.initialize(patient.getPatientProfilePhoto());
		} else {
			((Session) this.entityManager.getDelegate()).evict(patient);
			fileSystemPatientPhotoRepository.loadInPatient(patient, GeneralData.PATIENTPHOTOSTORAGE);
		}
		return patient.getPatientProfilePhoto();
	}

	PagedResponse<Patient> setPaginationData(Page<Patient> pages){
		PagedResponse<Patient> data = new PagedResponse<>();
		data.setData(pages.getContent());
		data.setPageInfo(PageInfo.from(pages));
		return data;
	}
  
	/**
	 * Count all active {@link Patient}s
	 * 
	 * @return
	 * @throws OHServiceException
	 */
	public long countAllActivePatients() throws OHServiceException {
		return repository.countAllActiveNotDeletedPatients();
	}

	/**
	 * Method that returns the list of {@link Patient}s with specified codes.
	 *
	 * @param codes - the list of patient's code.
	 * @return the list of {@link Patient}s.
	 * @throws OHServiceException
	 */
	public List<Patient> getPatientByCodes(List<Integer> codes) throws OHServiceException {
		List<Patient> patients = repository.findAllByCodeIn(codes);
		for (Patient patient : patients) {
			retrievePatientProfilePhoto(patient);
		}
		return patients;
	}
}
