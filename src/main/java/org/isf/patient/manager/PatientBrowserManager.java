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
package org.isf.patient.manager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.isf.accounting.manager.BillBrowserManager;
import org.isf.accounting.model.Bill;
import org.isf.admission.manager.AdmissionBrowserManager;
import org.isf.dicom.manager.DicomManagerFactory;
import org.isf.dicom.manager.DicomManagerInterface;
import org.isf.dicom.model.FileDicom;
import org.isf.generaldata.MessageBundle;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.model.PatientPii;
import org.isf.patient.model.PatientProfilePhoto;
import org.isf.patient.service.PatientIoOperations;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.model.OHExceptionMessage;
import org.isf.utils.pagination.PagedResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class PatientBrowserManager {

	private static final Logger LOGGER = LoggerFactory.getLogger(PatientBrowserManager.class);

	private final PatientIoOperations ioOperations;

	private final AdmissionBrowserManager admissionManager;

	private final BillBrowserManager billManager;

	private final List<PatientNotesProvider> notesProviders;

	protected LinkedHashMap<String, String> maritalHashMap;

	protected LinkedHashMap<String, String> professionHashMap;

	public PatientBrowserManager(PatientIoOperations ioOperations, AdmissionBrowserManager admissionManager, BillBrowserManager billManager,
		List<PatientNotesProvider> notesProviders) {
		this.ioOperations = ioOperations;
		this.admissionManager = admissionManager;
		this.billManager = billManager;
		this.notesProviders = notesProviders;
	}

	/**
	 * Method that inserts a new {@link Patient}.
	 *
	 * @param patient
	 * @return saved / updated {@link Patient}
	 * @throws OHServiceException
	 *             when validation failed
	 */
	public Patient savePatient(Patient patient) throws OHServiceException {
		validatePatient(patient);
		Patient stored = patient.getCode() == null ? null : ioOperations.getStoredAnonymizedPatient(patient.getCode());
		if (stored != null) {
			validateAnonymizedPatient(stored, patient);
			// the flag is read from the stored record: a client that does not send it must not clear it
			patient.setAnonymized(true);
			// the GUI recomputes the birth date from the age at every save: the stored one, reduced to the year, is kept
			patient.setBirthDate(stored.getBirthDate());
		}
		return ioOperations.savePatient(patient);
	}

	private static void validateAnonymizedPatient(Patient stored, Patient patient) throws OHDataValidationException {
		boolean personalDataChanged = patient.getPatientProfilePhoto() != null && patient.getPatientProfilePhoto().getPhoto() != null;
		for (PatientPii data : PatientPii.values()) {
			if (data.get(patient) == null) {
				// a field the client does not send (the REST API has no marital status nor profession) keeps the stored value
				data.set(patient, data.get(stored));
			} else {
				personalDataChanged |= !Objects.equals(data.get(stored), data.get(patient));
			}
		}
		if (personalDataChanged) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.anonymizeddatacannotbechanged.msg")));
		}
	}

	/**
	 * Irreversibly anonymizes a {@link Patient}: overwrites the personal identification data with sentinel
	 * values, removes the profile photo and every linked DICOM series, and marks the record as anonymized.
	 * The clinical records are preserved for statistical use. This cannot be undone.
	 *
	 * @param patientId the code of the {@link Patient} to anonymize.
	 * @return the anonymized {@link Patient}.
	 * @throws OHServiceException if the patient does not exist or is already anonymized.
	 */
	public Patient anonymizePatient(int patientId) throws OHServiceException {
		Patient patient = ioOperations.getPatient(patientId);
		if (patient == null) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.patientnotfound.msg")));
		}
		if (patient.isAnonymized()) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.thepatientisalreadyanonymized.msg")));
		}
		deletePatientDicom(patientId);
		return ioOperations.anonymizePatient(patient);
	}

	/**
	 * Returns the non-empty notes of a {@link Patient}, in the patient record and in the records linked to it, oldest first.
	 * Anonymization does not change notes: they are listed for the user to review by hand.
	 *
	 * @param patientId the code of the {@link Patient}.
	 * @return the notes of the patient.
	 * @throws OHServiceException if the patient does not exist.
	 */
	public List<PatientNote> getPatientNotes(int patientId) throws OHServiceException {
		Patient patient = ioOperations.getPatient(patientId);
		if (patient == null) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.patientnotfound.msg")));
		}
		List<PatientNote> notes = new ArrayList<>();
		PatientNote.addIfPresent(notes, Source.PATIENT, patient.getCode(), null, patient.getNote());
		for (PatientNotesProvider provider : notesProviders) {
			notes.addAll(provider.getNotes(patient));
		}
		notes.sort(Comparator.comparing(PatientNote::date, Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder())));
		return notes;
	}

	/**
	 * Best-effort removal of every DICOM series linked to the patient. DICOM is an optional module, so a
	 * missing/failing configuration is logged and does not abort the anonymization of the patient data.
	 */
	private void deletePatientDicom(int patientId) {
		try {
			DicomManagerInterface dicomManager = DicomManagerFactory.getManager();
			Set<String> seriesNumbers = new LinkedHashSet<>();
			for (FileDicom file : dicomManager.loadPatientFiles(patientId)) {
				seriesNumbers.add(file.getDicomSeriesNumber());
			}
			for (String seriesNumber : seriesNumbers) {
				dicomManager.deleteSeries(patientId, seriesNumber);
			}
		} catch (Exception e) {
			// Best-effort: the DICOM module may be unavailable (e.g. when running outside the GUI context), which
			// must not abort the anonymization of the patient data.
			LOGGER.warn("Could not remove DICOM images for anonymized patient {}: {}", patientId, e.getMessage());
		}
	}

	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted.
	 *
	 * @return the list of {@link Patient}s (could be empty)
	 * @throws OHServiceException
	 */
	public List<Patient> getPatient() throws OHServiceException {
		return ioOperations.getPatients();
	}

	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted by pages.
	 *
	 * @return the list of patients (could be empty)
	 * @throws OHServiceException
	 */
	public List<Patient> getPatient(int page, int size) throws OHServiceException {
		return ioOperations.getPatients(PageRequest.of(page, size));
	}
	
	public PagedResponse<Patient> getPatientsPageable(int page, int size) throws OHServiceException {
		return ioOperations.getPatientsPageable(PageRequest.of(page, size));
	}

	/**
	 * Method that gets a list of {@link Patient}s by his/her name.
	 *
	 * @param params
	 * @return the list of {@link Patient}s that match specified name.
	 * @throws OHServiceException
	 */
	public List<Patient> getPatients(Map<String, Object> params) throws OHServiceException {
		return ioOperations.getPatients(params);
	}

	/**
	 * Method that gets a {@link Patient} by his/her ID.
	 *
	 * @param code
	 * @return the {@link Patient} (could be {@code null})
	 * @throws OHServiceException
	 */
	public Patient getPatientById(Integer code) throws OHServiceException {
		return ioOperations.getPatient(code);
	}

	/**
	 * Method that gets a {@link Patient} by folder number.
	 *
	 * @param identifier
	 * @return the {@link Patient}
	 * @throws OHServiceException
	 */
	public List<Patient> getPatientByIdentifier(String identifier) throws OHServiceException {
		return ioOperations.getPatientByIdentifier(identifier);
	}


	/**
	 * Get a {@link Patient} by his/her ID, even if he/her has been logically deleted.
	 *
	 * @param code
	 * @return the {@link Patient} (could be {@code null})
	 * @throws OHServiceException
	 */
	public Patient getPatientAll(Integer code) throws OHServiceException {
		return ioOperations.getPatientAll(code);
	}

	/**
	 * Method that gets the next PAT_ID is going to be used.
	 *
	 * @return code
	 * @throws OHServiceException
	 */
	public int getNextPatientCode() throws OHServiceException {
		return ioOperations.getNextPatientCode();
	}

	private void buildMaritalHashMap() {
		maritalHashMap = new LinkedHashMap<>(5);
		maritalHashMap.put("unknown", MessageBundle.getMessage("angal.patient.maritalstatusunknown.txt"));
		maritalHashMap.put("single", MessageBundle.getMessage("angal.patient.maritalstatussingle.txt"));
		maritalHashMap.put("married", MessageBundle.getMessage("angal.patient.maritalstatusmarried.txt"));
		maritalHashMap.put("divorced", MessageBundle.getMessage("angal.patient.maritalstatusdivorced.txt"));
		maritalHashMap.put("widowed", MessageBundle.getMessage("angal.patient.maritalstatuswidowed.txt"));
	}

	public String[] getMaritalList() {
		if (maritalHashMap == null) {
			buildMaritalHashMap();
		}
		return maritalHashMap.values().toArray(new String[0]);
	}

	public String getMaritalTranslated(String maritalKey) {
		if (maritalHashMap == null) {
			buildMaritalHashMap();
		}
		if (maritalKey == null || !maritalHashMap.containsKey(maritalKey)) {
			return MessageBundle.getMessage("angal.patient.maritalstatusunknown.txt");
		}
		return maritalHashMap.get(maritalKey);
	}

	public String getMaritalKey(String description) {
		if (maritalHashMap == null) {
			buildMaritalHashMap();
		}
		for (Map.Entry<String, String> entry : maritalHashMap.entrySet()) {
			if (entry.getValue().equals(description)) {
				return entry.getKey();
			}
		}
		return "undefined";
	}

	private void buildProfessionHashMap() {
		professionHashMap = new LinkedHashMap<>(12);
		professionHashMap.put("unknown", MessageBundle.getMessage("angal.patient.profession.unknown.txt"));
		professionHashMap.put("other", MessageBundle.getMessage("angal.patient.profession.other.txt"));
		professionHashMap.put("farming", MessageBundle.getMessage("angal.patient.profession.farming.txt"));
		professionHashMap.put("construction", MessageBundle.getMessage("angal.patient.profession.construction.txt"));
		professionHashMap.put("medicine", MessageBundle.getMessage("angal.patient.profession.medicine.txt"));
		professionHashMap.put("foodhospitality", MessageBundle.getMessage("angal.patient.profession.foodhospitality.txt"));
		professionHashMap.put("homemaker", MessageBundle.getMessage("angal.patient.profession.homemaker.txt"));
		professionHashMap.put("mechanic", MessageBundle.getMessage("angal.patient.profession.mechanic.txt"));
		professionHashMap.put("business", MessageBundle.getMessage("angal.patient.profession.business.txt"));
		professionHashMap.put("janitorial", MessageBundle.getMessage("angal.patient.profession.janitorial.txt"));
		professionHashMap.put("mining", MessageBundle.getMessage("angal.patient.profession.mining.txt"));
		professionHashMap.put("engineering", MessageBundle.getMessage("angal.patient.profession.engineering.txt"));
	}

	public String[] getProfessionList() {
		if (professionHashMap == null) {
			buildProfessionHashMap();
		}
		return professionHashMap.values().toArray(new String[0]);
	}

	public String getProfessionTranslated(String professionKey) {
		if (professionHashMap == null) {
			buildProfessionHashMap();
		}
		if (professionKey == null || !professionHashMap.containsKey(professionKey)) {
			return MessageBundle.getMessage("angal.patient.profession.unknown.txt");
		}
		return professionHashMap.get(professionKey);
	}

	public String getProfessionKey(String description) {
		if (professionHashMap == null) {
			buildProfessionHashMap();
		}
		for (Map.Entry<String, String> entry : professionHashMap.entrySet()) {
			if (entry.getValue().equals(description)) {
				return entry.getKey();
			}
		}
		return "undefined";
	}

	protected void validateMergePatients(Patient mergedPatient, Patient patient2) throws OHServiceException {
		List<OHExceptionMessage> errors = new ArrayList<>();

		if (mergedPatient.isAnonymized() || patient2.isAnonymized()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.admission.cannotmergeanonymizedpatients.msg")));
		}
		if (admissionManager.getCurrentAdmission(mergedPatient) != null || admissionManager.getCurrentAdmission(patient2) != null) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.admission.cannotmergeadmittedpatients.msg")));
		}

		boolean billPending = false;

		List<Bill> bills = billManager.getPendingBills(mergedPatient.getCode());
		if (bills != null && !bills.isEmpty()) {
			billPending = true;
		} else {
			bills = billManager.getPendingBills(patient2.getCode());
			if (bills != null && !bills.isEmpty()) {
				billPending = true;
			}
		}
		if (billPending) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.admission.cannotmergewithpendingbills.msg")));
		}
		if (mergedPatient.getSex() != patient2.getSex()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.admission.selectedpatientshavedifferentsex.msg")));
		}
		if (!errors.isEmpty()) {
			throw new OHDataValidationException(errors);
		}
	}

	/**
	 * Method that logically deletes a {@link Patient} (not physically deleted).
	 *
	 * @param patient
	 *            the {@link Patient} to be deleted
	 * @throws OHServiceException
	 */
	public void deletePatient(Patient patient) throws OHServiceException {
		ioOperations.deletePatient(patient);
	}

	/**
	 * Method that checks if the {@link Patient}'s name is already present in the DB (the passed string 'name' should
	 * be a concatenation of firstName + " " + secondName).
	 *
	 * @param name
	 *            - name of the patient
	 * @return true - if the {@link Patient} is already present
	 * @throws OHServiceException
	 */
	public boolean isNamePresent(String name) throws OHServiceException {
		return ioOperations.isPatientPresentByName(name);
	}

	/**
	 * Method that returns the full list of {@link Patient}s not logically deleted, having the passed String in:<br>
	 * - code<br>
	 * - firstName<br>
	 * - secondName<br>
	 * - taxCode<br>
	 * - note<br>
	 *
	 * @param keyword
	 *            - String to search, {@code null} for full list
	 * @return the list of {@link Patient}s (could be empty)
	 * @throws OHServiceException
	 */
	public List<Patient> getPatientsByOneOfFieldsLike(String keyword) throws OHServiceException {
		return ioOperations.getPatientsByOneOfFieldsLike(keyword);
	}

	public PatientProfilePhoto retrievePatientProfilePhoto(Patient patient) throws OHServiceException {
		return ioOperations.retrievePatientProfilePhoto(patient);
	}

	/**
	 * Method that merges {@link Patient}s and all clinic details under the same PAT_ID.
	 *
	 * @param mergedPatient
	 * @param patient2
	 * @throws OHServiceException
	 */
	public void mergePatient(Patient mergedPatient, Patient patient2) throws OHServiceException {
		if (mergedPatient.getBirthDate() != null && StringUtils.isEmpty(mergedPatient.getAgetype())) {
			// mergedPatient only Age
			LocalDate bdate2 = patient2.getBirthDate();
			int age2 = patient2.getAge();
			String ageType2 = patient2.getAgetype();
			if (bdate2 != null) {
				// patient2 has BirthDate
				mergedPatient.setAge(age2);
				mergedPatient.setBirthDate(bdate2);
			}
			if (bdate2 != null && StringUtils.isNotEmpty(ageType2)) {
				// patient2 has AgeType
				mergedPatient.setAge(age2);
				mergedPatient.setAgetype(ageType2);
			}
		}

		if (StringUtils.isEmpty(mergedPatient.getAddress())) {
			mergedPatient.setAddress(patient2.getAddress());
		}

		if (StringUtils.isEmpty(mergedPatient.getCity())) {
			mergedPatient.setCity(patient2.getCity());
		}

		if (StringUtils.isEmpty(mergedPatient.getNextKin())) {
			mergedPatient.setNextKin(patient2.getNextKin());
		}

		if (StringUtils.isEmpty(mergedPatient.getTelephone())) {
			mergedPatient.setTelephone(patient2.getTelephone());
		}

		if (StringUtils.isEmpty(mergedPatient.getMotherName())) {
			mergedPatient.setMotherName(patient2.getMotherName());
		}

		if (mergedPatient.getMother() == 'U') {
			mergedPatient.setMother(patient2.getMother());
		}

		if (StringUtils.isEmpty(mergedPatient.getFatherName())) {
			mergedPatient.setFatherName(patient2.getFatherName());
		}

		if (mergedPatient.getFather() == 'U') {
			mergedPatient.setFather(patient2.getFather());
		}

		if (StringUtils.isEmpty(mergedPatient.getBloodType())) {
			mergedPatient.setBloodType(patient2.getBloodType());
		}

		if (mergedPatient.getHasInsurance() == 'U') {
			mergedPatient.setHasInsurance(patient2.getHasInsurance());
		}

		if (mergedPatient.getParentTogether() == 'U') {
			mergedPatient.setParentTogether(patient2.getParentTogether());
		}

		if (StringUtils.isEmpty(mergedPatient.getNote())) {
			mergedPatient.setNote(patient2.getNote());
		} else {
			String note = mergedPatient.getNote();
			mergedPatient.setNote(patient2.getNote() + "\n\n" + note);
		}

		validateMergePatients(mergedPatient, patient2);
		ioOperations.mergePatientHistory(mergedPatient, patient2);
	}

	/**
	 * Verify if the object is valid for CRUD and return a list of errors, if any.
	 *
	 * @param patient
	 * @throws OHDataValidationException
	 */
	protected void validatePatient(Patient patient) throws OHDataValidationException {
		List<OHExceptionMessage> errors = new ArrayList<>();

		if (StringUtils.isEmpty(patient.getFirstName())) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.insertfirstname.msg")));
		}
		if (StringUtils.isEmpty(patient.getSecondName())) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.insertsecondname.msg")));
		}
		if (!checkAge(patient)) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.insertvalidage.msg")));
		}
		if (' ' == patient.getSex()) {
			errors.add(new OHExceptionMessage(MessageBundle.getMessage("angal.patient.pleaseselectpatientssex.msg")));
		}
		if (!errors.isEmpty()) {
			throw new OHDataValidationException(errors);
		}
	}

	private boolean checkAge(Patient patient) {
		LocalDate now = LocalDate.now();
		LocalDate birthDate = patient.getBirthDate();
		if (patient.getAge() < 0 || patient.getAge() > 200) {
			return false;
		}
		return birthDate != null && !birthDate.isAfter(now);
	}

	/**
	 * Method that returns the full list of Cities of the {@link Patient}s not logically deleted.
	 * 
	 * @return the list of Cities (could be empty)
	 * @throws OHServiceException
	 */
	public List<String> getCities() throws OHServiceException {
		return ioOperations.getCities();
	}
	
	/**
	 * Method that returns the list of {@link Patient}s with specified codes.
	 *
	 * @param codes - the list of patient's code.
	 * @return the list of {@link Patient}s.
	 * @throws OHServiceException
	 */
	public List<Patient> getPatientByCodes(List<Integer> codes) throws OHServiceException {
		return ioOperations.getPatientByCodes(codes);
	}

	/**
	 * Method that returns the list of {@link Patient}s with specified codes.
	 *
	 * @param identifier
	 * @return {@link Boolean} value.
	 * @throws OHServiceException
	 */
	public boolean isPatientIdentifierPresent(String identifier) throws OHServiceException {
		return ioOperations.isPatientIdentifierPresent(identifier);
	}
}
