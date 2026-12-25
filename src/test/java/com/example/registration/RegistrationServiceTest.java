package com.example.registration;

import static com.example.registration.domain.RegistrationStatus.*;
import static com.example.registration.service.RegistrationException.Code.*;
import static org.junit.jupiter.api.Assertions.*;

import com.example.registration.domain.CourseOffering;
import com.example.registration.domain.Learner;
import com.example.registration.service.RegistrationException;
import com.example.registration.service.RegistrationService;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;

class RegistrationServiceTest {

    static final String C = "C1";
    RegistrationService service;

    static RegistrationService serviceWith(int capacity, int learnerCount) {
        var learners = IntStream.rangeClosed(1, learnerCount)
                .mapToObj(i -> new Learner("L" + i, Set.of("CS101"))).toList();
        var all = new ArrayList<>(learners);
        all.add(new Learner("X", Set.of()));
        return new RegistrationService(
                List.of(new CourseOffering(C, capacity, Set.of("CS101"))), all);
    }

    @BeforeEach
    void setUp() { service = serviceWith(1, 4); }

    static void assertCode(RegistrationException.Code code, Executable action) {
        assertEquals(code, assertThrows(RegistrationException.class, action).code());
    }

    @Test
    void enrollsWhileCapacityRemainsThenWaitlists() {
        assertEquals(ENROLLED, service.enroll(C, "L1").registration().status());
        var second = service.enroll(C, "L2").registration();
        assertEquals(WAITLISTED, second.status());
        assertEquals(1, second.waitlistPosition());
    }

    @Test
    void duplicateRequestsCreateNoDuplicates() {
        service.enroll(C, "L1");
        service.enroll(C, "L2");
        assertFalse(service.enroll(C, "L1").created());
        assertFalse(service.enroll(C, "L2").created());
        assertEquals(List.of("L1"), service.getOffering(C).enrolled());
        assertEquals(List.of("L2"), service.getOffering(C).waitlist());
    }

    @Test
    void promotesInFifoOrder() {
        for (var id : List.of("L1", "L3", "L2", "L4")) service.enroll(C, id);
        assertEquals(List.of("L3"), service.drop(C, "L1").promoted());
        assertEquals(List.of("L2"), service.drop(C, "L3").promoted());
        assertEquals(List.of("L4"), service.getOffering(C).waitlist());
    }

    @Test
    void ineligibleLearnerIsRejectedAndNotStored() {
        assertCode(PREREQUISITE_NOT_MET, () -> service.enroll(C, "X"));
        assertTrue(service.getOffering(C).enrolled().isEmpty());
        assertTrue(service.getOffering(C).waitlist().isEmpty());
    }

    @Test
    void learnerWhoLosesEligibilityIsSkippedButKeepsPlace() {
        for (var id : List.of("L1", "L2", "L3", "L4")) service.enroll(C, id);
        service.updateCompletedCourses("L2", Set.of());
        assertEquals(List.of("L3"), service.drop(C, "L1").promoted());
        assertEquals(List.of("L2", "L4"), service.getOffering(C).waitlist());
        service.updateCompletedCourses("L2", Set.of("CS101"));
        assertEquals(List.of("L2"), service.drop(C, "L3").promoted());
    }

    @Test
    void regainedEligibilityClaimsAnOpenSeat() {
        service.enroll(C, "L1");
        service.enroll(C, "L2");
        service.updateCompletedCourses("L2", Set.of());
        assertTrue(service.drop(C, "L1").promoted().isEmpty());
        assertEquals("L2", service.updateCompletedCourses("L2", Set.of("CS101"))
                .get(0).learnerId());
    }

    @Test
    void droppingFromWaitlistPromotesNobody() {
        for (var id : List.of("L1", "L2", "L3")) service.enroll(C, id);
        assertTrue(service.drop(C, "L2").promoted().isEmpty());
        assertEquals(List.of("L3"), service.getOffering(C).waitlist());
    }

    @Test
    void invalidAndRepeatedDropsLeaveStateUnchanged() {
        service.enroll(C, "L1");
        service.enroll(C, "L2");
        assertCode(REGISTRATION_NOT_FOUND, () -> service.drop(C, "L3"));
        assertCode(LEARNER_NOT_FOUND, () -> service.drop(C, "nobody"));
        assertCode(OFFERING_NOT_FOUND, () -> service.drop("nope", "L1"));
        service.drop(C, "L1");
        var before = service.getOffering(C);
        assertCode(ALREADY_DROPPED, () -> service.drop(C, "L1"));
        assertEquals(before, service.getOffering(C));
    }

    @Test
    void reEnrollingJoinsTheBackOfTheQueue() {
        for (var id : List.of("L1", "L2", "L3")) service.enroll(C, id);
        service.drop(C, "L2");
        service.enroll(C, "L2");
        assertEquals(List.of("L3", "L2"), service.getOffering(C).waitlist());
    }

    @Test
    void droppingWithEmptyWaitlistOpensASeat() {
        service.enroll(C, "L1");
        assertTrue(service.drop(C, "L1").promoted().isEmpty());
        assertEquals(1, service.getOffering(C).seatsAvailable());
        assertEquals(DROPPED, service.getRegistration(C, "L1").status());
    }

    @Test
    void newEligibleLearnerTakesSeatWhenAllWaitingAreIneligible() {
        service.enroll(C, "L1");
        service.enroll(C, "L2");
        service.updateCompletedCourses("L2", Set.of());
        service.drop(C, "L1");
        assertEquals(ENROLLED, service.enroll(C, "L3").registration().status());
        assertEquals(List.of("L2"), service.getOffering(C).waitlist());
    }

    @Test
    void enrolledLearnerStaysAfterLosingPrerequisite() {
        service.enroll(C, "L1");
        service.updateCompletedCourses("L1", Set.of());
        assertEquals(ENROLLED, service.getRegistration(C, "L1").status());
    }

    @RepeatedTest(20)
    void concurrentRequestsNeverOversellOrDuplicate() throws Exception {
        var svc = serviceWith(5, 50);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(16);
        try {
            var futures = new ArrayList<Future<?>>();
            for (int i = 0; i < 100; i++) {
                var id = "L" + (i % 50 + 1); // every learner submits twice
                futures.add(pool.submit(() -> { start.await(); return svc.enroll(C, id); }));
            }
            start.countDown();
            for (var f : futures) f.get(5, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        var state = svc.getOffering(C);
        assertEquals(5, state.enrolled().size());
        assertEquals(45, state.waitlist().size());
        var everyone = new HashSet<>(state.enrolled());
        everyone.addAll(state.waitlist());
        assertEquals(50, everyone.size());
    }
}
