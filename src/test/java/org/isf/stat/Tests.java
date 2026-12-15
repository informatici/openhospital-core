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
package org.isf.stat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.isf.OHCoreTestCase;
import org.isf.generaldata.GeneralData;
import org.isf.hospital.manager.HospitalBrowsingManager;
import org.isf.hospital.model.Hospital;
import org.isf.stat.dto.JasperReportResultDto;
import org.isf.stat.dto.ReportInputValuesDto;
import org.isf.stat.dto.ReportLauncherDto;
import org.isf.stat.manager.JasperReportsManager;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.ward.manager.WardBrowserManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.mockito.stubbing.Answer;

import net.sf.jasperreports.engine.JRBand;
import net.sf.jasperreports.engine.JRExpression;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;

class Tests extends OHCoreTestCase {

	private static final String RPT_STAT = "rpt_stat";
	private static final String RPT_EXTRA = "rpt_extra";
	private static final String RPT_BASE = "rpt_base";

	private static TestJasperReportResultDto testJasperReportResultDto;

	@Mock
	HospitalBrowsingManager hospitalBrowsingManager;
	@Mock
	DataSource dataSource;
	@Mock
	Hospital hospital;
	@Mock
	JasperReport jasperReport;
	@Mock
	JasperPrint jasperPrint;
	@Mock
	Connection connection;
	@Mock
	WardBrowserManager wardBrowserManager;

	private AutoCloseable closeable;

	@BeforeAll
	static void setUpClass() {
		testJasperReportResultDto = new TestJasperReportResultDto();
	}

	@BeforeEach
	void setUp() {
		closeable = MockitoAnnotations.openMocks(this);
	}

	@AfterEach
	void closeService() throws Exception {
		closeable.close();
	}

	@Test
	void testSetGet() throws Exception {
		JasperReportResultDto jasperReportResultDto = testJasperReportResultDto.setup(true);
		assertThat(jasperReportResultDto).isNotNull();
		testJasperReportResultDto.check(jasperReportResultDto);

		jasperReportResultDto = testJasperReportResultDto.setup(false);
		testJasperReportResultDto.check(jasperReportResultDto);
	}

	@Test
	void testGetExamsListPdf() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path baseFolder = Path.of(RPT_BASE);
		assumeFalse(Files.exists(baseFolder));
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			Files.createDirectories(baseFolder);
			Files.writeString(baseFolder.resolve("examslist.properties"), "jTitle=Exams list\n");

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			when(dataSource.getConnection()).thenReturn(connection);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
							.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
							.thenAnswer((Answer<Void>) invocation -> null);

			JasperReportResultDto jasperReportResultDto = jasperReportsManager.getExamsListPdf();
			assertThat(jasperReportResultDto).isNotNull();
			assertThat(jasperReportResultDto.getFilename()).containsAnyOf("rpt_base/PDF/examslist.pdf", "rpt_base\\PDF\\examslist.pdf");
			assertThat(jasperReportResultDto.getJasperFile()).containsAnyOf("rpt_base/examslist.jasper", "rpt_base\\examslist.jasper");
			assertThat(captor.getValue()).containsKey(JRParameter.REPORT_LOCALE);
			assertThat(captor.getValue()).containsKey(JRParameter.REPORT_RESOURCE_BUNDLE);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(baseFolder);
		}
	}

	@Test
	void testGetExamsListPdfUsesRequestedLanguage() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path baseFolder = Path.of(RPT_BASE);
		Path italianFolder = baseFolder.resolve("it");
		Path italianBundle = italianFolder.resolve("examslist.properties");
		boolean italianFolderExisted = Files.isDirectory(italianFolder);
		byte[] previousItalianBundle = Files.exists(italianBundle) ? Files.readAllBytes(italianBundle) : null;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			// the server is configured in English, but the caller asks for another language
			GeneralData.LANGUAGE = "en";
			Files.createDirectories(italianFolder);
			Files.writeString(italianBundle, "jTitle=Elenco esami\n");

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			when(dataSource.getConnection()).thenReturn(connection);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
							.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
							.thenAnswer((Answer<Void>) invocation -> null);

			JasperReportResultDto jasperReportResultDto = jasperReportsManager.getExamsListPdf("it");
			assertThat(jasperReportResultDto).isNotNull();
			assertThat(captor.getValue()).containsEntry(JRParameter.REPORT_LOCALE, Locale.forLanguageTag("it"));
			assertThat(captor.getValue().get(JRParameter.REPORT_RESOURCE_BUNDLE)).isInstanceOf(java.util.ResourceBundle.class);
			assertThat(((java.util.ResourceBundle) captor.getValue().get(JRParameter.REPORT_RESOURCE_BUNDLE)).getString("jTitle"))
					.isEqualTo("Elenco esami");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			Files.deleteIfExists(italianBundle);
			if (!italianFolderExisted) {
				Files.deleteIfExists(italianFolder);
			}
			if (previousItalianBundle != null) {
				Files.write(italianBundle, previousItalianBundle);
			}
		}
	}

	@Test
	void testGetExamsListPdfFallsBackToConfiguredLanguage() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path baseFolder = Path.of(RPT_BASE);
		Path defaultBundle = baseFolder.resolve("examslist.properties");
		byte[] previousDefaultBundle = Files.exists(defaultBundle) ? Files.readAllBytes(defaultBundle) : null;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			Files.createDirectories(baseFolder);
			Files.writeString(defaultBundle, "jTitle=Exams list\n");

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			when(dataSource.getConnection()).thenReturn(connection);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
							.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
							.thenAnswer((Answer<Void>) invocation -> null);

			jasperReportsManager.getExamsListPdf(null);
			assertThat(captor.getValue()).containsEntry(JRParameter.REPORT_LOCALE, Locale.forLanguageTag("en"));
			assertThat(((java.util.ResourceBundle) captor.getValue().get(JRParameter.REPORT_RESOURCE_BUNDLE)).getString("jTitle"))
					.isEqualTo("Exams list");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			Files.deleteIfExists(defaultBundle);
			if (previousDefaultBundle != null) {
				Files.write(defaultBundle, previousDefaultBundle);
			}
		}
	}

	@Test
	void testGetDiseasesListPdf() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			when(dataSource.getConnection()).thenReturn(connection);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
							.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
							.thenAnswer((Answer<Void>) invocation -> null);

			JasperReportResultDto jasperReportResultDto = jasperReportsManager.getDiseasesListPdf();
			assertThat(jasperReportResultDto).isNotNull();
			assertThat(jasperReportResultDto.getFilename()).containsAnyOf("rpt_base/PDF/diseaseslist.pdf", "rpt_base\\PDF\\diseaseslist.pdf");
			assertThat(jasperReportResultDto.getJasperFile()).containsAnyOf("rpt_base/diseaseslist.jasper", "rpt_base\\diseaseslist.jasper");
			assertThat(captor.getValue()).containsKey(JRParameter.REPORT_LOCALE);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
		}
	}

	@Test
	void testGetOperationsListPdf() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			when(dataSource.getConnection()).thenReturn(connection);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
							.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
							.thenAnswer((Answer<Void>) invocation -> null);

			JasperReportResultDto jasperReportResultDto = jasperReportsManager.getOperationsListPdf();
			assertThat(jasperReportResultDto).isNotNull();
			assertThat(jasperReportResultDto.getFilename()).containsAnyOf("rpt_base/PDF/operationslist.pdf", "rpt_base\\PDF\\operationslist.pdf");
			assertThat(jasperReportResultDto.getJasperFile()).containsAnyOf("rpt_base/operationslist.jasper", "rpt_base\\operationslist.jasper");
			assertThat(captor.getValue()).containsKey(JRParameter.REPORT_LOCALE);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
		}
	}

	@Test
	void testGetReportsList() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "en";

			// rpt_stat report with a localized title and two prompt parameters
			Files.createDirectories(statFolder.resolve("en"));
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("en").resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");

			// rpt_extra report whose title comes from the default (non-localized) properties
			Files.createDirectories(extraFolder);
			Files.createFile(extraFolder.resolve("Custom_Report.jasper"));
			Files.writeString(extraFolder.resolve("Custom_Report.properties"), "jTitle=Custom report\n");

			// a report without any title must be skipped
			Files.createFile(statFolder.resolve("NoTitle.jasper"));

			JRParameter systemParameter = mock(JRParameter.class);
			when(systemParameter.isSystemDefined()).thenReturn(true);
			JRParameter monthParameter = mock(JRParameter.class);
			when(monthParameter.isSystemDefined()).thenReturn(false);
			when(monthParameter.isForPrompting()).thenReturn(true);
			when(monthParameter.getName()).thenReturn("month");
			JRParameter yearParameter = mock(JRParameter.class);
			when(yearParameter.isSystemDefined()).thenReturn(false);
			when(yearParameter.isForPrompting()).thenReturn(true);
			when(yearParameter.getName()).thenReturn("year");
			JRParameter logoParameter = mock(JRParameter.class);
			when(logoParameter.isSystemDefined()).thenReturn(false);
			when(logoParameter.isForPrompting()).thenReturn(true);
			when(logoParameter.getName()).thenReturn("PATHLOGO");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] { systemParameter, monthParameter, yearParameter, logoParameter });
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports = jasperReportsManager.getReportsList();

			// NoTitle.jasper is skipped, the remaining reports are sorted by title
			assertThat(reports).hasSize(2);
			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("Custom report", "Patients by age and sex");

			ReportLauncherDto statReport = reports.stream().filter(r -> "POI_ByAgeBySex".equals(r.getFileName())).findFirst().orElseThrow();
			assertThat(statReport.getFolder()).isEqualTo(RPT_STAT);
			assertThat(statReport.getTitle()).isEqualTo("Patients by age and sex");
			// the system-defined parameter is excluded, only the prompt parameters remain
			assertThat(statReport.getUserInputParameters()).containsExactly("month", "year");

			ReportLauncherDto extraReport = reports.stream().filter(r -> "Custom_Report".equals(r.getFileName())).findFirst().orElseThrow();
			assertThat(extraReport.getFolder()).isEqualTo(RPT_EXTRA);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGetReportsListWithCountrySpecificLanguage() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			// the languages shipped with a country (am_ET, sv_SE, zh_CN) name their folder exactly as configured
			GeneralData.LANGUAGE = "am_ET";

			Files.createDirectories(statFolder.resolve("am_ET"));
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");
			Files.writeString(statFolder.resolve("am_ET").resolve("POI_ByAgeBySex.properties"), "jTitle=localized title\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports = jasperReportsManager.getReportsList();

			// the localized title wins over the one sitting next to the report
			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("localized title");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
		}
	}

	@Test
	void testGetReportsListUsesRequestedLanguage() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			// the server is configured in English, but the caller asks for the Italian titles
			GeneralData.LANGUAGE = "en";

			Files.createDirectories(statFolder.resolve("it"));
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");
			Files.writeString(statFolder.resolve("it").resolve("POI_ByAgeBySex.properties"), "jTitle=Pazienti per età e sesso\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports = jasperReportsManager.getReportsList("it");

			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("Pazienti per età e sesso");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
		}
	}

	@Test
	void testGetReportsListResolvesLanguageOnlyToCountryFolder() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			// the UI sends only the language, but the report folder carries the country (e.g. am_ET)
			GeneralData.LANGUAGE = "en";

			Files.createDirectories(statFolder.resolve("am_ET"));
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");
			Files.writeString(statFolder.resolve("am_ET").resolve("POI_ByAgeBySex.properties"), "jTitle=localized title\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			assertThat(jasperReportsManager.getReportsList("am"))
				.extracting(ReportLauncherDto::getTitle).containsExactly("localized title");
			assertThat(jasperReportsManager.getReportsList("am-ET"))
				.extracting(ReportLauncherDto::getTitle).containsExactly("localized title");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
		}
	}

	@Test
	void testGetReportsListWithReportInSubfolder() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "it";

			// the bundles of a report in a subfolder sit next to it, not in the top-level folder
			Path customFolder = extraFolder.resolve("custom");
			Files.createDirectories(customFolder.resolve("it"));
			Files.createFile(customFolder.resolve("Localized_Report.jasper"));
			Files.writeString(customFolder.resolve("it").resolve("Localized_Report.properties"), "jTitle=Report localizzato\n");
			Files.createFile(customFolder.resolve("Default_Report.jasper"));
			Files.writeString(customFolder.resolve("Default_Report.properties"), "jTitle=Default report\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports = jasperReportsManager.getReportsList();

			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("Default report", "Report localizzato");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGetReportsListWithBrokenBundle() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "en";

			Files.createDirectories(statFolder);
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");
			// the backslash before "users" reads as a malformed unicode escape, and loading the bundle fails with an unchecked exception
			Files.createFile(statFolder.resolve("Broken_Report.jasper"));
			Files.writeString(statFolder.resolve("Broken_Report.properties"), "jTitle=Reports in C:\\users\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports = jasperReportsManager.getReportsList();

			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("Patients by age and sex");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
		}
	}

	@Test
	void testGetReportsListWhenFolderTraversalFails() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "en";

			Files.createDirectories(statFolder);
			Files.createFile(statFolder.resolve("POI_ByAgeBySex.jasper"));
			Files.writeString(statFolder.resolve("POI_ByAgeBySex.properties"), "jTitle=Patients by age and sex\n");
			Files.createDirectories(extraFolder);
			Files.createFile(extraFolder.resolve("Custom_Report.jasper"));
			Files.writeString(extraFolder.resolve("Custom_Report.properties"), "jTitle=Custom report\n");

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			List<ReportLauncherDto> reports;
			try (MockedStatic<Files> mockedFiles = mockStatic(Files.class, CALLS_REAL_METHODS)) {
				// the walk of rpt_stat breaks while it is consumed, as it does on an entry that cannot be read
				Stream<Path> brokenWalk = Stream.of(statFolder).peek(path -> {
					throw new UncheckedIOException(new IOException("simulated traversal failure"));
				});
				// eq() and not the plain path: stubbing with the path would run the real walk and leave the folder open, which blocks its deletion on Windows
				mockedFiles.when(() -> Files.walk(eq(statFolder))).thenReturn(brokenWalk);

				reports = jasperReportsManager.getReportsList();
			}

			assertThat(reports).extracting(ReportLauncherDto::getTitle).containsExactly("Custom report");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGetReport() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "en";
			createReport(extraFolder, "Custom_Report", "Custom report");
			Files.createDirectories(statFolder);
			Files.createFile(statFolder.resolve("NoTitle.jasper"));
			mockReportParameters(mockedJRLoader, "month", "year");

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			ReportLauncherDto report = jasperReportsManager.getReport(RPT_EXTRA, "Custom_Report");
			assertThat(report).isNotNull();
			assertThat(report.getTitle()).isEqualTo("Custom report");
			assertThat(report.getUserInputParameters()).containsExactly("month", "year");

			// only a titled report at the root of rpt_stat or rpt_extra can be launched
			assertThat(jasperReportsManager.getReport(RPT_STAT, "Custom_Report")).isNull();
			assertThat(jasperReportsManager.getReport(RPT_STAT, "NoTitle")).isNull();
			assertThat(jasperReportsManager.getReport("rpt_base", "Custom_Report")).isNull();
			assertThat(jasperReportsManager.getReport(RPT_EXTRA, "../rpt_extra/Custom_Report")).isNull();
			assertThat(jasperReportsManager.getReport(RPT_EXTRA, null)).isNull();
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGetReportPdfWithPeriod() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			createReport(extraFolder, "Period_Report", "Period report");
			mockReportParameters(mockedJRLoader, "fromdate", "todate");
			mockReportGeneration(mockedJasperFillManager, mockedJasperExportManager);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			ReportLauncherDto report = launchRequest(RPT_EXTRA, "Period_Report",
							new ReportInputValuesDto(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), null, null));

			JasperReportResultDto result = jasperReportsManager.getReportPdf(report);

			assertThat(result).isNotNull();
			assertThat(result.getFilename()).containsAnyOf("rpt_extra/PDF/Period_Report.pdf", "rpt_extra\\PDF\\Period_Report.pdf");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGenerateJasperReportInjectsDirectoryLogoParameter() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");
			when(dataSource.getConnection()).thenReturn(connection);

			JRExpression defaultExpression = mock(JRExpression.class);
			when(defaultExpression.getText()).thenReturn("\"./rsc/images/\"");
			JRParameter logoParameter = mock(JRParameter.class);
			when(logoParameter.isSystemDefined()).thenReturn(false);
			when(logoParameter.isForPrompting()).thenReturn(false);
			when(logoParameter.getName()).thenReturn("PATH_LOGO");
			when(logoParameter.getDefaultValueExpression()).thenReturn(defaultExpression);

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] { logoParameter });
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
				.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
				.thenAnswer((Answer<Void>) invocation -> null);

			jasperReportsManager.getExamsListPdf();

			assertThat(captor.getValue()).containsKey("PATH_LOGO");
			String injected = String.valueOf(captor.getValue().get("PATH_LOGO"));
			assertThat(injected).contains("rsc");
			assertThat(injected).endsWith(File.separator);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
		}
	}

	@Test
	void testGetReportPdfWithMonthYear() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			createReport(statFolder, "Monthly_Report", "Monthly report");
			mockReportParameters(mockedJRLoader, "year", "month");
			mockReportGeneration(mockedJasperFillManager, mockedJasperExportManager);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);
			ReportLauncherDto report = launchRequest(RPT_STAT, "Monthly_Report", new ReportInputValuesDto(null, null, 10, 2026));

			JasperReportResultDto result = jasperReportsManager.getReportPdf(report);

			assertThat(result).isNotNull();
			assertThat(result.getFilename()).containsAnyOf("rpt_stat/PDF/Monthly_Report_2026_10.pdf", "rpt_stat\\PDF\\Monthly_Report_2026_10.pdf");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	@Test
	void testGetReportPdfWithInvalidValues() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		Path statFolder = Path.of(RPT_STAT);
		Path extraFolder = Path.of(RPT_EXTRA);
		assumeNoReportFolders();
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class)) {
			GeneralData.LANGUAGE = "en";
			createReport(extraFolder, "Period_Report", "Period report");
			createReport(statFolder, "Monthly_Report", "Monthly report");
			JRParameter[] periodParameters = { promptParameter("fromdate"), promptParameter("todate") };
			JRParameter[] monthlyParameters = { promptParameter("month"), promptParameter("year") };
			JasperReport periodReport = mock(JasperReport.class);
			when(periodReport.getParameters()).thenReturn(periodParameters);
			JasperReport monthlyReport = mock(JasperReport.class);
			when(monthlyReport.getParameters()).thenReturn(monthlyParameters);
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class)))
							.thenAnswer(invocation -> invocation.<File>getArgument(0).getName().startsWith("Period") ? periodReport : monthlyReport);

			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			// missing period, then a period ending before it starts
			assertThatThrownBy(() -> jasperReportsManager.getReportPdf(launchRequest(RPT_EXTRA, "Period_Report", null)))
							.isInstanceOf(OHDataValidationException.class);
			assertThatThrownBy(() -> jasperReportsManager.getReportPdf(launchRequest(RPT_EXTRA, "Period_Report",
							new ReportInputValuesDto(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1), null, null))))
							.isInstanceOf(OHDataValidationException.class);
			// missing year, then a month out of range
			assertThatThrownBy(() -> jasperReportsManager.getReportPdf(launchRequest(RPT_STAT, "Monthly_Report",
							new ReportInputValuesDto(null, null, 10, null))))
							.isInstanceOf(OHDataValidationException.class);
			assertThatThrownBy(() -> jasperReportsManager.getReportPdf(launchRequest(RPT_STAT, "Monthly_Report",
							new ReportInputValuesDto(null, null, 13, 2026))))
							.isInstanceOf(OHDataValidationException.class);
			// a report that cannot be launched, also for Excel
			assertThatThrownBy(() -> jasperReportsManager.getReportPdf(launchRequest("rpt_base", "Monthly_Report",
							new ReportInputValuesDto(null, null, 10, 2026))))
							.isInstanceOf(OHDataValidationException.class);
			assertThatThrownBy(() -> jasperReportsManager.getReportExcel(launchRequest(RPT_STAT, "Unknown_Report",
							new ReportInputValuesDto(null, null, 10, 2026)), "report.xlsx"))
							.isInstanceOf(OHDataValidationException.class);
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
			deleteRecursively(statFolder);
			deleteRecursively(extraFolder);
		}
	}

	private static void createReport(Path folder, String fileName, String title) throws IOException {
		Files.createDirectories(folder);
		Files.createFile(folder.resolve(fileName + ".jasper"));
		Files.writeString(folder.resolve(fileName + ".properties"), "jTitle=" + title + '\n');
	}

	private static JRParameter promptParameter(String name) {
		JRParameter parameter = mock(JRParameter.class);
		when(parameter.isSystemDefined()).thenReturn(false);
		when(parameter.isForPrompting()).thenReturn(true);
		when(parameter.getName()).thenReturn(name);
		return parameter;
	}

	private void mockReportParameters(MockedStatic<JRLoader> mockedJRLoader, String... names) {
		JRParameter[] parameters = Arrays.stream(names).map(Tests::promptParameter).toArray(JRParameter[]::new);
		when(jasperReport.getParameters()).thenReturn(parameters);
		when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
		mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
	}

	private void mockReportGeneration(MockedStatic<JasperFillManager> mockedJasperFillManager, MockedStatic<JasperExportManager> mockedJasperExportManager)
					throws Exception {
		when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
		when(hospital.getDescription()).thenReturn("Description");
		when(dataSource.getConnection()).thenReturn(connection);
		mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), any(Map.class), any(Connection.class)))
						.thenReturn(jasperPrint);
		mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
						.thenAnswer((Answer<Void>) invocation -> null);
	}

	private static ReportLauncherDto launchRequest(String folder, String fileName, ReportInputValuesDto inputValues) {
		ReportLauncherDto report = new ReportLauncherDto();
		report.setFolder(folder);
		report.setFileName(fileName);
		report.setInputValues(inputValues);
		return report;
	}

	@Test
	void testGenerateJasperReportInjectsFileLogoParameter() throws Exception {
		String previousLanguage = GeneralData.LANGUAGE;
		try (MockedStatic<JRLoader> mockedJRLoader = mockStatic(JRLoader.class);
						MockedStatic<JasperFillManager> mockedJasperFillManager = mockStatic(JasperFillManager.class);
						MockedStatic<JasperExportManager> mockedJasperExportManager = mockStatic(JasperExportManager.class)) {
			GeneralData.LANGUAGE = "en";
			JasperReportsManager jasperReportsManager = new JasperReportsManager(hospitalBrowsingManager, dataSource, wardBrowserManager);

			when(hospitalBrowsingManager.getHospital()).thenReturn(hospital);
			when(hospital.getDescription()).thenReturn("Description");
			when(dataSource.getConnection()).thenReturn(connection);

			JRExpression defaultExpression = mock(JRExpression.class);
			when(defaultExpression.getText()).thenReturn("\"./rsc/images/logo.jpg\"");
			JRParameter logoParameter = mock(JRParameter.class);
			when(logoParameter.isSystemDefined()).thenReturn(false);
			when(logoParameter.isForPrompting()).thenReturn(false);
			when(logoParameter.getName()).thenReturn("LOGO_PATH");
			when(logoParameter.getDefaultValueExpression()).thenReturn(defaultExpression);

			when(jasperReport.getParameters()).thenReturn(new JRParameter[] { logoParameter });
			when(jasperReport.getAllBands()).thenReturn(new JRBand[] {});
			mockedJRLoader.when(() -> JRLoader.loadObject(any(File.class))).thenReturn(jasperReport);
			ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
			mockedJasperFillManager.when(() -> JasperFillManager.fillReport(any(JasperReport.class), captor.capture(), any(Connection.class)))
				.thenReturn(jasperPrint);
			mockedJasperExportManager.when(() -> JasperExportManager.exportReportToPdfFile(any(JasperPrint.class), any(String.class)))
				.thenAnswer((Answer<Void>) invocation -> null);

			jasperReportsManager.getExamsListPdf();

			assertThat(captor.getValue()).containsKey("LOGO_PATH");
			String injected = String.valueOf(captor.getValue().get("LOGO_PATH"));
			assertThat(injected).contains("rsc");
			assertThat(injected).endsWith("logo_report.png");
		} finally {
			GeneralData.LANGUAGE = previousLanguage;
		}
	}

	private static void assumeNoReportFolders() {
		// the listing tests create and delete these folders in the working directory: real ones must never be touched
		assumeFalse(Files.exists(Path.of(RPT_STAT)) || Files.exists(Path.of(RPT_EXTRA)));
	}

	private static void deleteRecursively(Path root) throws Exception {
		if (!Files.exists(root)) {
			return;
		}
		try (var paths = Files.walk(root)) {
			paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
		}
	}
}
