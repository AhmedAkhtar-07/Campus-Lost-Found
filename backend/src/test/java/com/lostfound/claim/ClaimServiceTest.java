package com.lostfound.claim;

import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.User;
import com.lostfound.auth.UserRole;
import com.lostfound.common.ApiException;
import com.lostfound.lostfound.ContactPreference;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.LostFoundReport;
import com.lostfound.lostfound.LostFoundReportRepository;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.notification.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock ClaimRequestRepository claimRepo;
    @Mock LostFoundReportRepository reportRepo;
    @Mock NotificationService notifications;

    ClaimService service;

    User finder;
    User claimant;
    User other;
    LostFoundReport foundReport;

    @BeforeEach
    void setup() {
        service = new ClaimService(claimRepo, reportRepo, notifications);
        finder = userOf(1L, "finder@x.edu", "Finder");
        claimant = userOf(2L, "claimant@x.edu", "Claimant");
        other = userOf(3L, "other@x.edu", "Other");
        foundReport = makeFoundReport(10L, finder, ReportStatus.ACTIVE,
            List.of("What colour is the inside?", "What was inside the front pocket?"));
    }

    @Test
    void submit_cannotClaimOwnFoundReport() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        assertThatThrownBy(() -> service.submit(10L, List.of("blue", "pen"), finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("cannot claim");
    }

    @Test
    void submit_rejectsLostReports() {
        LostFoundReport lost = makeFoundReport(11L, other, ReportStatus.ACTIVE, List.of());
        setField(lost, "type", ReportType.LOST);
        when(reportRepo.findById(11L)).thenReturn(Optional.of(lost));

        assertThatThrownBy(() -> service.submit(11L, List.of("a"), claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only FOUND");
    }

    @Test
    void submit_rejectsInactiveReports() {
        foundReport.setStatus(ReportStatus.RETURNED);
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        assertThatThrownBy(() -> service.submit(10L, List.of("a", "b"), claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("not available");
    }

    @Test
    void submit_rejectsDuplicatePendingClaim() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));
        when(claimRepo.existsByFoundReport_IdAndClaimant_IdAndStatusIn(eq(10L), eq(2L), anyList()))
            .thenReturn(true);

        assertThatThrownBy(() -> service.submit(10L, List.of("a", "b"), claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("open claim");
    }

    @Test
    void submit_requiresAnswerForEachQuestion() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        assertThatThrownBy(() -> service.submit(10L, List.of("only one"), claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("answer all");
    }

    @Test
    void submit_rejectsBlankAnswers() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        assertThatThrownBy(() -> service.submit(10L, List.of("blue", "   "), claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("answer all");
    }

    @Test
    void submit_succeedsAndReturnsClaimantView() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));
        when(claimRepo.save(any(ClaimRequest.class))).thenAnswer(inv -> {
            ClaimRequest c = inv.getArgument(0);
            setField(c, "id", 99L);
            setField(c, "createdAt", Instant.now());
            return c;
        });

        var resp = service.submit(10L, List.of(" blue ", "pen"), claimant);

        assertThat(resp.status()).isEqualTo(ClaimStatus.PENDING);
        assertThat(resp.isClaimant()).isTrue();
        assertThat(resp.isFinder()).isFalse();
        assertThat(resp.qa()).hasSize(2);
        assertThat(resp.qa().get(0).answer()).isEqualTo("blue"); // trimmed
        assertThat(resp.contacts()).isNull(); // not yet accepted
    }

    @Test
    void accept_onlyByFinder() {
        ClaimRequest c = pendingClaim(20L);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.accept(20L, claimant))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("Only the finder");
    }

    @Test
    void accept_marksReportClaimedAndRejectsOthers() {
        ClaimRequest accepting = pendingClaim(20L);
        ClaimRequest other1 = pendingClaim(21L);
        ClaimRequest other2 = pendingClaim(22L);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(accepting));
        when(claimRepo.findByFoundReport_IdAndStatus(10L, ClaimStatus.PENDING))
            .thenReturn(List.of(accepting, other1, other2));

        var resp = service.accept(20L, finder);

        assertThat(resp.status()).isEqualTo(ClaimStatus.ACCEPTED);
        assertThat(foundReport.getStatus()).isEqualTo(ReportStatus.CLAIMED);
        assertThat(other1.getStatus()).isEqualTo(ClaimStatus.REJECTED);
        assertThat(other1.getRejectionReason()).isEqualTo(RejectReason.NOT_THE_OWNER);
        assertThat(other2.getStatus()).isEqualTo(ClaimStatus.REJECTED);
        // contact details revealed only on acceptance
        assertThat(resp.contacts()).isNotNull();
        assertThat(resp.contacts().claimantEmail()).isEqualTo("claimant@x.edu");
        assertThat(resp.contacts().finderEmail()).isEqualTo("finder@x.edu");
    }

    @Test
    void accept_idempotencyGuard_cannotReAcceptOrAcceptRejected() {
        ClaimRequest c = pendingClaim(20L);
        c.setStatus(ClaimStatus.REJECTED);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.accept(20L, finder))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("already");
    }

    @Test
    void reject_storesReasonAndDoesNotChangeReportStatus() {
        ClaimRequest c = pendingClaim(20L);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(c));

        var resp = service.reject(20L, RejectReason.ANSWERS_INCORRECT, finder);

        assertThat(resp.status()).isEqualTo(ClaimStatus.REJECTED);
        assertThat(c.getRejectionReason()).isEqualTo(RejectReason.ANSWERS_INCORRECT);
        assertThat(foundReport.getStatus()).isEqualTo(ReportStatus.ACTIVE);
        assertThat(resp.contacts()).isNull();
    }

    @Test
    void get_strangerCannotView() {
        ClaimRequest c = pendingClaim(20L);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.get(20L, other))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("don't have access");
    }

    @Test
    void get_claimantSeesOwnClaim_butNoContactsBeforeAcceptance() {
        ClaimRequest c = pendingClaim(20L);
        when(claimRepo.findById(20L)).thenReturn(Optional.of(c));

        var resp = service.get(20L, claimant);

        assertThat(resp.isClaimant()).isTrue();
        assertThat(resp.isFinder()).isFalse();
        assertThat(resp.contacts()).isNull();
    }

    @Test
    void questionsFor_ownerCannotFetchOwnClaimForm() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        assertThatThrownBy(() -> service.questionsFor(10L, finder))
            .isInstanceOf(ApiException.class);
    }

    @Test
    void questionsFor_returnsCopyOfQuestions() {
        when(reportRepo.findById(10L)).thenReturn(Optional.of(foundReport));

        List<String> qs = service.questionsFor(10L, claimant);
        assertThat(qs).containsExactly(
            "What colour is the inside?",
            "What was inside the front pocket?"
        );
    }

    // ---------- helpers ----------

    private ClaimRequest pendingClaim(Long id) {
        ClaimRequest c = new ClaimRequest();
        setField(c, "id", id);
        c.setFoundReport(foundReport);
        c.setClaimant(claimant);
        c.setStatus(ClaimStatus.PENDING);
        c.setAnswers(new ArrayList<>(List.of("blue", "pen")));
        setField(c, "createdAt", Instant.now());
        return c;
    }

    private static User userOf(Long id, String email, String name) {
        User u = new User();
        setField(u, "id", id);
        u.setEmail(email);
        u.setName(name);
        u.setPasswordHash("x");
        u.setRole(UserRole.STUDENT);
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setJoinDate(Instant.now());
        return u;
    }

    private static LostFoundReport makeFoundReport(Long id, User owner, ReportStatus status, List<String> questions) {
        LostFoundReport r = new LostFoundReport();
        setField(r, "id", id);
        r.setOwner(owner);
        r.setType(ReportType.FOUND);
        r.setTitle("Black water bottle");
        r.setCategory(ItemCategory.WATER_BOTTLE);
        r.setDescription("Hydroflask, 32oz");
        r.setLocation("Library 2nd floor");
        r.setItemDate(LocalDateTime.now());
        r.setContactPreference(ContactPreference.EMAIL);
        r.setStatus(status);
        r.setVerificationQuestions(new ArrayList<>(questions));
        return r;
    }

    private static void setField(Object target, String fieldName, Object value) {
        try {
            Field f = findField(target.getClass(), fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Field findField(Class<?> c, String name) throws NoSuchFieldException {
        while (c != null && c != Object.class) {
            try { return c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
            c = c.getSuperclass();
        }
        throw new NoSuchFieldException(name);
    }
}
