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
package org.isf.stat.manager;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.PropertyResourceBundle;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.isf.generaldata.GeneralData;
import org.isf.generaldata.MessageBundle;
import org.isf.hospital.manager.HospitalBrowsingManager;
import org.isf.hospital.model.Hospital;
import org.isf.medicalinventory.model.MedicalInventory;
import org.isf.medicals.model.Medical;
import org.isf.patient.model.Patient;
import org.isf.patient.service.PatientIoOperations;
import org.isf.stat.dto.JasperReportResultDto;
import org.isf.stat.dto.ReportInputValuesDto;
import org.isf.stat.dto.ReportLauncherDto;
import org.isf.utils.db.DbQueryLogger;
import org.isf.utils.excel.ExcelExporter;
import org.isf.utils.exception.OHDataValidationException;
import org.isf.utils.exception.OHReportException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.model.OHExceptionMessage;
import org.isf.utils.time.TimeTools;
import org.isf.ward.manager.WardBrowserManager;
import org.isf.ward.model.Ward;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import net.sf.jasperreports.engine.JRBand;
import net.sf.jasperreports.engine.JRChild;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRExpression;
import net.sf.jasperreports.engine.JRExpressionChunk;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JRQuery;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.base.JRBaseSubreport;
import net.sf.jasperreports.engine.util.JRLoader;

@Component
public class JasperReportsManager {

	private static final Logger LOGGER = LoggerFactory.getLogger(JasperReportsManager.class);

	private static final String YYYY_MM_DD = "yyyy-MM-dd";
	private static final String DD_MM_YYYY = "dd/MM/yyyy";
	private static final String YYYY_M_MDD = "yyyyMMdd";
	private static final String E_D_MMMM_YYYY = "E d, MMMM yyyy";
	private static final String STAT_REPORTERROR_MSG = "angal.stat.reporterror.msg";

	private static final String RPT_BASE = "rpt_base";
	private static final String RPT_STAT = "rpt_stat";
	private static final String RPT_EXTRA = "rpt_extra";
	private static final String JASPER_FILE_EXTENSION = ".jasper";
	private static final String REPORT_TITLE_PROPERTY = "jTitle";
	// a report is launched by its file name: nothing that could reach another folder is accepted
	private static final Pattern REPORT_FILE_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_-]+");
	private static final Set<String> LOGO_PARAMETERS = Set.of("PATHLOGO", "PATH_LOGO", "LOGO_PATH");
	private static final String LOGO_REPORT_FILE = "logo_report.png";
	private static final String LEGACY_LOGO_FILE = "logo.jpg";

	private HospitalBrowsingManager hospitalManager;

	private DataSource dataSource;

	private WardBrowserManager wardManager;

	public JasperReportsManager(HospitalBrowsingManager hospitalBrowsingManager, DataSource dataSource, WardBrowserManager wardManager) {
		this.hospitalManager = hospitalBrowsingManager;
		this.dataSource = dataSource;
		this.wardManager = wardManager;
	}

	/**
	 * Returns the list of the stat reports the user can launch, scanning the {@code rpt_stat} and {@code rpt_extra} folders for compiled {@code .jasper} files.
	 * For each report its localized title and the names of the parameters the user is expected to provide (e.g. {@code month}/{@code year} or
	 * {@code fromdate}/{@code todate}) are resolved. The list is sorted by title. Scanning is best-effort: a report that cannot be loaded is logged and
	 * skipped, and so is a whole folder ({@code rpt_stat} or {@code rpt_extra}) when its scan fails, rather than failing the whole listing.
	 *
	 * @return the available reports, never {@code null}
	 */
	public List<ReportLauncherDto> getReportsList() {
		return getReportsList(GeneralData.LANGUAGE);
	}

	public List<ReportLauncherDto> getReportsList(String lang) {
		// the configured value is used as it is: the report folders are named after it, and some of them carry a country (am_ET, sv_SE, zh_CN),
		// which a Locale round-trip would lowercase into a folder that does not exist on a case-sensitive filesystem
		String language = normalizeReportLanguage(lang);
		List<ReportLauncherDto> reports = new ArrayList<>();
		collectReports(RPT_STAT, language, reports);
		collectReports(RPT_EXTRA, language, reports);
		reports.sort(Comparator.comparing(ReportLauncherDto::getTitle, String.CASE_INSENSITIVE_ORDER));
		return reports;
	}

	private String normalizeReportLanguage(String lang) {
		String language = (lang == null || lang.isBlank()) ? GeneralData.LANGUAGE : lang.trim();
		if (language == null || language.isBlank() || !language.matches("[A-Za-z][A-Za-z0-9_-]*")) {
			return GeneralData.LANGUAGE;
		}
		return language;
	}

	private String resolveBundleLanguage(String jasperFileFolder, String jasperFileName, String lang) {
		String requested = normalizeReportLanguage(lang).replace('-', '_');
		Path exactPath = Path.of(jasperFileFolder, requested, jasperFileName + ".properties");
		if (Files.exists(exactPath)) {
			return requested;
		}
		String languageOnly = requested.contains("_") ? requested.substring(0, requested.indexOf('_')) : requested;
		Path languageOnlyPath = Path.of(jasperFileFolder, languageOnly, jasperFileName + ".properties");
		if (Files.exists(languageOnlyPath)) {
			return languageOnly;
		}
		Path folderPath = Path.of(jasperFileFolder);
		if (Files.isDirectory(folderPath)) {
			String prefix = languageOnly + "_";
			try (Stream<Path> candidates = Files.list(folderPath)) {
				Optional<String> match = candidates
					.filter(Files::isDirectory)
					.map(path -> path.getFileName().toString())
					.filter(name -> name.startsWith(prefix))
					.sorted()
					.filter(name -> Files.exists(folderPath.resolve(name).resolve(jasperFileName + ".properties")))
					.findFirst();
				if (match.isPresent()) {
					return match.get();
				}
			} catch (IOException e) {
				LOGGER.debug(">> error resolving language folder for report '{}'", jasperFileName, e);
			}
		}
		return requested;
	}

	private void collectReports(String folder, String language, List<ReportLauncherDto> reports) {
		Path folderPath = Path.of(folder);
		if (!Files.isDirectory(folderPath)) {
			LOGGER.warn(">> report folder '{}' not found; skipping.", folder);
			return;
		}
		try (Stream<Path> walk = Files.walk(folderPath)) {
			List<File> jasperFiles = walk.filter(Files::isRegularFile)
				.map(Path::toFile)
				.filter(file -> file.getName().endsWith(JASPER_FILE_EXTENSION))
				.toList();
			for (File jasperFile : jasperFiles) {
				try {
					String fileName = jasperFile.getName().replace(JASPER_FILE_EXTENSION, "");
					String title = getReportTitle(jasperFile.toPath().getParent(), fileName, language);
					if (title == null || title.isBlank()) {
						continue;
					}
					reports.add(new ReportLauncherDto(folder, fileName, title, getUserInputParameters(jasperFile)));
				} catch (RuntimeException e) {
					// a single broken report (e.g. a bundle that cannot be parsed) must not hide the others
					LOGGER.error("Error loading report '{}'; skipping.", jasperFile.getName(), e);
				}
			}
		} catch (IOException | UncheckedIOException e) {
			// the walk is lazy: a failure met while it is consumed comes out unchecked
			LOGGER.error("Unable to scan report folder '{}'; skipping.", folder, e);
		}
	}

	private String getReportTitle(Path reportFolder, String fileName, String language) {
		// a missing localized bundle is the normal case for English, whose properties live next to the report: it is checked
		// beforehand so that the fallback does not log an error for every single report
		String resolvedLanguage = resolveBundleLanguage(reportFolder.toString(), fileName, language);
		Path localizedPath = reportFolder.resolve(resolvedLanguage).resolve(fileName + ".properties");
		String title = null;
		if (Files.exists(localizedPath)) {
			title = MessageBundle.loadPropertiesFileUtf8(localizedPath, LOGGER).getProperty(REPORT_TITLE_PROPERTY);
		}
		if (title == null || title.isBlank()) {
			Path defaultPath = reportFolder.resolve(fileName + ".properties");
			title = MessageBundle.loadPropertiesFileUtf8(defaultPath, LOGGER).getProperty(REPORT_TITLE_PROPERTY);
		}
		return title;
	}

	private List<String> getUserInputParameters(File jasperFile) {
		try {
			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			return Arrays.stream(jasperReport.getParameters())
				.filter(parameter -> !parameter.isSystemDefined() && parameter.isForPrompting())
				.filter(parameter -> !LOGO_PARAMETERS.contains(parameter.getName()))
				.map(JRParameter::getName)
				.toList();
		} catch (JRException e) {
			LOGGER.error("Error loading parameters for report {}", jasperFile.getName(), e);
			return List.of();
		}
	}

	/**
	 * Returns the stat report {@code fileName} of {@code folder} if it is one the user can launch, that is one that {@link #getReportsList()} lists at the
	 * root of {@code rpt_stat} or {@code rpt_extra}: its compiled {@code .jasper} file exists and it has a title.
	 *
	 * @param folder the report folder ({@code rpt_stat} or {@code rpt_extra})
	 * @param fileName the report file name, without extension
	 * @return the report with its localized title and the names of its user parameters, or {@code null} if there is no such launchable report
	 */
	public ReportLauncherDto getReport(String folder, String fileName) {
		return getReport(folder, fileName, GeneralData.LANGUAGE);
	}

	public ReportLauncherDto getReport(String folder, String fileName, String lang) {
		if (!RPT_STAT.equals(folder) && !RPT_EXTRA.equals(folder) || fileName == null || !REPORT_FILE_NAME_PATTERN.matcher(fileName).matches()) {
			return null;
		}
		File jasperFile = Path.of(folder, fileName + JASPER_FILE_EXTENSION).toFile();
		if (!jasperFile.isFile()) {
			return null;
		}
		String language = normalizeReportLanguage(lang);
		String title = getReportTitle(jasperFile.toPath().getParent(), fileName, language);
		if (title == null || title.isBlank()) {
			return null;
		}
		return new ReportLauncherDto(folder, fileName, title, getUserInputParameters(jasperFile));
	}

	/**
	 * Generates a stat report as PDF, as the report launcher does: a report expecting {@code fromdate}/{@code todate} is run over the period
	 * {@code dateFrom}-{@code dateTo} of the {@link ReportLauncherDto#getInputValues() input values}, any other report over their {@code month}/{@code year}.
	 *
	 * @param report the report to launch ({@code folder} and {@code fileName}) and the values filled in by the user
	 * @return the generated report
	 * @throws OHDataValidationException if the report cannot be launched or the values it expects are missing or invalid
	 * @throws OHServiceException if the report generation fails
	 */
	public JasperReportResultDto getReportPdf(ReportLauncherDto report) throws OHServiceException {
		return getReportPdf(report, GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getReportPdf(ReportLauncherDto report, String lang) throws OHServiceException {
		ReportLauncherDto launchable = getLaunchableReport(report);
		ReportInputValuesDto values = report.getInputValues();
		if (isPeriodReport(launchable)) {
			validatePeriod(values);
			return getGenericReportFromDateToDatePdf(values.getDateFrom(), values.getDateTo(), launchable.getFolder(), launchable.getFileName(), lang);
		}
		ReportInputValuesDto monthYear = getMonthYear(launchable, values);
		return getGenericReportMYPdf(monthYear.getMonth(), monthYear.getYear(), launchable.getFolder(), launchable.getFileName(), lang);
	}

	/**
	 * Exports a stat report to an Excel file, with the same rules as {@link #getReportPdf(ReportLauncherDto)}. The file format follows the extension of
	 * {@code exportFilename}: {@code .xls} or {@code .xlsx}.
	 *
	 * @param report the report to launch ({@code folder} and {@code fileName}) and the values filled in by the user
	 * @param exportFilename the path of the Excel file to write
	 * @throws OHDataValidationException if the report cannot be launched or the values it expects are missing or invalid
	 * @throws OHServiceException if the export fails
	 */
	public void getReportExcel(ReportLauncherDto report, String exportFilename) throws OHServiceException {
		getReportExcel(report, exportFilename, GeneralData.LANGUAGE);
	}

	public void getReportExcel(ReportLauncherDto report, String exportFilename, String lang) throws OHServiceException {
		ReportLauncherDto launchable = getLaunchableReport(report);
		ReportInputValuesDto values = report.getInputValues();
		if (isPeriodReport(launchable)) {
			validatePeriod(values);
			getGenericReportFromDateToDateExcel(values.getDateFrom(), values.getDateTo(), launchable.getFolder(), launchable.getFileName(), exportFilename, lang);
			return;
		}
		ReportInputValuesDto monthYear = getMonthYear(launchable, values);
		getGenericReportMYExcel(monthYear.getMonth(), monthYear.getYear(), launchable.getFolder(), launchable.getFileName(), exportFilename, lang);
	}

	private ReportLauncherDto getLaunchableReport(ReportLauncherDto report) throws OHDataValidationException {
		// only the identity of the report is taken from the request: its parameters are read again from the report itself
		ReportLauncherDto launchable = report == null ? null : getReport(report.getFolder(), report.getFileName());
		if (launchable == null) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.stat.reportnotfound.msg")));
		}
		return launchable;
	}

	private static boolean isPeriodReport(ReportLauncherDto report) {
		// same rule as the report launcher of the GUI
		return report.getUserInputParameters().contains("fromdate") || report.getUserInputParameters().contains("todate");
	}

	private static void validatePeriod(ReportInputValuesDto values) throws OHDataValidationException {
		if (values == null || values.getDateFrom() == null || values.getDateTo() == null) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.stat.datefromanddatetoarerequired.msg")));
		}
		if (values.getDateFrom().isAfter(values.getDateTo())) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.stat.datefromcannotbeafterdateto.msg")));
		}
	}

	private static ReportInputValuesDto getMonthYear(ReportLauncherDto report, ReportInputValuesDto values) throws OHDataValidationException {
		Integer month = values == null ? null : values.getMonth();
		Integer year = values == null ? null : values.getYear();
		boolean monthYearReport = report.getUserInputParameters().contains("month") || report.getUserInputParameters().contains("year");
		if (monthYearReport && (month == null || year == null)) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.stat.monthandyeararerequired.msg")));
		}
		if (month != null && (month < 1 || month > 12)) {
			throw new OHDataValidationException(new OHExceptionMessage(MessageBundle.getMessage("angal.stat.monthmustbefrom1to12.msg")));
		}
		// a report without user parameters ignores the month and the year: the current ones are used when none is given
		LocalDate today = LocalDate.now();
		return new ReportInputValuesDto(null, null, month != null ? month : today.getMonthValue(), year != null ? year : today.getYear());
	}

	public JasperReportResultDto getExamsListPdf() throws OHServiceException {
		return getExamsListPdf(GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getExamsListPdf(String lang) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = new HashMap<>();
			Hospital hospital = hospitalManager.getHospital();

			parameters.put("hospital", hospital.getDescription());

			String jasperFileName = "examslist";
			addBundleParameter(RPT_BASE, jasperFileName, parameters, lang);
			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, null, "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getDiseasesListPdf() throws OHServiceException {
		return getDiseasesListPdf(GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getDiseasesListPdf(String lang) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = new HashMap<>();
			Hospital hospital = hospitalManager.getHospital();
			parameters.put("hospital", hospital.getDescription());

			String jasperFileName = "diseaseslist";
			addBundleParameter(RPT_BASE, jasperFileName, parameters, lang);
			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, null, "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getOperationsListPdf() throws OHServiceException {

		try {
			HashMap<String, Object> parameters = new HashMap<>();
			Hospital hospital = hospitalManager.getHospital();
			parameters.put("hospital", hospital.getDescription());

			String jasperFileName = "operationslist";
			addBundleParameter(RPT_BASE, jasperFileName, parameters);
			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, null, "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportAdmissionPdf(int admID, int patientID, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			String patID = String.valueOf(patientID);

			parameters.put("PATIENT_PHOTO", getPatientPhotoFile(patID));
			parameters.put("admID", String.valueOf(admID)); // real param
			parameters.put("patientID", patID); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(patID), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportBillZPL(Integer billID, String jasperFileName, boolean show, boolean askForPrint) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();

			StringBuilder sbTxtFilename = new StringBuilder(jasperFileName).append("Txt");
			addBundleParameter(RPT_BASE, sbTxtFilename.toString(), parameters);

			parameters.put(JRParameter.IS_IGNORE_PAGINATION, Boolean.TRUE);
			parameters.put("billID", String.valueOf(billID)); // real param

			String filename = compileJasperFilename(RPT_BASE, sbTxtFilename.toString());
			String txtFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(billID)), "txt");

			return generateJasperReport(filename, txtFilename, parameters);
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportBillTxt(Integer billID, String jasperFileName, boolean show, boolean askForPrint) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			StringBuilder sbTxtFilename = new StringBuilder(jasperFileName).append("Txt");
			addBundleParameter(RPT_BASE, sbTxtFilename.toString(), parameters);

			parameters.put("billID", String.valueOf(billID)); // real param

			String filename = compileJasperFilename(RPT_BASE, sbTxtFilename.toString());
			String txtFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(billID)), "txt");

			return generateJasperReport(filename, txtFilename, parameters);
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportBillPdf(Integer billID, String jasperFileName, boolean show, boolean askForPrint) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			parameters.put("billID", String.valueOf(billID)); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(billID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportBillGroupedPdf(Integer billID, String jasperFileName, Patient patient, List<Integer> billListId,
		String dateFrom, String dateTo, boolean show, boolean askForPrint) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			parameters.put("billID", String.valueOf(billID)); // real param
			parameters.put("collectionbillsId", billListId); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(billID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportBillGroupedTxt(Integer billID, String jasperFileName, Patient patient, List<Integer> billListId,
		String dateFrom, String dateTo, boolean show, boolean askForPrint) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();

			StringBuilder sbTxtFilename = new StringBuilder(jasperFileName).append("Txt");
			addBundleParameter(RPT_BASE, sbTxtFilename.toString(), parameters);

			parameters.put("billID", String.valueOf(billID)); // real param
			parameters.put("collectionbillsId", billListId); // real param

			String filename = compileJasperFilename(RPT_BASE, sbTxtFilename.toString());
			String txtFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(billID)), "txt");

			return generateJasperReport(filename, txtFilename, parameters);
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportOpdPdf(int opdID, int patientID, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			String patID = String.valueOf(patientID);

			parameters.put("PATIENT_PHOTO", getPatientPhotoFile(patID));
			parameters.put("opdID", String.valueOf(opdID)); // real param
			parameters.put("patientID", patID); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(opdID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPatientExaminationPdf(Integer patientID, Integer examId, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = new HashMap<>();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			String patID = String.valueOf(patientID);

			parameters.put("PATIENT_PHOTO", getPatientPhotoFile(patID));
			parameters.put("examId", examId);

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(patientID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPatientPdf(Integer patientID, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			parameters.put("patientID", String.valueOf(patientID)); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(patientID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportWardVisitPdf(String wardID, LocalDateTime date, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			parameters.put("wardID", String.valueOf(wardID)); // real param
			parameters.put("date", toDate(date)); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(wardID), TimeTools.formatDateTime(date, YYYY_M_MDD)),
				"pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (OHServiceException e) {
			// Already managed, ready to return OHServiceException
			throw e;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHServiceException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPatientVersion2Pdf(Integer patientID, String parametersString, LocalDateTime dateFrom, LocalDateTime dateTo,
		String jasperFileName) throws OHServiceException {

		try {

			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			DateTimeFormatter dtf = DateTimeFormatter.ofPattern(YYYY_MM_DD);
			dateFrom = dateFrom.minusDays(1);
			dateTo = dateTo.plusDays(1);
			String dateFromQuery = dateFrom.format(dtf);
			String dateToQuery = dateTo.format(dtf);
			String patID = String.valueOf(patientID);

			parameters.put("PATIENT_PHOTO", getPatientPhotoFile(patID));
			parameters.put("patientID", patID);
			parameters.put("All", parametersString.contains("All"));
			parameters.put("Drugs", parametersString.contains("Drugs"));
			parameters.put("Examination", parametersString.contains("Examination"));
			parameters.put("Admission", parametersString.contains("Admission"));
			parameters.put("Opd", parametersString.contains("Opd"));
			parameters.put("Laboratory", parametersString.contains("Laboratory"));
			parameters.put("Operations", parametersString.contains("Operations"));
			parameters.put("Date_from", dateFromQuery);
			parameters.put("Date_to", dateToQuery);

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(patientID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (OHServiceException e) {
			// Already managed, ready to return OHServiceException
			throw e;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHServiceException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPharmaceuticalOrderPdf(String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			LocalDateTime date = TimeTools.getNow();
			DateTimeFormatter formatter = DateTimeFormatter.ofPattern(E_D_MMMM_YYYY);
			String todayReport = formatter.format(date);
			formatter = DateTimeFormatter.ofPattern(YYYY_M_MDD);
			String todayFile = formatter.format(date);
			parameters.put("Date", todayReport);

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(todayFile), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto GenericReportPharmaceuticalAMCPdf(LocalDateTime date, String jasperFileName) throws OHServiceException {
		try {
			if (date == null) {
				date = TimeTools.getNow();
			}
			HashMap<String, Object> parameters = compileGenericReportPharmaceuticalAMCparameters(date);
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			DateTimeFormatter formatter = DateTimeFormatter.ofPattern(YYYY_MM_DD);
			String todayFile = formatter.format(date);
			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(todayFile), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public void getGenericReportPharmaceuticalAMCExcel(LocalDateTime date, String jasperFileName, String exportFilename) throws OHServiceException {
		try {
			if (date == null) {
				date = TimeTools.getNow();
			}
			HashMap<String, Object> parameters = compileGenericReportPharmaceuticalAMCparameters(date);

			String dateTodayQuery = TimeTools.formatDateTime((LocalDateTime) parameters.get("TODAY_DATE"), YYYY_MM_DD);
			String dateStartQuery = TimeTools.formatDateTime((LocalDateTime) parameters.get("START_DATE"), YYYY_MM_DD);
			String dateEndQuery = TimeTools.formatDateTime((LocalDateTime) parameters.get("END_DATE"), YYYY_MM_DD);
			File jasperFile = new File(compileJasperFilename(RPT_BASE, jasperFileName));

			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();

			String queryString = query.getText();
			queryString = queryString.replace("$P{TODAY_DATE}", '\'' + dateTodayQuery + '\'');
			queryString = queryString.replace("$P{START_DATE}", '\'' + dateStartQuery + '\'');
			queryString = queryString.replace("$P{END_DATE}", '\'' + dateEndQuery + '\'');

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFilename);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	private HashMap<String, Object> compileGenericReportPharmaceuticalAMCparameters(LocalDateTime date) throws OHServiceException {
		HashMap<String, Object> parameters = getHospitalParameters();

		LocalDateTime startDate = date.minusMonths(12).withDayOfMonth(1);
		LocalDateTime endDate = date.minusMonths(1).with(TemporalAdjusters.lastDayOfMonth());

		parameters.put("TODAY_DATE", date);
		parameters.put("START_DATE", startDate);
		parameters.put("END_DATE", endDate);
		return parameters;
	}

	public void getGenericReportPharmaceuticalStockExcel(LocalDateTime date, String jasperFileName, String exportFilename, String filter, String groupBy,
		String sortBy) throws OHServiceException {

		try {
			if (date == null) {
				date = TimeTools.getNow();
			}
			String dateQuery = TimeTools.formatDateTime(date, YYYY_MM_DD);
			File jasperFile = new File(compileJasperFilename(RPT_BASE, jasperFileName));

			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();

			String queryString = query.getText();
			queryString = queryString.replace("$P{todate}", '\'' + dateQuery + '\'');
			if (groupBy != null) {
				queryString = queryString.replace("$P{groupBy}", '\'' + groupBy + '\'');
			}
			if (sortBy != null) {
				queryString = queryString.replace("$P!{sortBy}", '\'' + sortBy + '\'');
			}
			if (filter != null) {
				queryString = queryString.replace("$P{filter}", '\'' + filter + '\'');
			}

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFilename);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPharmaceuticalStockPdf(LocalDateTime date, String jasperFileName, String filter, String groupBy, String sortBy)
		throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			if (date == null) {
				date = TimeTools.getNow();
			}
			DateTimeFormatter formatter = DateTimeFormatter.ofPattern(E_D_MMMM_YYYY);
			String dateReport = formatter.format(date);
			formatter = DateTimeFormatter.ofPattern(YYYY_MM_DD);
			String dateQuery = formatter.format(date);
			formatter = DateTimeFormatter.ofPattern(YYYY_M_MDD);
			String dateFile = formatter.format(date);

			parameters.put("Date", dateReport);
			parameters.put("todate", dateQuery);
			if (groupBy != null) {
				parameters.put("groupBy", groupBy);
			}
			if (sortBy != null) {
				parameters.put("sortBy", sortBy);
			}
			if (filter != null) {
				parameters.put("filter", filter);
			}

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(dateFile), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPharmaceuticalStockCardPdf(String jasperFileName, String exportFileName, LocalDateTime dateFrom,
		LocalDateTime dateTo, Medical medical, Ward ward) throws OHServiceException {

		try {
			if (dateFrom == null) {
				dateFrom = TimeTools.getNow();
			}
			if (dateTo == null) {
				dateTo = TimeTools.getNow();
			}

			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			parameters.put("fromdate", toDate(dateFrom));
			parameters.put("todate", toDate(dateTo));
			if (medical != null) {
				parameters.put("productID", String.valueOf(medical.getCode()));
			}
			if (ward != null) {
				parameters.put("WardCode", String.valueOf(ward.getCode()));
				parameters.put("WardName", String.valueOf(ward.getDescription()));
			}

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, null, "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public void getGenericReportPharmaceuticalStockCardExcel(String jasperFileName, String exportFileName, LocalDateTime dateFrom, LocalDateTime dateTo,
		Medical medical, Ward ward) throws OHServiceException {

		try {
			if (dateFrom == null) {
				dateFrom = TimeTools.getNow();
			}
			if (dateTo == null) {
				dateTo = TimeTools.getNow();
			}
			String dateFromQuery = TimeTools.formatDateTime(dateFrom, YYYY_MM_DD);
			String dateToQuery = TimeTools.formatDateTime(dateTo, YYYY_MM_DD);

			File jasperFile = new File(compileJasperFilename(RPT_BASE, jasperFileName));

			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();

			String queryString = query.getText();
			queryString = queryString.replace("$P{fromdate}", '\'' + dateFromQuery + '\'');
			queryString = queryString.replace("$P{todate}", '\'' + dateToQuery + '\'');
			if (medical != null) {
				queryString = queryString.replace("$P{productID}", "'" + medical.getCode() + '\'');
			}
			if (ward != null) {
				queryString = queryString.replace("$P{WardCode}", '\'' + ward.getCode() + '\'');
			}

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFileName);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}

		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportPharmaceuticalStockWardPdf(LocalDateTime date, String jasperFileName, Ward ward) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			if (date == null) {
				date = TimeTools.getNow();
			}
			String dateReport = date.format(DateTimeFormatter.ofPattern(E_D_MMMM_YYYY));
			String dateQuery = date.format(DateTimeFormatter.ofPattern(YYYY_MM_DD));
			String dateFile = date.format(DateTimeFormatter.ofPattern(YYYY_M_MDD));

			parameters.put("Date", dateQuery);
			parameters.put("DateReport", dateReport);
			parameters.put("Ward", ward.getDescription());
			parameters.put("WardCode", ward.getCode());

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(dateFile), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportUserInDatePdf(String fromDate, String toDate, String aUser, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = compileGenericReportUserInDateParameters(fromDate, toDate, aUser);
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			String date = new SimpleDateFormat(YYYY_M_MDD).format(new Date());
			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(aUser, date), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportUserInDateTxt(String fromDate, String toDate, String aUser, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = compileGenericReportUserInDateParameters(fromDate, toDate, aUser);

			StringBuilder sbTxtFilename = new StringBuilder(jasperFileName).append("Txt");
			addBundleParameter(RPT_BASE, sbTxtFilename.toString(), parameters);

			String filename = compileJasperFilename(RPT_BASE, jasperFileName);

			String date = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
			String txtFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(aUser, date), "txt");

			return generateJasperReport(filename, txtFilename, parameters);
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportDischargePdf(int admID, int patientID, String jasperFileName) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = getHospitalParameters();
			addBundleParameter(RPT_BASE, jasperFileName, parameters);

			String patID = String.valueOf(patientID);

			parameters.put("PATIENT_PHOTO", getPatientPhotoFile(patID));
			parameters.put("admID", String.valueOf(admID)); // real param
			parameters.put("patientID", patID); // real param

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(admID)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportFromDateToDatePdf(LocalDate fromDate, LocalDate toDate, String jasperFileFolder, String jasperFileName)
		throws OHServiceException {
		return getGenericReportFromDateToDatePdf(fromDate, toDate, jasperFileFolder, jasperFileName, GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getGenericReportFromDateToDatePdf(LocalDate fromDate, LocalDate toDate, String jasperFileFolder, String jasperFileName,
		String lang) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = compileGenericReportFromDateToDateParameters(fromDate, toDate);
			addBundleParameter(jasperFileFolder, jasperFileName, parameters, lang);

			String pdfFilename = compilePDFFilename(jasperFileFolder, jasperFileName, null, "pdf");
			String filename = compileJasperFilename(jasperFileFolder, jasperFileName);

			JasperReportResultDto result = generateJasperReport(filename, pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportFromDateToDatePdf(String fromDate, String toDate, String jasperFileFolder, String jasperFileName)
		throws OHServiceException {
		return getGenericReportFromDateToDatePdf(fromDate, toDate, jasperFileFolder, jasperFileName, GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getGenericReportFromDateToDatePdf(String fromDate, String toDate, String jasperFileFolder, String jasperFileName,
		String lang) throws OHServiceException {

		try {
			HashMap<String, Object> parameters = compileGenericReportFromDateToDateParameters(fromDate, toDate);
			addBundleParameter(jasperFileFolder, jasperFileName, parameters, lang);

			String pdfFilename = compilePDFFilename(jasperFileFolder, jasperFileName, null, "pdf");
			String filename = compileJasperFilename(jasperFileFolder, jasperFileName);

			JasperReportResultDto result = generateJasperReport(filename, pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public void getGenericReportFromDateToDateExcel(LocalDate fromDate, LocalDate toDate, String jasperFileFolder, String jasperFileName, String exportFilename)
		throws OHServiceException {
		getGenericReportFromDateToDateExcel(fromDate, toDate, jasperFileFolder, jasperFileName, exportFilename, GeneralData.LANGUAGE);
	}

	public void getGenericReportFromDateToDateExcel(LocalDate fromDate, LocalDate toDate, String jasperFileFolder, String jasperFileName, String exportFilename,
		String lang) throws OHServiceException {
		// lang is accepted for API/future localization support; Excel export uses a raw SQL query and does not load report bundles.
		try {
			String filename = compileJasperFilename(jasperFileFolder, jasperFileName);
			File jasperFile = new File(filename);

			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();
			String queryString = query.getText();

			queryString = queryString.replace("$P{fromdate}", "'" + java.sql.Date.valueOf(fromDate) + '\'');
			queryString = queryString.replace("$P{todate}", "'" + java.sql.Date.valueOf(toDate) + '\'');

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFilename);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}
		} catch (Exception exception) {
			throw new OHReportException(exception, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public void getGenericReportFromDateToDateExcel(String fromDate, String toDate, String jasperFileFolder, String jasperFileName, String exportFilename)
		throws OHServiceException {
		getGenericReportFromDateToDateExcel(fromDate, toDate, jasperFileFolder, jasperFileName, exportFilename, GeneralData.LANGUAGE);
	}

	public void getGenericReportFromDateToDateExcel(String fromDate, String toDate, String jasperFileFolder, String jasperFileName, String exportFilename,
		String lang) throws OHServiceException {
		// lang is accepted for API/future localization support; Excel export uses a raw SQL query and does not load report bundles.
		try {
			File jasperFile = new File(compileJasperFilename(jasperFileFolder, jasperFileName));
			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();
			String queryString = query.getText();

			String dateFromQuery = TimeTools.formatDateTime(TimeTools.getDate(fromDate, DD_MM_YYYY), YYYY_MM_DD);
			String dateToQuery = TimeTools.formatDateTime(TimeTools.getDate(toDate, DD_MM_YYYY), YYYY_MM_DD);

			queryString = queryString.replace("$P{fromdate}", '\'' + dateFromQuery + '\'');
			queryString = queryString.replace("$P{todate}", '\'' + dateToQuery + '\'');

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFilename);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}
		} catch (Exception exception) {
			throw new OHReportException(exception, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public JasperReportResultDto getGenericReportMYPdf(Integer month, Integer year, String jasperFileFolder, String jasperFileName) throws OHServiceException {
		return getGenericReportMYPdf(month, year, jasperFileFolder, jasperFileName, GeneralData.LANGUAGE);
	}

	public JasperReportResultDto getGenericReportMYPdf(Integer month, Integer year, String jasperFileFolder, String jasperFileName, String lang)
			throws OHServiceException {

		try {
			Map<String, Object> parameters = compileGenericReportMYParameters(month, year, jasperFileFolder, jasperFileName, lang);
			String pdfFilename = compilePDFFilename(jasperFileFolder, jasperFileName, Arrays.asList(String.valueOf(year), String.valueOf(month)), "pdf");

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(jasperFileFolder, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);
			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	public void getGenericReportMYExcel(Integer month, Integer year, String jasperFileFolder, String jasperFileName, String exportFilename)
		throws OHServiceException {
		getGenericReportMYExcel(month, year, jasperFileFolder, jasperFileName, exportFilename, GeneralData.LANGUAGE);
	}

	public void getGenericReportMYExcel(Integer month, Integer year, String jasperFileFolder, String jasperFileName, String exportFilename, String lang)
		throws OHServiceException {

		try {
			File jasperFile = new File(compileJasperFilename(jasperFileFolder, jasperFileName));
			JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
			JRQuery query = jasperReport.getMainDataset().getQuery();
			String queryString = query.getText();
			queryString = queryString.replace("$P{year}", "'" + year + '\'');
			queryString = queryString.replace("$P{month}", "'" + month + '\'');

			DbQueryLogger dbQuery = new DbQueryLogger();
			ResultSet resultSet = dbQuery.getData(queryString, true);

			File exportFile = new File(exportFilename);
			ExcelExporter xlsExport = new ExcelExporter();
			if (exportFile.getName().endsWith(".xls")) {
				xlsExport.exportResultsetToExcelOLD(resultSet, exportFile);
			} else {
				xlsExport.exportResultsetToExcel(resultSet, exportFile);
			}
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHReportException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

	private HashMap<String, Object> compileGenericReportUserInDateParameters(String fromDate, String toDate, String aUser) throws OHServiceException {
		HashMap<String, Object> parameters = getHospitalParameters();

		LocalDateTime fromDateQuery = TimeTools.parseDate(fromDate, null, false);
		LocalDateTime toDateQuery = TimeTools.parseDate(toDate, null, false);

		parameters.put("fromdate", toDate(fromDateQuery)); // real param
		parameters.put("todate", toDate(toDateQuery)); // real param
		parameters.put("user", aUser); // real param
		return parameters;
	}

	private HashMap<String, Object> compileGenericReportFromDateToDateParameters(String fromDate, String toDate) throws OHServiceException {
		HashMap<String, Object> parameters = getHospitalParameters();

		LocalDateTime fromDateQuery = TimeTools.parseDate(fromDate, DD_MM_YYYY, true);
		LocalDateTime toDateQuery = TimeTools.parseDate(toDate, DD_MM_YYYY, true);

		parameters.put("fromdate", toDate(fromDateQuery)); // real param
		parameters.put("todate", toDate(toDateQuery)); // real param
		return parameters;
	}

	private Map<String, Object> compileGenericReportMYParameters(Integer month, Integer year, String jasperFileFolder, String jasperFileName)
		throws OHServiceException {
		return compileGenericReportMYParameters(month, year, jasperFileFolder, jasperFileName, GeneralData.LANGUAGE);
	}

	private Map<String, Object> compileGenericReportMYParameters(Integer month, Integer year, String jasperFileFolder, String jasperFileName, String lang)
		throws OHServiceException {
		HashMap<String, Object> parameters = getHospitalParameters();
		addBundleParameter(jasperFileFolder, jasperFileName, parameters, lang);

		parameters.put("year", String.valueOf(year)); // real param
		parameters.put("month", String.valueOf(month)); // real param
		return parameters;
	}

	private HashMap<String, Object> compileGenericReportFromDateToDateParameters(LocalDate fromDate, LocalDate toDate) throws OHServiceException {
		HashMap<String, Object> parameters = getHospitalParameters();

		parameters.put("fromdate", toDate(fromDate)); // real param
		parameters.put("todate", toDate(toDate)); // real param
		return parameters;
	}

	private HashMap<String, Object> getHospitalParameters() throws OHServiceException {
		HashMap<String, Object> parameters = new HashMap<>();

		Hospital hosp = hospitalManager.getHospital();

		parameters.put("Hospital", hosp.getDescription());
		parameters.put("Address", hosp.getAddress());
		parameters.put("City", hosp.getCity());
		parameters.put("Email", hosp.getEmail());
		parameters.put("Telephone", hosp.getTelephone());
		parameters.put("Currency", hosp.getCurrencyCod());
		return parameters;
	}

	private void addBundleParameter(String jasperFileFolder, String jasperFileName, HashMap<String, Object> parameters) {
		addBundleParameter(jasperFileFolder, jasperFileName, parameters, GeneralData.LANGUAGE);
	}

	private void addBundleParameter(String jasperFileFolder, String jasperFileName, HashMap<String, Object> parameters, String lang) {

		/*
		 * Some reports use pre-formatted dates, that need to be localized as well (days, months, etc...) For this reason we pass the same Locale used in the
		 * application (otherwise it would use the Locale used on the user client machine)
		 */
		String language = resolveBundleLanguage(jasperFileFolder, jasperFileName, lang);
		parameters.put(JRParameter.REPORT_LOCALE, Locale.forLanguageTag(language.replace('_', '-')));

		addReportBundleParameter(JRParameter.REPORT_RESOURCE_BUNDLE, jasperFileFolder, jasperFileName, parameters, language);

		/*
		 * Jasper Reports may contain subreports and we should pass also those. The parent report must contain parameters like:
		 *
		 * SUBREPORT_RESOURCE_BUNDLE_1 SUBREPORT_RESOURCE_BUNDLE_2 SUBREPORT_RESOURCE_BUNDLE_...
		 *
		 * and pass them as REPORT_RESOURCE_BUNDLE to each related subreport.
		 *
		 * If nothing is passed, subreports still work, but REPORT_LOCALE will be used (if passed to the subreport) and corresponding bundle (UTF-8 decoding not
		 * available)
		 */
		try {
			LOGGER.debug("Search subreports for {}...", jasperFileName);
			addSubReportsBundleParameters(jasperFileFolder, jasperFileName, parameters, language);
		} catch (JRException e) {
			LOGGER.error(">> error loading subreport bundle, default will be used");
			LOGGER.error(e.getMessage());
		}
	}

	private void addSubReportsBundleParameters(String jasperFileFolder, String jasperFileName, Map<String, Object> parameters) throws JRException {
		addSubReportsBundleParameters(jasperFileFolder, jasperFileName, parameters, GeneralData.LANGUAGE);
	}

	private void addSubReportsBundleParameters(String jasperFileFolder, String jasperFileName, Map<String, Object> parameters, String lang) throws JRException {
		File jasperFile = new File(compileJasperFilename(jasperFileFolder, jasperFileName));
		final JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
		JRBand[] bands = jasperReport.getAllBands(); // Get all bands
		for (JRBand band : bands) {
			List<JRChild> elements = band.getChildren(); // Get all children
			for (JRChild child : elements) {
				int index = 1;
				if (child instanceof JRBaseSubreport subreport) { // This is a subreport
					String expression = ""; // Lets find out the expression used
					JRExpressionChunk[] chunks = subreport.getExpression().getChunks();
					for (JRExpressionChunk c : chunks) {
						expression += c.getText();
					}

					/*
					 * add indexed subreport bundle
					 */
					Pattern pattern = Pattern.compile("\"(.*)\"");
					Matcher matcher = pattern.matcher(expression);
					if (matcher.find()) {
						String subreportName = matcher.group(1).split("\\.")[0];
						LOGGER.debug("found a subreport: {}", subreportName);
						addReportBundleParameter("SUBREPORT_RESOURCE_BUNDLE_" + index, jasperFileFolder, subreportName, parameters, lang);
					} else {
						LOGGER.error(">> unexpected subreport expression {}", expression);
					}
				}
			}
		}
	}

	private String getPatientPhotoFile(String patID) {
		String patientPhotoFile = null;
		if (!PatientIoOperations.LOAD_FROM_DB.equals(GeneralData.PATIENTPHOTOSTORAGE)) {
			patientPhotoFile = GeneralData.PATIENTPHOTOSTORAGE + File.separatorChar + patID + ".png";
			LOGGER.debug("PATIENT_PHOTO = {}", patientPhotoFile);
		}
		return patientPhotoFile;
	}

	private void addReportBundleParameter(String jasperParameter, String jasperFileFolder, String jasperFileName, Map<String, Object> parameters) {
		addReportBundleParameter(jasperParameter, jasperFileFolder, jasperFileName, parameters, GeneralData.LANGUAGE);
	}

	private void addReportBundleParameter(String jasperParameter, String jasperFileFolder, String jasperFileName, Map<String, Object> parameters,
			String lang) {
		// This is needed because new Locale() returns lowercase codes (eg. "am_et") and this would fail the path case matching
		String language = resolveBundleLanguage(jasperFileFolder, jasperFileName, lang);
		Path langSpecificPath = Path.of(jasperFileFolder, language, jasperFileName + ".properties");
		// TODO: Remove legacy fallback after all installations include file migrations (OP-214)
		Path legacyPath = Path.of(jasperFileFolder, jasperFileName + "_" + language + ".properties");
		Path defaultPath = Path.of(jasperFileFolder, jasperFileName + ".properties");

		Path propsPath = null;
		if (Files.exists(langSpecificPath)) {
			propsPath = langSpecificPath;
		} else if (Files.exists(legacyPath)) {
			LOGGER.warn(">> using legacy bundle path for '{}'; migrate to language subfolder structure.", jasperFileName);
			propsPath = legacyPath;
		} else if (Files.exists(defaultPath)) {
			LOGGER.debug(">> no resource bundle for language '{}' found for report '{}', using default bundle.", language, jasperFileName);
			propsPath = defaultPath;
		}

		if (propsPath != null) {
			try (InputStreamReader reader = new InputStreamReader(new FileInputStream(propsPath.toFile()), StandardCharsets.UTF_8)) {
				parameters.put(jasperParameter, new PropertyResourceBundle(reader));
			} catch (IOException e) {
				LOGGER.error(">> error loading bundle for report {}", jasperFileName);
			}
		} else if (!Locale.ENGLISH.getLanguage().equals(language)) {
			LOGGER.debug(">> no resource bundle for language '{}' found for report '{}', using JRXML default.", language, jasperFileName);
		}
	}

	private JasperReportResultDto generateJasperReport(String jasperFilename, String filename, Map<String, Object> parameters)
		throws JRException, SQLException {
		File jasperFile = new File(jasperFilename);
		final JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperFile);
		addLogoParameters(jasperReport, parameters);
		Connection connection = dataSource.getConnection();
		JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, parameters, connection);
		connection.close();
		return new JasperReportResultDto(jasperPrint, jasperFilename, filename);
	}

	private void addLogoParameters(JasperReport jasperReport, Map<String, Object> parameters) {
		Path imagesDir = Path.of("rsc", "images").toAbsolutePath().normalize();
		JRParameter[] reportParameters = jasperReport.getParameters();
		if (reportParameters == null) {
			return;
		}
		for (JRParameter parameter : reportParameters) {
			String name = parameter.getName();
			if (!LOGO_PARAMETERS.contains(name) || parameters.containsKey(name)) {
				continue;
			}
			String value = resolveLogoValue(name, parameter.getDefaultValueExpression(), imagesDir);
			if (value != null) {
				parameters.put(name, value);
			}
		}
	}

	private String resolveLogoValue(String parameterName, JRExpression defaultValueExpression, Path imagesDir) {
		String defaultText = defaultValueExpression == null ? "" : defaultValueExpression.getText();
		String normalized = defaultText == null ? "" : defaultText.replace("\\", "/");
		boolean isFileValue = "LOGO_PATH".equals(parameterName)
			&& (normalized.contains(LOGO_REPORT_FILE) || normalized.contains(LEGACY_LOGO_FILE));

		if (isFileValue) {
			String logoFileName = normalized.contains(LEGACY_LOGO_FILE) ? LEGACY_LOGO_FILE : LOGO_REPORT_FILE;
			Path logoFile = imagesDir.resolve(logoFileName);
			if (!Files.exists(logoFile) && !logoFileName.equals(LOGO_REPORT_FILE)) {
				Path fallback = imagesDir.resolve(LOGO_REPORT_FILE);
				if (Files.exists(fallback) || !Files.exists(logoFile)) {
					logoFile = fallback;
				}
			}
			if (!Files.exists(logoFile)) {
				LOGGER.warn("Logo file '{}' not found for parameter '{}'; using configured path.", logoFile.getFileName(), parameterName);
			}
			return logoFile.toString();
		}

		if (!Files.isDirectory(imagesDir)) {
			LOGGER.warn("Logo directory '{}' not found for parameter '{}'; using configured path.", imagesDir, parameterName);
		}
		String directory = imagesDir.toString();
		if (!directory.endsWith(File.separator)) {
			directory += File.separator;
		}
		return directory;
	}

	private String compileJasperFilename(String folderName, String jasperFileName) {
		StringBuilder sbFilename = new StringBuilder();
		sbFilename.append(folderName);
		sbFilename.append(File.separator);
		sbFilename.append(jasperFileName);
		sbFilename.append(".jasper");
		return sbFilename.toString();
	}

	private String compilePDFFilename(String folderName, String jasperFileName, List<String> params, String ext) {
		StringBuilder sbFilename = new StringBuilder();
		sbFilename.append(folderName);
		sbFilename.append(File.separator);
		sbFilename.append("PDF");
		sbFilename.append(File.separator);
		sbFilename.append(jasperFileName);
		if (params != null) {
			params.forEach(p -> {
				sbFilename.append('_');
				sbFilename.append(p);
			});
		}
		sbFilename.append('.');
		sbFilename.append(ext);
		return sbFilename.toString();
	}

	public String compileDefaultFilename(String defaultFileName) {
		StringBuilder sbFilename = new StringBuilder();
		sbFilename.append("PDF");
		sbFilename.append(File.separator);
		sbFilename.append(defaultFileName);
		return sbFilename.toString();
	}

	/**
	 * Converts a {@link LocalDateTime} to a {@link Date}.
	 *
	 * @param localDateTime the localDateTime to convert.
	 * @return the converted value or {@code null} if the passed value is {@code null}.
	 */
	private static Date toDate(LocalDateTime localDateTime) {
		return Optional.ofNullable(localDateTime).map(ldt -> Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant())).orElse(null);
	}

	private static Date toDate(LocalDate localDate) {
		return Optional.ofNullable(localDate).map(t -> Date.from(t.atStartOfDay().atZone(ZoneId.systemDefault()).toInstant())).orElse(null);
	}

	public JasperReportResultDto getInventoryReportPdf(MedicalInventory inventory, String jasperFileName, int printRealQty) throws OHServiceException {
		try {
			String status = inventory.getStatus();
			Map<String, Object> parameters = new HashMap<>(getHospitalParameters());
			parameters.put("inventoryReference", inventory.getInventoryReference());
			parameters.put("inventoryStatus", status);
			parameters.put("printRealQty", printRealQty);
			parameters.put("inventoryId", inventory.getId());
			if (inventory.getWardCode() != null) {
				Ward ward = wardManager.findWard(inventory.getWardCode());
				parameters.put("ward", ward.getDescription());
			} else {
				parameters.put("ward", "Main Store");
			}
			LocalDateTime inventoryDateTime = inventory.getInventoryDate();
			DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DD_MM_YYYY);
			String formattedDate = inventoryDateTime.format(formatter);
			parameters.put("inventoryDate", formattedDate);

			String pdfFilename = compilePDFFilename(RPT_BASE, jasperFileName, Arrays.asList(String.valueOf(inventory.getId())), "pdf ");
			LOGGER.info("Generated PDF File: {}", pdfFilename);

			JasperReportResultDto result = generateJasperReport(compileJasperFilename(RPT_BASE, jasperFileName), pdfFilename, parameters);
			JasperExportManager.exportReportToPdfFile(result.getJasperPrint(), pdfFilename);

			return result;
		} catch (Exception e) {
			LOGGER.error("", e);
			throw new OHServiceException(e, new OHExceptionMessage(MessageBundle.getMessage(STAT_REPORTERROR_MSG)));
		}
	}

}
