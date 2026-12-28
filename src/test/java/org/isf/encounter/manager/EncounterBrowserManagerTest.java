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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.isf.OHCoreTestCase;
import org.isf.accounting.TestBill;
import org.isf.accounting.TestBillItems;
import org.isf.accounting.model.Bill;
import org.isf.accounting.model.BillItems;
import org.isf.accounting.service.AccountingBillIoOperationRepository;
import org.isf.accounting.service.AccountingBillItemsIoOperationRepository;
import org.isf.admission.TestAdmission;
import org.isf.admission.model.Admission;
import org.isf.admission.service.AdmissionIoOperationRepository;
import org.isf.admtype.TestAdmissionType;
import org.isf.admtype.model.AdmissionType;
import org.isf.admtype.service.AdmissionTypeIoOperationRepository;
import org.isf.disease.TestDisease;
import org.isf.disease.model.Disease;
import org.isf.disease.service.DiseaseIoOperationRepository;
import org.isf.distype.TestDiseaseType;
import org.isf.distype.model.DiseaseType;
import org.isf.distype.service.DiseaseTypeIoOperationRepository;
import org.isf.encounter.TestEncounter;
import org.isf.encounter.TestEncounterClass;
import org.isf.encounter.model.Encounter;
import org.isf.encounter.model.EncounterClass;
import org.isf.encounter.model.EncounterCreationSource;
import org.isf.encounter.model.EncounterRecordType;
import org.isf.encounter.model.EncounterStatus;
import org.isf.encounter.service.EncounterClassIoOperationRepository;
import org.isf.encounter.service.EncounterIoOperationRepository;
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
import org.isf.opd.TestOpd;
import org.isf.opd.model.Opd;
import org.isf.opd.service.OpdIoOperationRepository;
import org.isf.patient.TestPatient;
import org.isf.patient.model.Patient;
import org.isf.patient.service.PatientIoOperationRepository;
import org.isf.utils.exception.OHDataLockFailureException;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.ward.TestWard;
import org.isf.ward.model.Ward;
import org.isf.ward.service.WardIoOperationRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EncounterBrowserManagerTest extends OHCoreTestCase {

	private static TestPatient testPatient;
	private static TestEncounterClass testEncounterClass;
	private static TestEncounter testEncounter;

	@Autowired
	EncounterBrowserManager encounterBrowserManager;
	@Autowired
	EncounterIoOperationRepository encounterIoOperationRepository;
	@Autowired
	EncounterClassIoOperationRepository encounterClassIoOperationRepository;
	@Autowired
	PatientIoOperationRepository patientIoOperationRepository;
	@Autowired
	OpdIoOperationRepository opdIoOperationRepository;
	@Autowired
	AdmissionIoOperationRepository admissionIoOperationRepository;
	@Autowired
	AdmissionTypeIoOperationRepository admissionTypeIoOperationRepository;
	@Autowired
	DiseaseTypeIoOperationRepository diseaseTypeIoOperationRepository;
	@Autowired
	DiseaseIoOperationRepository diseaseIoOperationRepository;
	@Autowired
	WardIoOperationRepository wardIoOperationRepository;
	@Autowired
	LabIoOperationRepository labIoOperationRepository;
	@Autowired
	ExamIoOperationRepository examIoOperationRepository;
	@Autowired
	ExamTypeIoOperationRepository examTypeIoOperationRepository;
	@Autowired
	AccountingBillIoOperationRepository accountingBillIoOperationRepository;
	@Autowired
	AccountingBillItemsIoOperationRepository accountingBillItemsIoOperationRepository;

	private EncounterClass ambulatory;
	private EncounterClass inpatient;
	private Ward ward;
	private Disease disease;

	@BeforeAll
	static void setUpClass() {
		GeneralData.PATIENTPHOTOSTORAGE = "DB";
		testPatient = new TestPatient();
		testEncounterClass = new TestEncounterClass();
		testEncounter = new TestEncounter();
	}

	@BeforeEach
	void setUp() throws Exception {
		cleanH2InMemoryDb();
		ambulatory = encounterClassIoOperationRepository.saveAndFlush(testEncounterClass.setup("AMB", true, false, false));
		inpatient = encounterClassIoOperationRepository.saveAndFlush(testEncounterClass.setup("IMP", false, true, false));
		ward = wardIoOperationRepository.saveAndFlush(new TestWard().setup(false));
		DiseaseType diseaseType = diseaseTypeIoOperationRepository.saveAndFlush(new TestDiseaseType().setup(false));
		disease = diseaseIoOperationRepository.saveAndFlush(new TestDisease().setup(diseaseType, false));
	}

	/* openEncounter */

	@Test
	void openEncounter_shouldOpenItInProgressFromNow_whenNoStartDateIsGiven() throws Exception {
		// given:
		Patient patient = setupPatient();
		LocalDateTime before = LocalDateTime.now().minusSeconds(1);

		// when:
		Encounter opened = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));

		// then:
		assertThat(opened.getId()).isPositive();
		assertThat(opened.getStatus()).isEqualTo(EncounterStatus.IN_PROGRESS);
		assertThat(opened.getStartDate()).isAfter(before);
		assertThat(opened.getLastActivity()).isEqualTo(opened.getStartDate());
		assertThat(opened.getEndDate()).isNull();
		assertThat(opened.getCreationSource()).isEqualTo(EncounterCreationSource.MANUAL);
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).extracting(Encounter::getId).containsExactly(opened.getId());
	}

	@Test
	void openEncounter_shouldKeepTheGivenStartAndSource_whenInThePastAndAutomatic() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = new Encounter(patient, ambulatory);
		encounter.setStartDate(TestEncounter.START_DATE);
		encounter.setCreationSource(EncounterCreationSource.AUTOMATIC);
		encounter.setStatus(EncounterStatus.FINISHED);
		encounter.setEndDate(LocalDateTime.of(2026, 1, 6, 0, 0));

		// when:
		Encounter opened = encounterBrowserManager.openEncounter(encounter);

		// then:
		assertThat(opened.getStartDate()).isEqualTo(TestEncounter.START_DATE);
		assertThat(opened.getLastActivity()).isEqualTo(TestEncounter.START_DATE);
		assertThat(opened.getCreationSource()).isEqualTo(EncounterCreationSource.AUTOMATIC);
		assertThat(opened.getStatus()).isEqualTo(EncounterStatus.IN_PROGRESS);
		assertThat(opened.getEndDate()).isNull();
	}

	@Test
	void openEncounter_shouldFail_whenPatientOrClassIsMissing() {
		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(new Encounter(null, null)))
						.isInstanceOf(OHDataValidationException.class)
						.satisfies(e -> assertThat(((OHDataValidationException) e).getMessages()).hasSize(2));
	}

	@Test
	void openEncounter_shouldFail_whenPatientDoesNotExist() throws Exception {
		// given:
		Patient ghost = testPatient.setup(false);
		ghost.setCode(999999);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(new Encounter(ghost, ambulatory))).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void openEncounter_shouldFail_whenClassIsInactive() throws Exception {
		// given:
		Patient patient = setupPatient();
		ambulatory.setActive(0);
		encounterClassIoOperationRepository.saveAndFlush(ambulatory);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory))).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void openEncounter_shouldFail_whenStartIsInTheFuture() throws Exception {
		// given:
		Encounter encounter = new Encounter(setupPatient(), ambulatory);
		encounter.setStartDate(LocalDateTime.now().plusDays(1));

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(encounter)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void openEncounter_shouldFail_whenSourceIsMigration() throws Exception {
		// given:
		Encounter encounter = new Encounter(setupPatient(), ambulatory);
		encounter.setCreationSource(EncounterCreationSource.MIGRATION);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(encounter)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void openEncounter_shouldFail_whenTheClassLimitIsReached() throws Exception {
		// given:
		Patient patient = setupPatient();
		encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory))).isInstanceOf(OHDataValidationException.class);
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).hasSize(1);
	}

	@Test
	void openEncounter_shouldCountEachClassApart_whenAnotherClassIsOpen() throws Exception {
		// given:
		Patient patient = setupPatient();
		encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));

		// when:
		encounterBrowserManager.openEncounter(new Encounter(patient, inpatient));

		// then:
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).hasSize(2);
	}

	@Test
	void openEncounter_shouldIgnoreFinishedEncounters_whenCountingTheLimit() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter finished = testEncounter.setup(patient, ambulatory, false);
		finished.setStatus(EncounterStatus.FINISHED);
		encounterIoOperationRepository.saveAndFlush(finished);

		// when:
		encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));

		// then:
		assertThat(encounterBrowserManager.getEncounters(patient.getCode())).hasSize(2);
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).hasSize(1);
	}

	@Test
	void openEncounter_shouldNotLimit_whenMaxOpenIsZero() throws Exception {
		// given:
		Patient patient = setupPatient();
		ambulatory.setMaxOpen(EncounterClass.UNLIMITED_OPEN);
		encounterClassIoOperationRepository.saveAndFlush(ambulatory);

		// when:
		for (int i = 0; i < 3; i++) {
			encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		}

		// then:
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).hasSize(3);
	}

	@Test
	void getEncounters_shouldListTheMostRecentFirst_whenSeveral() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter older = testEncounter.setup(patient, ambulatory, false);
		older.setStatus(EncounterStatus.FINISHED);
		encounterIoOperationRepository.saveAndFlush(older);
		Encounter newer = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));

		// when:
		List<Encounter> encounters = encounterBrowserManager.getEncounters(patient.getCode());

		// then:
		assertThat(encounters).extracting(Encounter::getId).containsExactly(newer.getId(), older.getId());
		assertThat(encounterBrowserManager.getEncounter(older.getId())).isNotNull();
		assertThat(encounterBrowserManager.getEncounter(-1)).isNull();
	}

	/* attach and detach */

	@Test
	void attach_shouldSetTheEncounterOnTheRecord_whenAnOpdOfThePatient() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int opdId = setupOpd(patient);

		// when:
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId);

		// then:
		entityManager.clear();
		assertThat(opdIoOperationRepository.findById(opdId).orElseThrow().getEncounterId()).isEqualTo(encounter.getId());
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.OPD)).containsExactly(opdId);
	}

	@Test
	void attach_shouldChangeNothing_whenTheRecordAlreadyBelongsToTheEncounter() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int opdId = setupOpd(patient);
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId);

		// when:
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId);

		// then:
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.OPD)).containsExactly(opdId);
	}

	@Test
	void attach_shouldFail_whenTheRecordBelongsToAnotherPatient() throws Exception {
		// given:
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));
		int opdId = setupOpd(setupPatient());

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId)).isInstanceOf(OHDataValidationException.class);
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.OPD)).isEmpty();
	}

	@Test
	void attach_shouldFail_whenTheClassDoesNotAcceptTheRecord() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, inpatient));
		int opdId = setupOpd(patient);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldFail_whenTheEncounterAlreadyHoldsAnOpd() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, setupOpd(patient));
		int secondOpdId = setupOpd(patient);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, secondOpdId))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldFail_whenAnAdmissionJoinsAnEncounterHoldingAnOpd() throws Exception {
		// given:
		Patient patient = setupPatient();
		ambulatory.setAllowAdmission(true);
		encounterClassIoOperationRepository.saveAndFlush(ambulatory);
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, setupOpd(patient));
		int admissionId = setupAdmission(patient);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.ADMISSION, admissionId))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldAcceptAnAdmission_whenTheClassAllowsIt() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, inpatient));
		int admissionId = setupAdmission(patient);

		// when:
		encounterBrowserManager.attach(encounter, EncounterRecordType.ADMISSION, admissionId);

		// then:
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.ADMISSION)).containsExactly(admissionId);
	}

	@Test
	void attach_shouldAcceptSeveralServices_whenOfThePatient() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int firstLab = setupLaboratory(patient);
		int secondLab = setupLaboratory(patient);

		// when:
		encounterBrowserManager.attach(encounter, EncounterRecordType.LABORATORY, firstLab);
		encounterBrowserManager.attach(encounter, EncounterRecordType.LABORATORY, secondLab);

		// then:
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.LABORATORY)).containsExactly(firstLab, secondLab);
	}

	@Test
	void attach_shouldFail_whenTheRecordBelongsToAnotherEncounter() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter first = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		Encounter second = encounterBrowserManager.openEncounter(new Encounter(patient, inpatient));
		int labId = setupLaboratory(patient);
		encounterBrowserManager.attach(first, EncounterRecordType.LABORATORY, labId);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(second, EncounterRecordType.LABORATORY, labId))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldFail_whenTheRecordHasNoPatient() throws Exception {
		// given:
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));
		int billItemId = setupBillItem(null);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.BILL_ITEM, billItemId))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldAcceptAChargeLine_whenItsBillIsOfThePatient() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int billItemId = setupBillItem(patient);

		// when:
		encounterBrowserManager.attach(encounter, EncounterRecordType.BILL_ITEM, billItemId);

		// then:
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.BILL_ITEM)).containsExactly(billItemId);
	}

	@Test
	void attach_shouldFail_whenTheRecordDoesNotExist() throws Exception {
		// given:
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(encounter, EncounterRecordType.THERAPY, 424242))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldFail_whenTheEncounterIsCancelledOrMissing() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter cancelled = testEncounter.setup(patient, ambulatory, false);
		cancelled.setStatus(EncounterStatus.CANCELLED);
		cancelled.setCancelReason("opened in error");
		encounterIoOperationRepository.saveAndFlush(cancelled);
		int labId = setupLaboratory(patient);
		Encounter missing = new Encounter(patient, ambulatory);
		missing.setId(424242);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.attach(cancelled, EncounterRecordType.LABORATORY, labId))
						.isInstanceOf(OHDataValidationException.class);
		assertThatThrownBy(() -> encounterBrowserManager.attach(missing, EncounterRecordType.LABORATORY, labId))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void attach_shouldAccept_whenTheEncounterIsFinished() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter finished = testEncounter.setup(patient, ambulatory, false);
		finished.setStatus(EncounterStatus.FINISHED);
		encounterIoOperationRepository.saveAndFlush(finished);
		int labId = setupLaboratory(patient);

		// when:
		encounterBrowserManager.attach(finished, EncounterRecordType.LABORATORY, labId);

		// then:
		assertThat(encounterBrowserManager.getRecords(finished, EncounterRecordType.LABORATORY)).containsExactly(labId);
	}

	@Test
	void detach_shouldLeaveTheRecordStandalone_whenItBelongsToTheEncounter() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int opdId = setupOpd(patient);
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId);

		// when:
		encounterBrowserManager.detach(encounter, EncounterRecordType.OPD, opdId);

		// then:
		entityManager.clear();
		assertThat(opdIoOperationRepository.findById(opdId).orElseThrow().getEncounterId()).isNull();
		assertThat(encounterBrowserManager.getRecords(encounter, EncounterRecordType.OPD)).isEmpty();
	}

	@Test
	void detach_shouldFail_whenTheRecordDoesNotBelongToTheEncounter() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int opdId = setupOpd(patient);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.detach(encounter, EncounterRecordType.OPD, opdId)).isInstanceOf(OHDataValidationException.class);
		assertThatThrownBy(() -> encounterBrowserManager.detach(encounter, EncounterRecordType.OPD, 424242)).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void updateOfTheRecord_shouldNotDetachIt_whenTheRecordIsSavedAgain() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int opdId = setupOpd(patient);
		encounterBrowserManager.attach(encounter, EncounterRecordType.OPD, opdId);
		entityManager.clear();

		// when: the OPD is saved again from a copy that does not carry the encounter, as the API does
		Opd opd = opdIoOperationRepository.findById(opdId).orElseThrow();
		entityManager.detach(opd);
		Opd copy = new Opd(opd.getProgYear(), opd.getSex(), opd.getAge(), opd.getDisease());
		copy.setCode(opd.getCode());
		copy.setDate(opd.getDate());
		copy.setPatient(opd.getPatient());
		copy.setWard(opd.getWard());
		copy.setNewPatient(opd.getNewPatient());
		copy.setUserID(opd.getUserID());
		copy.setNote("edited");
		copy.setLock(opd.getLock());
		opdIoOperationRepository.saveAndFlush(copy);

		// then:
		entityManager.clear();
		assertThat(opdIoOperationRepository.findById(opdId).orElseThrow().getEncounterId()).isEqualTo(encounter.getId());
	}

	/* cancelEncounter */

	@Test
	void cancelEncounter_shouldCancelIt_whenItHoldsNoRecordInForce() throws Exception {
		// given: a laboratory attached then deactivated, no longer in force
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		int labId = setupLaboratory(patient);
		encounterBrowserManager.attach(encounter, EncounterRecordType.LABORATORY, labId);
		Laboratory laboratory = labIoOperationRepository.findById(labId).orElseThrow();
		laboratory.setActive(0);
		labIoOperationRepository.saveAndFlush(laboratory);

		// when:
		Encounter cancelled = encounterBrowserManager.cancelEncounter(encounter, "  opened in error ");

		// then:
		assertThat(cancelled.getStatus()).isEqualTo(EncounterStatus.CANCELLED);
		assertThat(cancelled.getCancelReason()).isEqualTo("opened in error");
		assertThat(encounterBrowserManager.getOpenEncounters(patient.getCode())).isEmpty();
		assertThat(encounterIoOperationRepository.findById(encounter.getId())).isPresent();
	}

	@Test
	void cancelEncounter_shouldFail_whenItHoldsARecordInForce() throws Exception {
		// given:
		Patient patient = setupPatient();
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(patient, ambulatory));
		encounterBrowserManager.attach(encounter, EncounterRecordType.LABORATORY, setupLaboratory(patient));

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(encounter, "opened in error")).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void cancelEncounter_shouldFail_whenTheReasonIsMissingOrTooLong() throws Exception {
		// given:
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(encounter, null)).isInstanceOf(OHDataValidationException.class);
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(encounter, " ")).isInstanceOf(OHDataValidationException.class);
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(encounter, "x".repeat(Encounter.CANCEL_REASON_LENGTH + 1)))
						.isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void cancelEncounter_shouldFail_whenAlreadyCancelled() throws Exception {
		// given:
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));
		Encounter cancelled = encounterBrowserManager.cancelEncounter(encounter, "opened in error");

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(cancelled, "again")).isInstanceOf(OHDataValidationException.class);
	}

	@Test
	void cancelEncounter_shouldFail_whenTheEncounterChangedSinceItWasRead() throws Exception {
		// given: a copy read before another change of the encounter
		Encounter encounter = encounterBrowserManager.openEncounter(new Encounter(setupPatient(), ambulatory));
		int readLock = encounter.getLock();
		encounterBrowserManager.cancelEncounter(encounter, "opened in error");
		entityManager.flush();
		entityManager.clear();
		Encounter stale = encounterIoOperationRepository.findById(encounter.getId()).orElseThrow();
		stale.setLock(readLock);
		entityManager.detach(stale);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(stale, "opened in error")).isInstanceOf(OHDataLockFailureException.class);
	}

	@Test
	void cancelEncounter_shouldFail_whenTheEncounterDoesNotExist() throws Exception {
		// given:
		Encounter missing = new Encounter(setupPatient(), ambulatory);
		missing.setId(-1);

		// then:
		assertThatThrownBy(() -> encounterBrowserManager.cancelEncounter(missing, "opened in error")).isInstanceOf(OHDataValidationException.class);
	}

	private Patient setupPatient() throws Exception {
		return patientIoOperationRepository.saveAndFlush(testPatient.setup(false));
	}

	private int setupOpd(Patient patient) throws Exception {
		Opd opd = new TestOpd().setup(patient, disease, ward, null, false);
		return opdIoOperationRepository.saveAndFlush(opd).getCode();
	}

	private int setupAdmission(Patient patient) throws Exception {
		AdmissionType admissionType = admissionTypeIoOperationRepository.saveAndFlush(new TestAdmissionType().setup(false));
		Admission admission = new TestAdmission().setup(ward, patient, admissionType, null, null, null, null, null, null, null, null, null, false);
		return admissionIoOperationRepository.saveAndFlush(admission).getId();
	}

	private int setupLaboratory(Patient patient) throws Exception {
		ExamType examType = examTypeIoOperationRepository.findById("Z").orElse(null);
		if (examType == null) {
			examType = examTypeIoOperationRepository.saveAndFlush(new TestExamType().setup(false));
		}
		Exam exam = examIoOperationRepository.findAll().stream().findFirst().orElse(null);
		if (exam == null) {
			exam = examIoOperationRepository.saveAndFlush(new TestExam().setup(examType, 1, false));
		}
		Laboratory laboratory = new TestLaboratory().setup(exam, patient, false);
		return labIoOperationRepository.saveAndFlush(laboratory).getCode();
	}

	private int setupBillItem(Patient patient) throws Exception {
		Bill bill = accountingBillIoOperationRepository.saveAndFlush(new TestBill().setup(null, patient, null, false));
		BillItems billItem = new TestBillItems().setup(bill, false);
		return accountingBillItemsIoOperationRepository.saveAndFlush(billItem).getId();
	}

}
