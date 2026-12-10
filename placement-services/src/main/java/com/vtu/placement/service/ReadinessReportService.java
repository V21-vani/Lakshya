package com.vtu.placement.service;

import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import com.vtu.placement.dto.DriveMatchingDtos.SkillGap;
import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.EligibilityResponse;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import com.vtu.placement.dto.GuidanceDtos.GuidanceResponse;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "Placement Readiness Report" PDF: the multi-drive matching result plus guidance.
 * It is a SEPARATE report from PdfReportService (the assessment report), so the existing report is untouched.
 * It uses the same iText building blocks as PdfReportService: PdfWriter -> PdfDocument -> Document.
 */
@Service
public class ReadinessReportService {

    private final DriveMatchingService matchingService;
    private final GuidanceService guidanceService;

    public ReadinessReportService(DriveMatchingService matchingService, GuidanceService guidanceService) {
        this.matchingService = matchingService;
        this.guidanceService = guidanceService;
    }

    public byte[] generate(StudentProfile s, List<DriveCriteria> drives, Double nearMissThreshold) {
        DriveMatchingResponse m = matchingService.match(s, drives, nearMissThreshold);
        GuidanceResponse g = guidanceService.readinessGuidance(s, m);   // AI text, or rule-based fallback

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfDocument pdf = new PdfDocument(new PdfWriter(out));
        Document doc = new Document(pdf);

        doc.add(new Paragraph("Placement Readiness Report")
                .setBold().setFontSize(18).setTextAlignment(TextAlignment.CENTER));
        doc.add(new Paragraph("Generated on " + LocalDate.now())
                .setFontSize(9).setTextAlignment(TextAlignment.CENTER));

        // ---- Student and scores
        doc.add(heading("Student"));
        doc.add(new Paragraph(safe("Name: " + s.name())));
        doc.add(new Paragraph("Student ID: " + s.studentId()));
        Table scores = table(50, 50);
        scores.addHeaderCell(header("Metric"));
        scores.addHeaderCell(header("Value"));
        addRow(scores, "Aptitude score", s.aptitudeScore() == null ? "N/A" : s.aptitudeScore() + "%");
        addRow(scores, "Coding score", s.codingScore() == null ? "N/A" : s.codingScore() + "%");
        addRow(scores, "Problems solved", s.problemsSolved() == null ? "N/A" : String.valueOf(s.problemsSolved()));
        addRow(scores, "CGPA", s.cgpa() == null ? "N/A" : String.valueOf(s.cgpa()));
        addRow(scores, "Active backlogs", s.backlogs() == null ? "N/A" : String.valueOf(s.backlogs()));
        addRow(scores, "Skills", s.skills() == null || s.skills().isEmpty() ? "None listed" : String.join(", ", s.skills()));
        doc.add(scores);

        // ---- Overall result
        doc.add(heading("Overall Result"));
        doc.add(new Paragraph(safe(m.summary())));

        // ---- The three buckets
        addDriveTable(doc, "Eligible Drives", m.eligibleDrives(), false);
        addDriveTable(doc, "Near-Miss Drives (almost eligible)", m.nearMissDrives(), true);
        addDriveTable(doc, "Other Drives", m.otherDrives(), true);

        // ---- Skill gaps
        doc.add(heading("Skill Gaps"));
        if (m.skillGaps().isEmpty()) {
            doc.add(new Paragraph("No missing skills."));
        } else {
            Table t = table(70, 30);
            t.addHeaderCell(header("Skill"));
            t.addHeaderCell(header("Drives requiring it"));
            for (SkillGap gap : m.skillGaps()) {
                addRow(t, gap.skill(), String.valueOf(gap.drivesRequiring()));
            }
            doc.add(t);
        }

        // ---- Guidance
        doc.add(heading("Guidance (" + ("AI".equals(g.source()) ? "AI-generated" : "rule-based") + ")"));
        for (String line : g.guidance().split("\\R")) {
            if (!line.isBlank()) doc.add(new Paragraph(safe(line)));
        }

        doc.close();                    // flushes and closes the PdfDocument too
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ layout helpers

    private void addDriveTable(Document doc, String title, List<EligibilityResponse> drives, boolean showMissing) {
        doc.add(heading(title));
        if (drives.isEmpty()) {
            doc.add(new Paragraph("None."));
            return;
        }
        Table t = showMissing ? table(30, 20, 50) : table(60, 40);
        t.addHeaderCell(header("Company"));
        t.addHeaderCell(header("Readiness"));
        if (showMissing) t.addHeaderCell(header("What is missing"));
        for (EligibilityResponse r : drives) {
            if (showMissing) addRow(t, r.companyName(), r.readinessPercent() + "%", missingText(r));
            else addRow(t, r.companyName(), r.readinessPercent() + "%");
        }
        doc.add(t);
    }

    /** Failed criteria plus missing skills, e.g. "Skill match (%) (need >= 100, have 50); skills: React". */
    private String missingText(EligibilityResponse r) {
        String failed = r.checks().stream().filter(c -> !c.passed())
                .map(c -> c.criterion() + " (need " + c.required() + ", have " + c.actual() + ")")
                .collect(Collectors.joining("; "));
        if (!r.missingSkills().isEmpty()) {
            failed = failed + (failed.isEmpty() ? "" : "; ") + "skills: " + String.join(", ", r.missingSkills());
        }
        return failed.isEmpty() ? "-" : failed;
    }

    /** The standard PDF fonts cannot draw every Unicode character (e.g. emoji from an AI answer). */
    private String safe(String text) {
        if (text == null) return "-";
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) sb.append(c > 255 ? '-' : c);
        return sb.toString();
    }

    private Paragraph heading(String text) {
        return new Paragraph(safe(text)).setBold().setFontSize(13).setMarginTop(14);
    }

    private Table table(float... widthPercents) {
        return new Table(UnitValue.createPercentArray(widthPercents)).useAllAvailableWidth();
    }

    private Cell header(String text) {
        return new Cell().add(new Paragraph(text).setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY);
    }

    private void addRow(Table t, String... values) {
        for (String v : values) t.addCell(new Cell().add(new Paragraph(safe(v))));
    }
}
