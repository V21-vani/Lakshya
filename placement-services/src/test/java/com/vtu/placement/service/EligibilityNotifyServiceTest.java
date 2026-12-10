package com.vtu.placement.service;

import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import com.vtu.placement.dto.NotificationDtos.EmailRequest;
import com.vtu.placement.dto.NotifyDtos.CheckAndNotifyResponse;
import com.vtu.placement.dto.NotifyDtos.DrivesAndNotifyResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** EmailService is mocked (Mockito), so no SMTP server or Gmail account is needed. */
class EligibilityNotifyServiceTest {

    private final EmailService emailService = mock(EmailService.class);
    private final EligibilityService eligibility = new EligibilityService();
    private final EligibilityNotifyService service =
            new EligibilityNotifyService(eligibility, new DriveMatchingService(eligibility), emailService);

    private final StudentProfile student = new StudentProfile(1L, "Asha", "asha@x.com",
            75.0, 70.0, 15, 8.2, 0, List.of("Java", "SQL"));
    private final StudentProfile noEmail = new StudentProfile(2L, "Ravi", null,
            75.0, 70.0, 15, 8.2, 0, List.of("Java", "SQL"));
    private final DriveCriteria infosys = new DriveCriteria(1L, "Infosys",
            60.0, 50.0, 10, 7.0, 0, List.of("Java", "SQL"), 100.0);
    private final DriveCriteria tcs = new DriveCriteria(2L, "TCS",
            60.0, 50.0, 10, 7.0, 0, List.of("Java", "SQL", "React", "Docker"), 100.0);

    @Test
    void notifyTrueQueuesTheEligibilityMail() {
        CheckAndNotifyResponse r = service.checkAndNotify(student, infosys, true);

        assertEquals(EligibilityNotifyService.QUEUED, r.emailStatus());
        assertTrue(r.eligibility().eligible());
        verify(emailService).sendEligibilityResult(eq("asha@x.com"), any());
    }

    @Test
    void notifyFalseSendsNothing() {
        CheckAndNotifyResponse r = service.checkAndNotify(student, infosys, false);

        assertEquals(EligibilityNotifyService.NOT_REQUESTED, r.emailStatus());
        verifyNoInteractions(emailService);
    }

    @Test
    void missingEmailIsSkippedNotAnError() {
        CheckAndNotifyResponse r = service.checkAndNotify(noEmail, infosys, true);

        assertEquals(EligibilityNotifyService.SKIPPED_NO_EMAIL, r.emailStatus());
        verifyNoInteractions(emailService);
    }

    @Test
    void multiDriveSendsOneDigestMail() {
        DrivesAndNotifyResponse r = service.matchAndNotify(student, List.of(infosys, tcs), null, true);

        assertEquals(EligibilityNotifyService.QUEUED, r.emailStatus());
        ArgumentCaptor<EmailRequest> captor = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).send(captor.capture());
        EmailRequest mail = captor.getValue();
        assertTrue(mail.html());
        assertEquals(List.of("asha@x.com"), mail.to());
        assertTrue(mail.body().contains("Infosys"));
        assertTrue(mail.body().contains("TCS"));
    }
}
