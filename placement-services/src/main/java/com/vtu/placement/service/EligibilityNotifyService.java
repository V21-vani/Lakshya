package com.vtu.placement.service;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.EligibilityResponse;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import com.vtu.placement.dto.NotificationDtos.EmailRequest;
import com.vtu.placement.dto.NotifyDtos.CheckAndNotifyResponse;
import com.vtu.placement.dto.NotifyDtos.DrivesAndNotifyResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * AUTOMATIC e-mail triggers: the e-mail is sent as a side effect of the check itself, so the
 * caller (Member 1's backend or the React UI) makes ONE call instead of "check, then mail".
 *
 * It composes existing services and changes none of them:
 *   EligibilityService / DriveMatchingService -> decide
 *   EmailService (already @Async)             -> send in the background
 * The "notify" flag is opt-in (default false), so nobody gets mail by accident.
 */
@Service
public class EligibilityNotifyService {

    public static final String NOT_REQUESTED = "NOT_REQUESTED";
    public static final String QUEUED = "QUEUED";
    public static final String SKIPPED_NO_EMAIL = "SKIPPED_NO_EMAIL";

    private final EligibilityService eligibilityService;
    private final DriveMatchingService matchingService;
    private final EmailService emailService;

    public EligibilityNotifyService(EligibilityService eligibilityService,
                                    DriveMatchingService matchingService,
                                    EmailService emailService) {
        this.eligibilityService = eligibilityService;
        this.matchingService = matchingService;
        this.emailService = emailService;
    }

    /** One student vs one drive; optionally mails the pass/fail checklist (existing eligibility mail). */
    public CheckAndNotifyResponse checkAndNotify(StudentProfile student, DriveCriteria criteria, boolean notify) {
        EligibilityResponse result = eligibilityService.check(student, criteria);
        String status = dispatch(notify, student.email(),
                () -> emailService.sendEligibilityResult(student.email(), result));
        return new CheckAndNotifyResponse(result, status);
    }

    /** One student vs many drives; optionally mails ONE digest (not one mail per drive). */
    public DrivesAndNotifyResponse matchAndNotify(StudentProfile student, List<DriveCriteria> drives,
                                                  Double nearMissThreshold, boolean notify) {
        DriveMatchingResponse matching = matchingService.match(student, drives, nearMissThreshold);
        String status = dispatch(notify, student.email(), () -> emailService.send(new EmailRequest(
                List.of(student.email()), "Your placement drive matches", buildDigestHtml(student, matching), true)));
        return new DrivesAndNotifyResponse(matching, status);
    }

    // ------------------------------------------------------------------ internals

    /** Decides whether to send, and returns the status string for the API response. */
    private String dispatch(boolean notify, String email, Runnable send) {
        if (!notify) return NOT_REQUESTED;
        if (email == null || email.isBlank()) return SKIPPED_NO_EMAIL;
        send.run();                    // EmailService is @Async: this only queues the mail
        return QUEUED;
    }

    private String buildDigestHtml(StudentProfile s, DriveMatchingResponse m) {
        StringBuilder sb = new StringBuilder();
        sb.append("<h2>Your placement drive matches</h2>")
          .append("<p>Hello ").append(esc(s.name())).append(",</p>")
          .append("<p><b>").append(esc(m.summary())).append("</b></p>");
        appendSection(sb, "You can apply to", m.eligibleDrives(), false);
        appendSection(sb, "Almost eligible", m.nearMissDrives(), true);
        if (!m.skillGaps().isEmpty()) {
            sb.append("<p>Skills to learn first: ").append(esc(m.skillGaps().stream()
                    .map(g -> g.skill() + " (" + g.drivesRequiring() + ")")
                    .collect(Collectors.joining(", ")))).append("</p>");
        }
        return sb.toString();
    }

    private void appendSection(StringBuilder sb, String title, List<EligibilityResponse> drives, boolean showMissing) {
        if (drives.isEmpty()) return;
        sb.append("<h3>").append(esc(title)).append("</h3><ul>");
        for (EligibilityResponse r : drives) {
            sb.append("<li>").append(esc(r.companyName())).append(" - ").append(r.readinessPercent()).append("% ready");
            if (showMissing && !r.missingSkills().isEmpty()) {
                sb.append(" (missing: ").append(esc(String.join(", ", r.missingSkills()))).append(")");
            }
            sb.append("</li>");
        }
        sb.append("</ul>");
    }

    /** Escapes user-supplied text so it cannot inject HTML into the mail. */
    private String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }
}
