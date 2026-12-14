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
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.isf.admission.model.Admission;
import org.isf.admission.service.AdmissionIoOperations;
import org.isf.admission.service.AdmissionNotesProvider;
import org.isf.anamnesis.model.PatientHistory;
import org.isf.anamnesis.service.PatientHistoryIoOperations;
import org.isf.anamnesis.service.PatientHistoryNotesProvider;
import org.isf.examination.model.PatientExamination;
import org.isf.examination.service.ExaminationNotesProvider;
import org.isf.examination.service.ExaminationOperations;
import org.isf.lab.model.Laboratory;
import org.isf.lab.service.LabIoOperations;
import org.isf.lab.service.LabNotesProvider;
import org.isf.opd.model.Opd;
import org.isf.opd.service.OpdIoOperations;
import org.isf.opd.service.OpdNotesProvider;
import org.isf.operation.model.OperationRow;
import org.isf.operation.service.OperationRowIoOperations;
import org.isf.operation.service.OperationRowNotesProvider;
import org.isf.patadminissue.model.PatientAdminIssue;
import org.isf.patadminissue.service.PatientAdminIssueIoOperations;
import org.isf.patadminissue.service.PatientAdminIssueNotesProvider;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientNote;
import org.isf.patient.model.PatientNote.Field;
import org.isf.patient.model.PatientNote.Source;
import org.isf.therapy.model.TherapyRow;
import org.isf.therapy.service.TherapyIoOperations;
import org.isf.therapy.service.TherapyNotesProvider;
import org.isf.visits.model.Visit;
import org.isf.visits.service.VisitNotesProvider;
import org.isf.visits.service.VisitsIoOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PatientNotesProvidersTest {

	private static final int CODE = 5;
	private static final LocalDateTime DATE = LocalDateTime.of(2024, 1, 2, 10, 0);

	private Patient patient;

	@BeforeEach
	void setUp() {
		patient = new Patient();
		patient.setCode(CODE);
	}

	@Test
	void admissionNotes_shouldListTheNonEmptyNotes() throws Exception {
		AdmissionIoOperations io = mock(AdmissionIoOperations.class);
		List<Admission> admissions = List.of(admission(1, "Admission note"), admission(2, " "));
		when(io.getAdmissions(patient)).thenReturn(admissions);

		assertThat(new AdmissionNotesProvider(io).getNotes(patient)).containsExactly(new PatientNote(Source.ADMISSION, 1, DATE, "Admission note"));
	}

	@Test
	void opdNotes_shouldListTheNoteAndThePrescription() throws Exception {
		OpdIoOperations io = mock(OpdIoOperations.class);
		List<Opd> opds = List.of(opd(3, "Opd note", "Opd prescription"), opd(4, null, ""));
		when(io.getOpdList(CODE)).thenReturn(opds);

		assertThat(new OpdNotesProvider(io).getNotes(patient)).extracting(PatientNote::source, PatientNote::recordId, PatientNote::text)
			.containsExactly(tuple(Source.OPD, 3, "Opd note"), tuple(Source.OPD_PRESCRIPTION, 3, "Opd prescription"));
	}

	@Test
	void labNotes_shouldListTheNonEmptyNotes() throws Exception {
		LabIoOperations io = mock(LabIoOperations.class);
		Laboratory laboratory = mock(Laboratory.class);
		when(laboratory.getCode()).thenReturn(6);
		when(laboratory.getLabDate()).thenReturn(DATE);
		when(laboratory.getNote()).thenReturn("Lab note");
		when(io.getLaboratory(patient)).thenReturn(List.of(laboratory, mock(Laboratory.class)));

		assertThat(new LabNotesProvider(io).getNotes(patient)).containsExactly(new PatientNote(Source.LABORATORY, 6, DATE, "Lab note"));
	}

	@Test
	void therapyNotes_shouldListTheNonEmptyNotes() throws Exception {
		TherapyIoOperations io = mock(TherapyIoOperations.class);
		TherapyRow therapy = mock(TherapyRow.class);
		when(therapy.getTherapyID()).thenReturn(7);
		when(therapy.getStartDate()).thenReturn(DATE);
		when(therapy.getNote()).thenReturn("Therapy note");
		when(io.getTherapyRows(CODE)).thenReturn(List.of(therapy, mock(TherapyRow.class)));

		assertThat(new TherapyNotesProvider(io).getNotes(patient)).containsExactly(new PatientNote(Source.THERAPY, 7, DATE, "Therapy note"));
	}

	@Test
	void visitNotes_shouldListTheNonEmptyNotes() throws Exception {
		VisitsIoOperations io = mock(VisitsIoOperations.class);
		Visit visit = mock(Visit.class);
		when(visit.getVisitID()).thenReturn(8);
		when(visit.getDate()).thenReturn(DATE);
		when(visit.getNote()).thenReturn("Visit note");
		when(io.getVisits(CODE)).thenReturn(List.of(visit, mock(Visit.class)));

		assertThat(new VisitNotesProvider(io).getNotes(patient)).containsExactly(new PatientNote(Source.VISIT, 8, DATE, "Visit note"));
	}

	@Test
	void examinationNotes_shouldListTheNonEmptyNotes() throws Exception {
		ExaminationOperations io = mock(ExaminationOperations.class);
		PatientExamination examination = mock(PatientExamination.class);
		when(examination.getPex_ID()).thenReturn(9);
		when(examination.getPex_date()).thenReturn(DATE);
		when(examination.getPex_note()).thenReturn("Examination note");
		when(io.getByPatID(CODE)).thenReturn(List.of(examination, mock(PatientExamination.class)));

		assertThat(new ExaminationNotesProvider(io).getNotes(patient)).containsExactly(new PatientNote(Source.EXAMINATION, 9, DATE, "Examination note"));
	}

	@Test
	void anamnesisNotes_shouldListTheNonEmptyNotesWithTheirField() throws Exception {
		PatientHistoryIoOperations io = mock(PatientHistoryIoOperations.class);
		PatientHistory history = new PatientHistory();
		history.setId(10);
		history.setFamilyNote("Family note");
		history.setPatClosedNote("Closed note");
		history.setPatOpenNote(" ");
		history.setPatSurgery("Surgery");
		history.setPatAllergy("Allergy");
		history.setPatTherapy("Therapy");
		history.setPatMedicine("Medicine");
		history.setPatNote("Patient history note");
		history.setPhyNutritionAbnormal("Nutrition");
		history.setPhyBowelAbnormal("Bowel");
		history.setPhyDiuresisAbnormal("Diuresis");
		history.setPhyPeriodAbnormal("Period");
		history.setPhyHrtAbnormal("Hrt");
		when(io.getByPatientId(CODE)).thenReturn(history);

		assertThat(new PatientHistoryNotesProvider(io).getNotes(patient))
			.extracting(PatientNote::source, PatientNote::recordId, PatientNote::field, PatientNote::text)
			.containsExactly(tuple(Source.ANAMNESIS, 10, Field.FAMILY_NOTE, "Family note"), tuple(Source.ANAMNESIS, 10, Field.PAT_CLOSED_NOTE, "Closed note"),
				tuple(Source.ANAMNESIS, 10, Field.PAT_SURGERY, "Surgery"), tuple(Source.ANAMNESIS, 10, Field.PAT_ALLERGY, "Allergy"),
				tuple(Source.ANAMNESIS, 10, Field.PAT_THERAPY, "Therapy"), tuple(Source.ANAMNESIS, 10, Field.PAT_MEDICINE, "Medicine"),
				tuple(Source.ANAMNESIS, 10, Field.PAT_NOTE, "Patient history note"), tuple(Source.ANAMNESIS, 10, Field.PHY_NUTRITION_ABNORMAL, "Nutrition"),
				tuple(Source.ANAMNESIS, 10, Field.PHY_BOWEL_ABNORMAL, "Bowel"), tuple(Source.ANAMNESIS, 10, Field.PHY_DIURESIS_ABNORMAL, "Diuresis"),
				tuple(Source.ANAMNESIS, 10, Field.PHY_PERIOD_ABNORMAL, "Period"), tuple(Source.ANAMNESIS, 10, Field.PHY_HRT_ABNORMAL, "Hrt"));
	}

	@Test
	void anamnesisNotes_shouldBeEmpty_whenThereIsNoHistory() throws Exception {
		assertThat(new PatientHistoryNotesProvider(mock(PatientHistoryIoOperations.class)).getNotes(patient)).isEmpty();
	}

	@Test
	void operationNotes_shouldListTheRemarksOfAdmissionsAndOpds() throws Exception {
		AdmissionIoOperations admissionIo = mock(AdmissionIoOperations.class);
		OpdIoOperations opdIo = mock(OpdIoOperations.class);
		OperationRowIoOperations io = mock(OperationRowIoOperations.class);
		Admission admission = admission(1, null);
		Opd opd = opd(3, null, null);
		when(admissionIo.getAdmissions(patient)).thenReturn(List.of(admission));
		when(opdIo.getOpdList(CODE)).thenReturn(List.of(opd));
		List<OperationRow> admissionOperations = List.of(operation(11, "Admission operation"), operation(12, null));
		List<OperationRow> opdOperations = List.of(operation(13, "Opd operation"));
		when(io.getOperationRowByAdmission(admission)).thenReturn(admissionOperations);
		when(io.getOperationRowByOpd(opd)).thenReturn(opdOperations);

		assertThat(new OperationRowNotesProvider(io, admissionIo, opdIo).getNotes(patient))
			.extracting(PatientNote::source, PatientNote::recordId, PatientNote::text)
			.containsExactly(tuple(Source.OPERATION, 11, "Admission operation"), tuple(Source.OPERATION, 13, "Opd operation"));
	}

	@Test
	void administrativeIssueNotes_shouldListTheReasons() throws Exception {
		PatientAdminIssueIoOperations io = mock(PatientAdminIssueIoOperations.class);
		PatientAdminIssue issue = mock(PatientAdminIssue.class);
		when(issue.getId()).thenReturn(14);
		when(issue.getFromDate()).thenReturn(DATE);
		when(issue.getReason()).thenReturn("Identity document to verify");
		when(io.getIssues(CODE)).thenReturn(List.of(issue));

		assertThat(new PatientAdminIssueNotesProvider(io).getNotes(patient))
			.containsExactly(new PatientNote(Source.ADMINISTRATIVE_ISSUE, 14, DATE, "Identity document to verify"));
	}

	private static Admission admission(int id, String note) {
		Admission admission = mock(Admission.class);
		when(admission.getId()).thenReturn(id);
		when(admission.getAdmDate()).thenReturn(DATE);
		when(admission.getNote()).thenReturn(note);
		return admission;
	}

	private static Opd opd(int code, String note, String prescription) {
		Opd opd = mock(Opd.class);
		when(opd.getCode()).thenReturn(code);
		when(opd.getDate()).thenReturn(DATE);
		when(opd.getNote()).thenReturn(note);
		when(opd.getPrescription()).thenReturn(prescription);
		return opd;
	}

	private static OperationRow operation(int id, String remarks) {
		OperationRow operation = mock(OperationRow.class);
		when(operation.getId()).thenReturn(id);
		when(operation.getOpDate()).thenReturn(DATE);
		when(operation.getRemarks()).thenReturn(remarks);
		return operation;
	}
}
