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
package org.isf.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;
import static org.isf.utils.pii.PersonallyIdentifiableInformation.ANONYMIZED_TEXT;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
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
import org.isf.generaldata.MessageBundle;
import org.isf.lab.TestLaboratory;
import org.isf.lab.model.Laboratory;
import org.isf.lab.service.LabIoOperationRepository;
import org.isf.opd.TestOpd;
import org.isf.opd.model.Opd;
import org.isf.patient.manager.PatientBrowserManager;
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
import org.isf.utils.exception.model.OHExceptionMessage;
import org.isf.utils.pagination.PagedResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class Tests extends OHCoreTestCase {

	private static final String SMS_NUMBER = "+39123456789";

	private static TestPatient testPatient;
	private static TestOpd testOpd;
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
		testOpd = new TestOpd();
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
	void testPatientGets() throws Exception {
		Integer code = setupTestPatient(false);
		checkPatientIntoDb(code);
	}

	@Test
	void testPatientSets() throws Exception {
		Integer code = setupTestPatient(true);
		checkPatientIntoDb(code);
	}

	@Test
	void testIoGetPatients() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientIoOperation.getPatients();
		testPatient.check(patients.get(patients.size() - 1));
	}
	
	@Test
	void testIoGetPatientsPageable() throws Exception {
		setupTestPatient(false); 
		PagedResponse<Patient> patients = patientIoOperation.getPatientsPageable(createPageRequest());
		testPatient.check(patients.getData().get(patients.getData().size() - 1)); 
	}
	 
	private Pageable createPageRequest() {
		return PageRequest.of(0, 10); // Page size 10
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLike() throws Exception {
		setupTestPatient(false);
		// Pay attention that query return with PAT_ID descendant
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(null);
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeFirstName() throws Exception {
		// given:
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		// when:
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(foundPatient.getFirstName());

		// then:
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeMiddleOfFirstName() throws Exception {
		// given:
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		// when:
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(
				foundPatient.getFirstName().substring(1, foundPatient.getFirstName().length() - 2));

		// then:
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeSecondName() throws Exception {
		// given:
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		// when:
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());

		// then:
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeNote() throws Exception {
		// given:
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		// when:
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());

		// then:
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeTaxCode() throws Exception {
		// given:
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		// when:
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike(foundPatient.getTaxCode());

		// then:
		testPatient.check(patients.get(0));
	}

	@Test
	void testIoGetPatientsByOneOfFieldsLikeNotExistingStringShouldNotFindAnything() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientIoOperation.getPatientsByOneOfFieldsLike("dupa");
		assertThat(patients).isEmpty();
	}

	@Test
	void testIoGetPatientFromName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientIoOperation.getPatient(foundPatient.getName());
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void testIoGetPatientFromNameDoesNotExist() throws Exception {
		assertThat(patientIoOperation.getPatient("someUnusualNameThatWillNotBeFound")).isNull();
	}

	@Test
	void testIoGetPatientFromCode() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientIoOperation.getPatient(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void testIoGetPatientFromExistingCode() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patient = patientIoOperation.getPatientByIdentifier("TestIdentifier");
		assertThat(patient.get(0).getName()).isEqualTo(foundPatient.getName());
		assertThat(patient.get(0).getIdentifier()).isEqualTo(foundPatient.getIdentifier());
		assertThat(patient.get(0).getCode()).isEqualTo(foundPatient.getCode());
		assertThat(true).isEqualTo(patientIoOperation.isPatientIdentifierPresent("TestIdentifier"));
	}

	@Test
	void testIoGetPatientFromCodeDoesNotExist() throws Exception {
		assertThat(patientIoOperation.getPatient(-987654321)).isNull();
	}

	@Test
	void testIoGetPatientAll() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientIoOperation.getPatientAll(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void testIoGetPatientsByParams() throws Exception {
		setupTestPatient(false);
		Map<String, Object> params = new HashMap<>();
		params.put("firstName", "TestFirstName");
		params.put("birthDate", LocalDateTime.of(1984, Calendar.AUGUST, 14, 0, 0, 0));
		params.put("address", "TestAddress");
		List<Patient> patients = patientIoOperation.getPatients(params);
		assertThat(patients).isNotEmpty();
	}

	@Test
	void testIoSaveNewPatient() throws Exception {
		Patient patient = testPatient.setup(true);
		assertThat(patientIoOperation.savePatient(patient)).isNotNull();
	}

	@Test
	void testIoUpdatePatient() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patient.setFirstName("someNewFirstName");
		Patient updatedPatient = patientIoOperation.updatePatient(patient);
		assertThat(updatedPatient.getFirstName()).isEqualTo(patient.getFirstName());
	}

	@Test
	void testIoDeletePatient() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patientIoOperation.deletePatient(patient);
		Patient deletedPatient = patientIoOperation.getPatient(patient.getName());
		assertThat(deletedPatient).isNull();
	}

	@Test
	void testDeletePatientStampsDeletedDate() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		assertThat(patient.getDeletedDate()).isNull();

		patientIoOperation.deletePatient(patient);

		Patient deleted = patientIoOperationRepository.findById(code).orElse(null);
		assertThat(deleted).isNotNull();
		assertThat(deleted.getDeleted()).isEqualTo('Y');
		assertThat(deleted.getDeletedDate()).isNotNull();
	}

	@Test
	void testIoIsPatientPresent() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		boolean result = patientIoOperation.isPatientPresentByName(foundPatient.getName());
		assertThat(result).isTrue();
	}

	@Test
	void testIoGetNextPatientCode() throws Exception {
		Integer code = setupTestPatient(false);
		Integer max = patientIoOperation.getNextPatientCode();
		assertThat((code + 1)).isEqualTo(max);
	}

	@Test
	void testIoIsCodePresent() throws Exception {
		Integer code = setupTestPatient(false);
		assertThat(patientIoOperation.isCodePresent(code)).isTrue();
		assertThat(patientIoOperation.isCodePresent(-987)).isFalse();
	}

	@Test
	void testCountAllActivePatients() throws Exception {
		assertThat(patientIoOperation.countAllActivePatients()).isZero();
		setupTestPatient(true);
		assertThat(patientIoOperation.countAllActivePatients()).isOne();
	}

	@Test
	void testMergePatientHistory() throws Exception {
		// given:
		Patient mergedPatient = testPatient.setup(false);
		Patient obsoletePatient = testPatient.setup(false);
		patientIoOperationRepository.saveAndFlush(mergedPatient);
		patientIoOperationRepository.saveAndFlush(obsoletePatient);

		// when:
		patientIoOperation.mergePatientHistory(mergedPatient, obsoletePatient);

		// then:
		assertThatObsoletePatientWasDeletedAndMergedIsTheActiveOne(mergedPatient, obsoletePatient);
	}

	@Test
	void testMgrGetPatients() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientBrowserManager.getPatient();
		testPatient.check(patients.get(patients.size() - 1));
	}

	@Test
	void testMgrGetPatientsPageable() throws Exception {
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
	void testMgrGetPatientsByParams() throws Exception {
		setupTestPatient(false);
		Map<String, Object> params = new HashMap<>();
		params.put("firstName", "TestFirstName");
		params.put("birthDate", LocalDateTime.of(1984, Calendar.AUGUST, 14, 0, 0, 0));
		params.put("address", "TestAddress");
		List<Patient> patients = patientBrowserManager.getPatients(params);
		assertThat(patients).isNotEmpty();
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLike() throws Exception {
		setupTestPatient(false);
		// Pay attention that query return with PAT_ID descendant
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(null);
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeFirstName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getFirstName());
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeMiddleOfFirstName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);

		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(
				foundPatient.getFirstName().substring(1, foundPatient.getFirstName().length() - 2));
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeSecondName() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeNote() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getSecondName());
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeTaxCode() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike(foundPatient.getTaxCode());
		testPatient.check(patients.get(0));
	}

	@Test
	void testMgrGetPatientsByOneOfFieldsLikeNotExistingStringShouldNotFindAnything() throws Exception {
		setupTestPatient(false);
		List<Patient> patients = patientBrowserManager.getPatientsByOneOfFieldsLike("dupa");
		assertThat(patients).isEmpty();
	}

	@Test
	void testMgrRetrievePatientProfilePhoto() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		PatientProfilePhoto patientProfilePhoto = patientBrowserManager.retrievePatientProfilePhoto(foundPatient);
		assertThat(patientProfilePhoto).isNotNull();
		assertThat(patientProfilePhoto.getPhoto()).isNull();
	}

	@Test
	void testMgrGetPatientById() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientBrowserManager.getPatientById(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void testMgrGetPatientByIdDoesNotExist() throws Exception {
		assertThat(patientBrowserManager.getPatientById(-987654321)).isNull();
	}

	@Test
	void testMgrGetPatientAll() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		Patient patient = patientBrowserManager.getPatientAll(code);
		assertThat(patient.getName()).isEqualTo(foundPatient.getName());
	}

	@Test
	void testMgrSaveNewPatient() throws Exception {
		Patient patient = testPatient.setup(true);
		assertThat(patientBrowserManager.savePatient(patient)).isNotNull();
	}

	@Test
	void testMgrUpdatePatient() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patient.setFirstName("someNewFirstName");
		Patient updatedPatient = patientBrowserManager.savePatient(patient);
		assertThat(updatedPatient).isNotNull();
		assertThat(updatedPatient.getFirstName()).isEqualTo(patient.getFirstName());
	}

	@Test
	void testMgrDeletePatient() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patientBrowserManager.deletePatient(patient);
		Patient deletedPatient = patientIoOperation.getPatient(patient.getName());
		assertThat(deletedPatient).isNull();
	}

	@Test
	void testMgrDeletePatientNotFound() throws Exception {
		Integer code = setupTestPatient(false);
		Patient patient = patientIoOperation.getPatient(code);
		patientBrowserManager.deletePatient(patient);
		Patient deletedPatient = patientIoOperation.getPatient(patient.getName());
		assertThat(deletedPatient).isNull();
	}

	@Test
	void testMgrIsNamePresent() throws Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		assertThat(patientBrowserManager.isNamePresent(foundPatient.getName())).isTrue();
	}

	@Test
	void testMgrIsNamePresentNotFound() throws Exception {
		assertThat(patientBrowserManager.isNamePresent("someNameWeAreSureDoesNotExist")).isFalse();
	}

	@Test
	void testMgrGetNextPatientCode() throws Exception {
		Integer code = setupTestPatient(false);
		Integer max = patientBrowserManager.getNextPatientCode();
		assertThat((code + 1)).isEqualTo(max);
	}

	@Test
	void testGetCities() throws  Exception {
		Integer code = setupTestPatient(false);
		Patient foundPatient = patientIoOperation.getPatient(code);
		List<String> cities = patientBrowserManager.getCities();
		assertThat(cities).isNotEmpty();
		assertThat(cities.get(0)).isEqualTo(foundPatient.getCity());
	}

	@Test
	void testGetCitiesNoneFound() throws  Exception {
		List<String> cities = patientBrowserManager.getCities();
		assertThat(cities).isEmpty();
	}

	@Test
	void testMgrGetMaritalList() throws Exception {
		resetHashMaps();
		String[] maritalDescriptionList = patientBrowserManager.getMaritalList();
		assertThat(maritalDescriptionList).isNotEmpty();
	}

	@Test
	void testMgrGetMaritalTranslated() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getMaritalTranslated(null)).isEqualTo("angal.patient.maritalstatusunknown.txt");
		assertThat(patientBrowserManager.getMaritalTranslated("someKeyNotInTheList")).isEqualTo("angal.patient.maritalstatusunknown.txt");
		assertThat(patientBrowserManager.getMaritalTranslated("married")).isEqualTo("angal.patient.maritalstatusmarried.txt");
	}

	@Test
	void testMgrGetMaritalKey() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getMaritalKey(null)).isEqualTo("undefined");
		assertThat(patientBrowserManager.getMaritalKey("someKeyNotInTheList")).isEqualTo("undefined");
		assertThat(patientBrowserManager.getMaritalKey("angal.patient.maritalstatusmarried.txt")).isEqualTo("married");
	}

	@Test
	void testMgrGetProfessionList() throws Exception {
		resetHashMaps();
		String[] maritalDescriptionList = patientBrowserManager.getProfessionList();
		assertThat(maritalDescriptionList).isNotEmpty();
	}

	@Test
	void testMgrGetProfessionTranslated() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getProfessionTranslated(null)).isEqualTo("angal.patient.profession.unknown.txt");
		assertThat(patientBrowserManager.getProfessionTranslated("someKeyNotInTheList")).isEqualTo("angal.patient.profession.unknown.txt");
		assertThat(patientBrowserManager.getProfessionTranslated("mining")).isEqualTo("angal.patient.profession.mining.txt");
	}

	@Test
	void testMgrGetProfessionKey() throws Exception {
		resetHashMaps();
		// TODO: if resource bundles are made avaiable in core then the values being compared will need to change
		assertThat(patientBrowserManager.getProfessionKey(null)).isEqualTo("undefined");
		assertThat(patientBrowserManager.getProfessionKey("someKeyNotInTheList")).isEqualTo("undefined");
		assertThat(patientBrowserManager.getProfessionKey("angal.patient.profession.mining.txt")).isEqualTo("mining");
	}

	@Test
	void testMgrPatientValidationNoFirstName() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setFirstName("");

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationNullFirstName() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setFirstName(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationNoSecondName() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSecondName("");

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationNullSecondName() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSecondName(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationBirthDateNull() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationBirthDateTooFarInFuture() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(LocalDate.of(999, 1, 1));

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationAgeLessThanZero() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);
			patient.setAge(-1);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationAgeToHigh() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setBirthDate(null);
			patient.setAge(201);

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testMgrPatientValidationSexEmpty() {
		assertThatThrownBy(() -> {
			Patient patient = testPatient.setup(true);

			patient.setSex(' ');

			patientBrowserManager.savePatient(patient);
		}).isInstanceOf(OHServiceException.class).has(new Condition<Throwable>(
				(e -> ((OHServiceException) e).getMessages().size() == 1), "Expecting single validation error"));
	}

	@Test
	void testPatientOpdConstructor() throws Exception {
		Opd opd = testOpd.setup(null, null, null, null, false);
		Patient patient = new Patient(opd);

		assertThat(patient.getSex()).isEqualTo('F');
		assertThat(patient.getCode()).isNull();
		assertThat(patient.getBirthDate()).isNull();

		assertThat(patient.getDeleted()).isEqualTo('N');
		patient.setDeleted('Y');
		assertThat(patient.getDeleted()).isEqualTo('Y');
	}

	@Test
	void testPatientConstructor() {
		Patient patient = new Patient(99, "firstName", "secondName", "name", null, 99, " ", 'F', "address",
				"city", "nextOfKin", "noPhone", "note", "motherName", ' ', "fatherName", ' ',
				"bloodType", ' ', ' ', "personalCode", "maritalStatus", "profession");

		assertThat(patient.getCode()).isEqualTo(99);
		assertThat(patient.getSex()).isEqualTo('F');
		assertThat(patient.getBirthDate()).isNull();

		assertThat(patient.getLock()).isZero();
		patient.setLock(99);
		assertThat(patient.getLock()).isEqualTo(99);
	}

	@Test
	void testPatientGetSearchString() throws Exception {
		Patient patient = testPatient.setup(false);
		patient.setCode(1);
		assertThat(patient.getSearchString()).isEqualTo("1 testfirstname testsecondname testcity testaddress TestTelephone testtaxcode ");
	}

	@Test
	void testPatientGetInformations() throws Exception {
		Patient patient = testPatient.setup(false);
		patient.setNote("someNote");
		assertThat(patient.getInformations()).isEqualTo("TestCity - TestAddress - TestTelephone - someNote - TestTaxCode");
	}

	@Test
	void testPatientEquals() throws Exception {
		Patient patient = testPatient.setup(false);
		assertThat(patient)
				.isEqualTo(patient)
				.isNotNull()
				.isNotEqualTo("someString");
		Patient patient2 = testPatient.setup(true);
		patient.setCode(1);
		patient.setCode(2);
		assertThat(patient).isNotEqualTo(patient2);
		patient2.setCode(patient.getCode());
		assertThat(patient).isEqualTo(patient2);
	}

	@Test
	void testPatientHashCode() throws Exception {
		Patient patient = testPatient.setup(false);
		patient.setCode(1);
		// compute
		int hashCode = patient.hashCode();
		assertThat(hashCode).isEqualTo(23 * 133 + 1);
		// check stored value
		assertThat(patient.hashCode()).isEqualTo(hashCode);

		Patient patent2 = testPatient.setup(true);
		patent2.setCode(null);
		assertThat(patent2.hashCode()).isEqualTo(23 * 133);
	}

	// This test requires access to the opencv java native library
	@Disabled
	@Test
	void testPatientProfilePhoto() throws Exception {
		Patient patient = testPatient.setup(true);
		PatientProfilePhoto patientProfilePhoto = new PatientProfilePhoto();

		File file = new File(getClass().getResource("patient.jpg").getFile());
		byte[] bytes = Files.readAllBytes(file.toPath());
		patientProfilePhoto.setPhoto(bytes);
		assertThat(patientProfilePhoto.getPhotoAsImage()).isNotNull();

		patientProfilePhoto.setPhoto(null);
		assertThat(patientProfilePhoto.getPhoto()).isNull();

		patientProfilePhoto.setPatient(patient);
		assertThat(patientProfilePhoto.getPatient()).isEqualTo(patient);
	}
	
	@Test
	void testIoGetPatientsByCodes() throws Exception {
		// given:
		Integer firstcode = setupTestPatientWithPhoto(false);
		Integer secondcode = setupTestPatient(false);
		List<Integer> codes = List.of(firstcode, secondcode);

		// when:
		List<Patient> patients = patientIoOperation.getPatientByCodes(codes);

		// then:
		assertThat(patients).isNotNull();
		assertThat(patients).isNotEmpty();
		assertThat(patients.size()).isEqualTo(2);
	}

	private void resetHashMaps() throws Exception {
		Field diuresisDescriptionHashMap = patientBrowserManager.getClass().getDeclaredField("maritalHashMap");
		diuresisDescriptionHashMap.setAccessible(true);
		diuresisDescriptionHashMap.set(patientBrowserManager, null);

		Field bowelDescriptionHashMap = patientBrowserManager.getClass().getDeclaredField("professionHashMap");
		bowelDescriptionHashMap.setAccessible(true);
		bowelDescriptionHashMap.set(patientBrowserManager, null);
	}

	private void assertThatObsoletePatientWasDeletedAndMergedIsTheActiveOne(Patient mergedPatient, Patient obsoletePatient) throws OHException {
		Patient mergedPatientResult = patientIoOperationRepository.findById(mergedPatient.getCode()).orElse(null);
		assertThat(mergedPatientResult).isNotNull();
		Patient obsoletePatientResult = patientIoOperationRepository.findById(obsoletePatient.getCode()).orElse(null);
		assertThat(obsoletePatientResult).isNotNull();
		assertThat(obsoletePatientResult.getDeleted()).isEqualTo('Y');
		assertThat(mergedPatientResult.getDeleted()).isEqualTo('N');
	}

	@Test
	void testMgrAnonymizePatient() throws Exception {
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
	void testMgrGetPatientNotes() throws Exception {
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
	void testNotesProvidersAreRegistered() {
		assertThat(patientNotesProviders).hasSize(9);
	}

	@Test
	void testMgrGetPatientNotesUnknownPatientThrows() {
		assertThatThrownBy(() -> patientBrowserManager.getPatientNotes(-1)).isInstanceOf(OHServiceException.class);
	}

	@Test
	void testMgrAnonymizePatientAlreadyAnonymizedThrows() throws Exception {
		Integer code = setupTestPatient(false);
		patientBrowserManager.anonymizePatient(code);

		assertThatThrownBy(() -> patientBrowserManager.anonymizePatient(code)).isInstanceOf(OHServiceException.class);
	}

	@Test
	void testMgrAnonymizePatientLinkedData() throws Exception {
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
	void testMgrSavePatientAnonymizedPersonalDataChangeThrows() throws Exception {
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
	void testMgrSavePatientAnonymizedKeepsTheFlag() throws Exception {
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

	@Test
	void testMgrMergePatientAnonymizedThrows() throws Exception {
		Integer code = setupTestPatient(false);
		Integer otherCode = setupTestPatient(false);
		patientBrowserManager.anonymizePatient(otherCode);
		Patient patient = patientBrowserManager.getPatientById(code);
		Patient anonymized = patientBrowserManager.getPatientById(otherCode);

		String anonymizedMessage = MessageBundle.getMessage("angal.admission.cannotmergeanonymizedpatients.msg");
		Throwable thrown = catchThrowable(() -> patientBrowserManager.mergePatient(patient, anonymized));

		assertThat(thrown).isInstanceOf(OHDataValidationException.class);
		assertThat(((OHDataValidationException) thrown).getMessages()).extracting(OHExceptionMessage::getMessage).contains(anonymizedMessage);
		assertThat(patientBrowserManager.getPatientById(otherCode)).isNotNull();
	}

	private static Sms reminder(Patient patient, String module, LocalDateTime sent) {
		String patientCode = String.valueOf(patient.getCode());
		return new Sms(0, LocalDateTime.now(), LocalDateTime.now().plusDays(1), SMS_NUMBER, "Reminder", sent, "admin", module, patientCode);
	}

	private Integer setupTestPatient(boolean usingSet) throws OHException {
		Patient patient = testPatient.setup(usingSet);
		patientIoOperationRepository.saveAndFlush(patient);
		return patient.getCode();
	}
	
	private Integer setupTestPatientWithPhoto(boolean usingSet) throws OHException, IOException {
		Patient patient = testPatient.setup(usingSet);
		PatientProfilePhoto patientProfilePhoto = new PatientProfilePhoto();

		File file = new File(getClass().getResource("patient.jpg").getFile());
		byte[] bytes = Files.readAllBytes(file.toPath());
		patientProfilePhoto.setPhoto(bytes);
		patient.setPatientProfilePhoto(patientProfilePhoto);
		patientIoOperationRepository.saveAndFlush(patient);
		return patient.getCode();
	}

	private void checkPatientIntoDb(Integer code) throws OHServiceException {
		Patient foundPatient = patientIoOperation.getPatient(code);
		testPatient.check(foundPatient);
	}
}