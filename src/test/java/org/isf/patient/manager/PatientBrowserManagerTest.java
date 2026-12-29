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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.isf.utils.pii.PersonallyIdentifiableInformation.ANONYMIZED_TEXT;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.assertj.core.api.Condition;
import org.isf.OHCoreTestCase;
import org.isf.accounting.TestBill;
import org.isf.accounting.model.Bill;
import org.isf.accounting.service.AccountingBillIoOperationRepository;
import org.isf.exa.TestExam;
import org.isf.exa.model.Exam;
import org.isf.exa.service.ExamIoOperationRepository;
import org.isf.exatype.TestExamType;
import org.isf.exatype.model.ExamType;
import org.isf.exatype.service.ExamTypeIoOperationRepository;
import org.isf.generaldata.GeneralData;
import org.isf.lab.TestLaboratory;
import org.isf.lab.model.Laboratory;
import org.isf.lab.service.LabIoOperationRepository;
import org.isf.patient.TestPatient;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Source;
import org.isf.patient.model.PatientProfilePhoto;
import org.isf.patient.service.PatientIoOperationRepository;
import org.isf.patient.service.PatientIoOperations;
import org.isf.patient.service.PatientNotesProvider;
import org.isf.priceslist.TestPriceList;
import org.isf.priceslist.model.PriceList;
import org.isf.priceslist.service.PricesListIoOperationRepository;
import org.isf.sms.model.Sms;
import org.isf.sms.service.SmsIoOperationRepository;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.utils.exception.OHException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.pagination.PagedResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PatientBrowserManagerTest extends OHCoreTestCase {

	private static final String SMS_NUMBER = "+39123456789";

	private static TestPatient testPatient;
	private static TestPriceList testPriceList;
	private static TestBill testBill;
	private static TestExamType testExamType;
	private static TestExam testExam;
	private static TestLaboratory testLaboratory;

	@Autowired
	List<PatientNotesProvider> patientNotesProviders;
	@Autowired
	PatientIoOperations patientIoOperation;
	@Autowired
	PatientIoOperationRepository patientIoOperationRepository;
	@Autowired
	PatientBrowserManager patientBrowserManager;
	@Autowired
	PricesListIoOperationRepository priceListIoOperationRepository;
	@Autowired
	AccountingBillIoOperationRepository accountingBillIoOperationRepository;
	@Autowired
	ExamTypeIoOperationRepository examTypeIoOperationRepository;
	@Autowired
	ExamIoOperationRepository examIoOperationRepository;
	@Autowired
	LabIoOperationRepository labIoOperationRepository;
	@Autowired
	SmsIoOperationRepository smsIoOperationRepository;
	@Autowired
	EntityManager entityManager;

	@BeforeAll
	static void setUpClass() {
		GeneralData.PATIENTPHOTOSTORAGE = "DB";
		testPatient = new TestPatient();
		testPriceList = new TestPriceList();
		testBill = new TestBill();
		testExamType = new TestExamType();
		testExam = new TestExam();
		testLaboratory = new TestLaboratory();
	}

	@BeforeEach
	void setUp() {
		cleanH2InMemoryDb();
	}

	@Test
	void getPatient_shouldReturnSavedPatient() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientBrowserManager.getPatient();
		testPatient.check(patients.get(patients.size() - 1));
	}

	@Test
	void getPatientsPageable_shouldSplitFifteenPatientsIntoPagesOfTenAndFive() throws Exception {
		for (int idx = 0; idx < 15; idx++) {
			setupTestPatient(false);
		}

		// First page of 10
		PagedResponse<Patient> patients = patientBrowserManager.getPatientsPageable(0, 10);
		assertThat(patients.getData()).hasSize(10);
		testPatient.check(patients.getData().get(patients.getData().size() - 1));

		// Go get the next page or 10
		patients = patientBrowserManager.getPatientsPageable(1, 10);
		assertThat(patients.getData()).hasSize(5);
	}

	@Test
	void getPatients_shouldFindPatient_whenFirstNameBirthDateAndAddressMatch() throws Exception {
		setupTestPatient(false);
		Map<String, Object> params = new HashMap<>();
		params.put("firstName", "TestFirstName");
		params.put("birthDate", LocalDateTime.of(1984, Calendar.AUGUST, 14, 0, 0, 0));
		params.put("address", "TestAddress");
		List<Patient> patients = patientBrowserManager.getPatients(params);
		assertThat(patients).isNotEmpty();
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldReturnSavedPatient_whenKeywordIsNull() throws Exception {
		setupTestPatient(false);
		// Pay attention that query return with PAT_ID descendant
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(null);
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldFindPatient_whenKeywordIsFirstName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getFirstName());
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldFindPatient_whenKeywordIsPartOfFirstName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(
				foundPatient.getFirstName().substring(1, foundPatient.getFirstName().length() - 2));
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldFindPatient_whenKeywordIsSecondName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldFindPatient_whenKeywordIsSecondNameAndNoteIsNull() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldFindPatient_whenKeywordIsTaxCode() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getTaxCode());
		testPatient.check(patients.get(0));
	}

	@Test
	void getPatientsByOneOfFieldsLike_shouldReturnEmpty_whenKeywordMatchesNoPatient() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike("dupa");
		assertThat(patients).isEmpty();
	}

	@Test
	void retrievePatientProfilePhoto_shouldReturnProfilePhotoWithNullPhoto() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		PatientProfilePhoto patientProfilePhoto = patientBrowserManager.retrievePatientProfilePhoto(foundPatient);
		assertThat(patientProfilePhoto).isNotNull();
		assertThat(patientProfilePhoto.getPhoto()).isNull();
	}

	@Test
	void getPatientById_shouldReturnPatient_whenCodeExists() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientBrowserManager.getPatientById(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void getPatientById_shouldReturnNull_whenCodeDoesNotExist() throws Exception {
		assertThat(patientBrowserManager.getPatientById(-987654321)).isNull();
	}

	@Test
	void getPatientByIdentifier_shouldReturnMatchingPatients_whenIdentifierExists() throws Exception {
		// given:
		Integer firstCode = setupTestPatient(false);
		Integer secondCode = setupTestPatient(false);
		String identifier = patientIoOperation.getPatient(firstCode).getIdentifier();
		Patient otherPatient = testPatient.setup(false);
		otherPatient.setIdentifier("OtherIdentifier");
		patientIoOperationRepository.saveAndFlush(otherPatient);

		// when:
		List<Patient> patients = patientBrowserManager.getPatientByIdentifier(identifier);

		// then:
		assertThat(patients).hasSize(2)
				.extracting(Patient::getCode)
				.containsExactlyInAnyOrder(firstCode, secondCode);
	}

	@Test
	void getPatientByIdentifier_shouldReturnEmptyList_whenIdentifierDoesNotExist() throws Exception {
		setupTestPatient(false);

		List<Patient> patients = patientBrowserManager.getPatientByIdentifier("someIdentifierWeAreSureDoesNotExist");

		assertThat(patients).isEmpty();
	}

	@Test
	void getPatientByIdentifier_shouldReturnNull_whenIdentifierIsNull() throws Exception {
		assertThat(patientBrowserManager.getPatientByIdentifier(null)).isNull();
	}

	@Test
	void getPatientByIdentifier_shouldReturnNull_whenIdentifierIsEmpty() throws Exception {
		assertThat(patientBrowserManager.getPatientByIdentifier("")).isNull();
	}

	@Test
	void getPatientAll_shouldReturnPatient_whenCodeExists() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientBrowserManager.getPatientAll(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void savePatient_shouldSaveNewPatient() throws Exception {
		Patient patient = testPatient.setup(true);
		assertThat(patientBrowserManager.savePatient(patient)).isNotNull();
	}

	@Test
	void savePatient_shouldSaveNewFirstName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patient.setFirstName("someNewFirstName");
		Patient updatedPatient = patientBrowserManager.savePatient(patient);
		assertThat(updatedPatient).isNotNull();
		assertThat(updatedPatient.getFirstName()).isEqualTo(patient.getFirstName());
	}

	@Test
	void deletePatient_shouldMakePatientNotFoundByName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patientBrowserManager.deletePatient(patient);
		Patient deletedPatient = patientIoOperation.getPatient(patient.getName());
		assertThat(deletedPatient).isNull();
	}

	@Test
	void deletePatient_shouldMakePatientNotFoundByName_whenPatientExists() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patientBrowserManager.deletePatient(patient);
		Patient deletedPatient = patientIoOperation.getPatient(patient.getName());
		assertThat(deletedPatient).isNull();
	}

	@Test
	void isNamePresent_shouldReturnTrue_whenNameExists() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		assertThat(patientBrowserManager.isNamePresent(foundPatient.getName())).isTrue();
	}

	@Test
	void isNamePresent_shouldReturnFalse_whenNameDoesNotExist() throws Exception {
		assertThat(patientBrowserManager.isNamePresent("someNameWeAreSureDoesNotExist")).isFalse();
	}

	@Test
	void isPatientIdentifierPresent_shouldReturnTrue_whenIdentifierExists() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		assertThat(patientBrowserManager.isPatientIdentifierPresent(foundPatient.getIdentifier())).isTrue();
	}

	@Test
	void isPatientIdentifierPresent_shouldReturnFalse_whenIdentifierDoesNotExist() throws Exception {
		assertThat(patientBrowserManager.isPatientIdentifierPresent("someIdentifierWeAreSureDoesNotExist")).isFalse();
	}

	@Test
	void isPatientIdentifierPresent_shouldReturnFalse_whenIdentifierIsNull() throws Exception {
		assertThat(patientBrowserManager.isPatientIdentifierPresent(null)).isFalse();
	}

	@Test
	void isPatientIdentifierPresent_shouldReturnFalse_whenIdentifierIsEmpty() throws Exception {
		assertThat(patientBrowserManager.isPatientIdentifierPresent("")).isFalse();
	}

	@Test
	void getNextPatientCode_shouldReturnMaxCodePlusOne() throws Exception {
		Integer code = setupTestPatient(false);
		Integer max = patientBrowserManager.getNextPatientCode();
		assertThat((code + 1)).isEqualTo(max);
	}

	@Test
	void getCities_shouldReturnCityOfSavedPatient() throws  Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<String> cities = patientBrowserManager.getCities();
		assertThat(cities).isNotEmpty();
		assertThat(cities.get(0)).isEqualTo(foundPatient.getCity());
	}

	@Test
	void getCities_shouldReturnEmpty_whenNoPatientIsSaved() throws  Exception {
		List<String> cities = patientBrowserManager.getCities();
		assertThat(cities).isEmpty();
	}

	@Test
	void getMaritalList_shouldReturnNonEmptyList() throws Exception {
		resetHashMaps();
		String[] maritalDescriptionList = patientBrowserManager.getMaritalList();
		assertThat(maritalDescriptionList).isNotEmpty();
	}

	@Test
	void getMaritalTranslated_shouldReturnMatchingDescriptionOrUnknown() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getMaritalTranslated(null)).isEqualTo("angal.patient.maritalstatusunknown.txt");
		assertThat(patientBrowserManager.getMaritalTranslated("someKeyNotInTheList")).isEqualTo("angal.patient.maritalstatusunknown.txt");
		assertThat(patientBrowserManager.getMaritalTranslated("married")).isEqualTo("angal.patient.maritalstatusmarried.txt");
	}

	@Test
	void getMaritalKey_shouldReturnMatchingKeyOrUndefined() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getMaritalKey(null)).isEqualTo("undefined");
		assertThat(patientBrowserManager.getMaritalKey("someKeyNotInTheList")).isEqualTo("undefined");
		assertThat(patientBrowserManager.getMaritalKey("angal.patient.maritalstatusmarried.txt")).isEqualTo("married");
	}

	@Test
	void getProfessionList_shouldReturnNonEmptyList() throws Exception {
		resetHashMaps();
		String[] maritalDescriptionList = patientBrowserManager.getProfessionList();
		assertThat(maritalDescriptionList).isNotEmpty();
	}

	@Test
	void getProfessionTranslated_shouldReturnMatchingDescriptionOrUnknown() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getProfessionTranslated(null)).isEqualTo("angal.patient.profession.unknown.txt");
		assertThat(patientBrowserManager.getProfessionTranslated("someKeyNotInTheList")).isEqualTo("angal.patient.profession.unknown.txt");
		assertThat(patientBrowserManager.getProfessionTranslated("mining")).isEqualTo("angal.patient.profession.mining.txt");
	}

	@Test
	void getProfessionKey_shouldReturnMatchingKeyOrUndefined() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getProfessionKey(null)).isEqualTo("undefined");
		assertThat(patientBrowserManager.getProfessionKey("someKeyNotInTheList")).isEqualTo("undefined");
		assertThat(patientBrowserManager.getProfessionKey("angal.patient.profession.mining.txt")).isEqualTo("mining");
	}

	@Test
	void savePatient_shouldThrow_whenFirstNameIsEmpty() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setFirstName("");

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenFirstNameIsNull() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setFirstName(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenSecondNameIsEmpty() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSecondName("");

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenSecondNameIsNull() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSecondName(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenBirthDateIsNull() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenBirthDateIsMoreThan200YearsAgo() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(LocalDate.of(999, 1, 1));

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenBirthDateIsNullAndAgeIsNegative() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);
			patient.setAge(-1);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenBirthDateIsNullAndAgeIsOver200() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);
			patient.setAge(201);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void savePatient_shouldThrow_whenSexIsBlank() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSex(' ');

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void getPatientNotes_shouldListNonEmptyNotesOfPatient() throws Exception {
		Patient patient = testPatient.setup(false);
		patient.setNote("Patient note");
		Patient otherPatient = testPatient.setup(false);
		patientIoOperationRepository.saveAndFlush(patient);
		patientIoOperationRepository.saveAndFlush(otherPatient);
		ExamType examType = examTypeIoOperationRepository.saveAndFlush(testExamType.setup(false));
		Exam exam = examIoOperationRepository.saveAndFlush(testExam.setup(examType, 1, false));
		Laboratory laboratory = testLaboratory.setup(exam, patient, false);
		laboratory.setNote("Laboratory note");
		labIoOperationRepository.saveAndFlush(laboratory);
		Laboratory emptyNote = testLaboratory.setup(exam, patient, false);
		emptyNote.setNote(" ");
		labIoOperationRepository.saveAndFlush(emptyNote);
		labIoOperationRepository.saveAndFlush(testLaboratory.setup(exam, otherPatient, false));

		List<PatientNote> notes = patientBrowserManager.getPatientNotes(patient.getCode());

		assertThat(notes).extracting(PatientNote::source, PatientNote::recordId, PatientNote::text)
				.containsExactly(tuple(Source.PATIENT, patient.getCode(), "Patient note"), tuple(Source.LABORATORY, laboratory.getCode(), "Laboratory note"));
	}


	@Test
	void getPatientNotes_shouldUseAllNotesProviders() {
		assertThat(patientNotesProviders).hasSize(9);
	}


	@Test
	void getPatientNotes_shouldThrow_whenPatientDoesNotExist() {
		assertThatThrownBy(() -> patientBrowserManager.getPatientNotes(-1)).isInstanceOf(OHServiceException.class);
	}


	@Test
	void anonymizePatient_shouldEraseIdentifyingDataAndKeepRecord() throws Exception {
		Integer code = setupTestPatient(false);
		int birthYear = patientIoOperation.getPatient(code).getBirthDate().getYear();

		Patient anonymized = patientBrowserManager.anonymizePatient(code);

		assertThat(anonymized.isAnonymized()).isTrue();
		assertThat(anonymized.getFirstName()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymized.getSecondName()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymized.getTaxCode()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymized.getAddress()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymized.getNextKin()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymized.getMaritalStatus()).isEqualTo("unknown");
		assertThat(anonymized.getProfession()).isEqualTo("unknown");
		// only the birth year is kept, the exact day/month is dropped
		assertThat(anonymized.getBirthDate()).isEqualTo(LocalDate.of(birthYear, 1, 1));
		// the record itself is preserved (not logically deleted), only the identifying data is erased
		Patient reloaded = patientIoOperation.getPatient(code);
		assertThat(reloaded).isNotNull();
		assertThat(reloaded.isAnonymized()).isTrue();
	}


	@Test
	void anonymizePatient_shouldThrow_whenPatientIsAlreadyAnonymized() throws Exception {
		Integer code = setupTestPatient(false);
		patientBrowserManager.anonymizePatient(code);

		assertThatThrownBy(() -> patientBrowserManager.anonymizePatient(code)).isInstanceOf(OHServiceException.class);
	}


	@Test
	void anonymizePatient_shouldAnonymizeCopiesInLinkedRecordsOfPatientOnly() throws Exception {
		Patient patient = testPatient.setup(false);
		Patient otherPatient = testPatient.setup(false);
		patientIoOperationRepository.saveAndFlush(patient);
		patientIoOperationRepository.saveAndFlush(otherPatient);
		PriceList priceList = testPriceList.setup(false);
		priceListIoOperationRepository.saveAndFlush(priceList);
		Bill bill = accountingBillIoOperationRepository.saveAndFlush(testBill.setup(priceList, patient, null, false));
		Bill otherPatientBill = accountingBillIoOperationRepository.saveAndFlush(testBill.setup(priceList, otherPatient, null, false));
		int billLock = bill.getLock();
		ExamType examType = examTypeIoOperationRepository.saveAndFlush(testExamType.setup(false));
		Exam exam = examIoOperationRepository.saveAndFlush(testExam.setup(examType, 1, false));
		Laboratory laboratory = labIoOperationRepository.saveAndFlush(testLaboratory.setup(exam, patient, false));
		Laboratory otherPatientLaboratory = labIoOperationRepository.saveAndFlush(testLaboratory.setup(exam, otherPatient, false));
		int laboratoryLock = laboratory.getLock();
		Sms pendingSms = smsIoOperationRepository.saveAndFlush(reminder(patient, "visit", null));
		Sms sentSms = smsIoOperationRepository.saveAndFlush(reminder(patient, "visit", LocalDateTime.now()));
		Sms pendingTherapySms = smsIoOperationRepository.saveAndFlush(reminder(patient, "therapy", null));
		Sms sentTherapySms = smsIoOperationRepository.saveAndFlush(reminder(patient, "therapy", LocalDateTime.now()));
		Sms otherPatientSms = smsIoOperationRepository.saveAndFlush(reminder(otherPatient, "visit", null));

		patientBrowserManager.anonymizePatient(patient.getCode());
		// the copies are updated in the database: read them again instead of the entities already loaded
		entityManager.clear();

		Bill anonymizedBill = accountingBillIoOperationRepository.findById(bill.getId()).orElseThrow();
		assertThat(anonymizedBill.getPatName()).isEqualTo(ANONYMIZED_TEXT);
		// a bill opened before the anonymization cannot be saved back with the real name
		assertThat(anonymizedBill.getLock()).isEqualTo(billLock + 1);
		Laboratory anonymizedLaboratory = labIoOperationRepository.findById(laboratory.getCode()).orElseThrow();
		assertThat(anonymizedLaboratory.getPatName()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(anonymizedLaboratory.getLock()).isEqualTo(laboratoryLock + 1);
		// the copies of the other patient are left as they are
		assertThat(accountingBillIoOperationRepository.findById(otherPatientBill.getId()).orElseThrow().getPatName()).isEqualTo("TestPatName");
		assertThat(labIoOperationRepository.findById(otherPatientLaboratory.getCode()).orElseThrow().getPatName()).isEqualTo("TestPatientName");
		// a reminder not sent yet would still reach the patient, a sent one only keeps no number
		assertThat(smsIoOperationRepository.findById(pendingSms.getSmsId())).isEmpty();
		assertThat(smsIoOperationRepository.findById(sentSms.getSmsId()).orElseThrow().getSmsNumber()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(smsIoOperationRepository.findById(pendingTherapySms.getSmsId())).isEmpty();
		assertThat(smsIoOperationRepository.findById(sentTherapySms.getSmsId()).orElseThrow().getSmsNumber()).isEqualTo(ANONYMIZED_TEXT);
		assertThat(smsIoOperationRepository.findById(otherPatientSms.getSmsId()).orElseThrow().getSmsNumber()).isEqualTo(SMS_NUMBER);
	}


	@Test
	void savePatient_shouldThrow_whenPersonalDataOfAnonymizedPatientChanges() throws Exception {
		Integer code = setupTestPatient(false);
		patientBrowserManager.anonymizePatient(code);
		Patient patient = patientBrowserManager.getPatientById(code);
		patient.setProfession("medicine");

		assertThatThrownBy(() -> patientBrowserManager.savePatient(patient)).isInstanceOf(OHDataValidationException.class);
		// reading the stored data did not write the change to the database
		entityManager.clear();
		assertThat(patientBrowserManager.getPatientById(code).getProfession()).isEqualTo("unknown");
	}


	@Test
	void savePatient_shouldKeepAnonymizedData_whenPatientIsAnonymized() throws Exception {
		Integer code = setupTestPatient(false);
		patientBrowserManager.anonymizePatient(code);
		Patient patient = patientBrowserManager.getPatientById(code);
		// a client that does not send the flag
		patient.setAnonymized(false);
		patient.setBloodType("0+");
		// a client that does not send these fields
		patient.setMaritalStatus(null);
		patient.setNextKin(null);
		LocalDate storedBirthDate = patient.getBirthDate();
		// the GUI recomputes the birth date from the age at every save
		patient.setBirthDate(LocalDate.now().minusYears(40));

		patientBrowserManager.savePatient(patient);

		Patient saved = patientBrowserManager.getPatientById(code);
		assertThat(saved.isAnonymized()).isTrue();
		assertThat(saved.getBloodType()).isEqualTo("0+");
		assertThat(saved.getBirthDate()).isEqualTo(storedBirthDate);
		assertThat(saved.getMaritalStatus()).isEqualTo("unknown");
		assertThat(saved.getNextKin()).isEqualTo(ANONYMIZED_TEXT);
	}


	private static Sms reminder(Patient patient, String module, LocalDateTime sent) {
		String patientCode = String.valueOf(patient.getCode());
		return new Sms(0, LocalDateTime.now(), LocalDateTime.now().plusDays(1), SMS_NUMBER, "Reminder", sent, "admin", module, patientCode);
	}

	private void resetHashMaps() throws Exception {
		Field diuresisDescriptionHashMap = patientBrowserManager.getClass().getDeclaredField("maritalHashMap");
		diuresisDescriptionHashMap.setAccessible(true);
		diuresisDescriptionHashMap.set(patientBrowserManager, null);

		Field bowelDescriptionHashMap = patientBrowserManager.getClass().getDeclaredField("professionHashMap");
		bowelDescriptionHashMap.setAccessible(true);
		bowelDescriptionHashMap.set(patientBrowserManager, null);
	}

	private Integer setupTestPatient(boolean usingSet) throws OHException {
		Patient patient = testPatient.setup(usingSet);
		patientIoOperationRepository.saveAndFlush(patient);
		return patient.getCode();
	}

}
