package com.example.registration.service;

import static com.example.registration.service.RegistrationException.Code.*;

import com.example.registration.domain.CourseOffering;
import com.example.registration.domain.Learner;
import com.example.registration.domain.RegistrationStatus;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * In-memory application service. One lock makes each check-then-act operation
 * atomic. This is correct for a single application instance only.
 */
public class RegistrationService {

    public record Registration(String offeringId, String learnerId,
                               RegistrationStatus status, Integer waitlistPosition) {}
    public record EnrollResult(boolean created, Registration registration) {}
    public record DropResult(String learnerId, RegistrationStatus previousStatus,
                             List<String> promoted) {}
    public record Offering(String id, int capacity, int seatsAvailable,
                           Set<String> prerequisites, List<String> enrolled,
                           List<String> waitlist) {}
    public record Promotion(String offeringId, String learnerId) {}

    private final Map<String, CourseOffering> offerings;
    private final Map<String, Learner> learners;
    private final ReentrantLock lock = new ReentrantLock();

    public RegistrationService(List<CourseOffering> offerings, List<Learner> learners) {
        this.offerings = offerings.stream()
                .collect(Collectors.toMap(CourseOffering::id, Function.identity()));
        this.learners = learners.stream()
                .collect(Collectors.toMap(Learner::id, Function.identity()));
    }

    public EnrollResult enroll(String offeringId, String learnerId) {
        return locked(() -> {
            var offering = offering(offeringId);
            var learner = learner(learnerId);
            var status = offering.statusOf(learnerId);
            // Idempotent: a repeated request reports the existing registration.
            if (status.isPresent() && status.get() != RegistrationStatus.DROPPED) {
                return new EnrollResult(false, view(offering, learnerId));
            }
            if (!offering.isEligible(learner)) {
                throw new RegistrationException(PREREQUISITE_NOT_MET,
                        "Required courses: " + offering.prerequisites());
            }
            offering.register(learnerId);
            return new EnrollResult(true, view(offering, learnerId));
        });
    }

    public DropResult drop(String offeringId, String learnerId) {
        return locked(() -> {
            var offering = offering(offeringId);
            learner(learnerId);
            var previous = offering.statusOf(learnerId).orElseThrow(() -> notRegistered(learnerId));
            if (previous == RegistrationStatus.DROPPED) {
                throw new RegistrationException(ALREADY_DROPPED,
                        "Learner " + learnerId + " has already dropped this offering");
            }
            offering.drop(learnerId);
            return new DropResult(learnerId, previous, promote(offering));
        });
    }

    public Registration getRegistration(String offeringId, String learnerId) {
        return locked(() -> {
            var offering = offering(offeringId);
            learner(learnerId);
            if (offering.statusOf(learnerId).isEmpty()) throw notRegistered(learnerId);
            return view(offering, learnerId);
        });
    }

    public Offering getOffering(String offeringId) {
        return locked(() -> {
            var o = offering(offeringId);
            var enrolled = o.enrolled();
            return new Offering(o.id(), o.capacity(), o.capacity() - enrolled.size(),
                    o.prerequisites(), enrolled, o.waitlist());
        });
    }

    /** A learner who becomes eligible may claim a seat that is still open. */
    public List<Promotion> updateCompletedCourses(String learnerId, Set<String> courses) {
        return locked(() -> {
            learner(learnerId);
            learners.put(learnerId, new Learner(learnerId, courses));
            return offerings.values().stream()
                    .flatMap(o -> promote(o).stream().map(id -> new Promotion(o.id(), id)))
                    .toList();
        });
    }

    private List<String> promote(CourseOffering offering) {
        return offering.promote(id -> offering.isEligible(learners.get(id)));
    }

    private Registration view(CourseOffering offering, String learnerId) {
        var status = offering.statusOf(learnerId).orElseThrow();
        Integer position = status == RegistrationStatus.WAITLISTED
                ? offering.waitlist().indexOf(learnerId) + 1 : null;
        return new Registration(offering.id(), learnerId, status, position);
    }

    private CourseOffering offering(String id) {
        var offering = offerings.get(id);
        if (offering == null) {
            throw new RegistrationException(OFFERING_NOT_FOUND, "Unknown offering " + id);
        }
        return offering;
    }

    private Learner learner(String id) {
        var learner = learners.get(id);
        if (learner == null) {
            throw new RegistrationException(LEARNER_NOT_FOUND, "Unknown learner " + id);
        }
        return learner;
    }

    private static RegistrationException notRegistered(String learnerId) {
        return new RegistrationException(REGISTRATION_NOT_FOUND,
                "Learner " + learnerId + " has no registration for this offering");
    }

    private <T> T locked(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
