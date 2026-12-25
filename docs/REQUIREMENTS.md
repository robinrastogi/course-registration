# Requirements

## Functions
| ID | Requirement |
|----|-------------|
| FR1 | An eligible learner is enrolled while capacity remains |
| FR2 | When full, an eligible learner joins the back of the waitlist |
| FR3 | Enrolled or waitlisted learners can drop; only an enrolled drop opens a seat |
| FR4 | An open seat goes to the earliest eligible waitlisted learner |
| FR5 | Seats, roster, waitlist and registration status can be queried |
| FR6 | Completed courses can be updated; open seats are then filled |

## Rules
- One active registration per learner per offering; repeats return the existing one.
- Eligible = every prerequisite completed. Ineligible applicants are rejected.
- A waiting learner who becomes ineligible is skipped but keeps their place.
- Re-enrolling after a drop joins the back of the queue.
- Enrolled learners stay enrolled if a prerequisite is later removed.

## Stack
Java 21, Maven, Spring Boot 4.2.1, `Deque`/`ArrayDeque` waitlist, `ReentrantLock`, in-memory storage.

## Acceptance criteria and tests
| Criterion | RegistrationServiceTest method |
|-----------|-------------------------------|
| Capacity and waitlist | enrollsWhileCapacityRemainsThenWaitlists |
| Duplicates | duplicateRequestsCreateNoDuplicates |
| FIFO promotion | promotesInFifoOrder |
| Prerequisites | ineligibleLearnerIsRejectedAndNotStored, learnerWhoLosesEligibilityIsSkippedButKeepsPlace |
| Invalid and repeated drops | invalidAndRepeatedDropsLeaveStateUnchanged |
| Concurrency | concurrentRequestsNeverOversellOrDuplicate |

HTTP status codes are covered by `RegistrationApiTest`.
