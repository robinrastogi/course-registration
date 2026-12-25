package com.example.registration.domain;

import java.util.*;
import java.util.function.Predicate;

/**
 * State and invariants for one offering. NOT thread-safe: RegistrationService
 * guards every call with a lock.
 */
public class CourseOffering {

    private final String id;
    private final int capacity;
    private final Set<String> prerequisites;
    private final Set<String> enrolled = new LinkedHashSet<>();
    private final Set<String> dropped = new HashSet<>();
    /** Head = earliest arrival. Insertion order alone gives FIFO. */
    private final Deque<String> waitlist = new ArrayDeque<>();
    /** Mirrors the deque for O(1) duplicate and status checks. */
    private final Set<String> waiting = new HashSet<>();

    public CourseOffering(String id, int capacity, Set<String> prerequisites) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        this.id = id;
        this.capacity = capacity;
        this.prerequisites = Set.copyOf(prerequisites);
    }

    public String id() { return id; }
    public int capacity() { return capacity; }
    public Set<String> prerequisites() { return prerequisites; }
    public List<String> enrolled() { return List.copyOf(enrolled); }
    public boolean hasSeat() { return enrolled.size() < capacity; }

    public boolean isEligible(Learner learner) {
        return learner.completedCourses().containsAll(prerequisites);
    }

    public Optional<RegistrationStatus> statusOf(String learnerId) {
        if (enrolled.contains(learnerId)) return Optional.of(RegistrationStatus.ENROLLED);
        if (waiting.contains(learnerId)) return Optional.of(RegistrationStatus.WAITLISTED);
        if (dropped.contains(learnerId)) return Optional.of(RegistrationStatus.DROPPED);
        return Optional.empty();
    }

    /** Caller has already checked eligibility and that there is no active registration. */
    public RegistrationStatus register(String learnerId) {
        dropped.remove(learnerId);
        if (hasSeat()) {
            enrolled.add(learnerId);
            return RegistrationStatus.ENROLLED;
        }
        waitlist.addLast(learnerId);
        waiting.add(learnerId);
        return RegistrationStatus.WAITLISTED;
    }

    /** Removes an active registration (enrolled or waitlisted). */
    public void drop(String learnerId) {
        if (!enrolled.remove(learnerId)) {
            waitlist.remove(learnerId);
            waiting.remove(learnerId);
        }
        dropped.add(learnerId);
    }

    /**
     * Fills open seats from the head of the deque. Ineligible learners are
     * skipped and stay exactly where they are.
     */
    public List<String> promote(Predicate<String> eligible) {
        var promoted = new ArrayList<String>();
        var queue = waitlist.iterator();
        while (hasSeat() && queue.hasNext()) {
            var learnerId = queue.next();
            if (eligible.test(learnerId)) {
                queue.remove();
                waiting.remove(learnerId);
                enrolled.add(learnerId);
                promoted.add(learnerId);
            }
        }
        return promoted;
    }

    /** Learner ids in FIFO order. */
    public List<String> waitlist() {
        return List.copyOf(waitlist);
    }
}
