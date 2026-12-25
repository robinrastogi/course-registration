# Course registration API

Requires JDK 21 and an internet connection for the first Maven import.

## Import into IntelliJ IDEA
1. Unzip, then choose **File > Open** and select the `course-registration` folder (or its `pom.xml`).
2. Set **File > Project Structure > Project SDK** to 21.
3. Wait for Maven to finish loading dependencies.
4. Run tests from the Maven tool window: **Lifecycle > test**.
5. Run `CourseRegistrationApplication`, then send the calls in `requests.http`.

## Postman testing
A Postman collection is included at `src/test/resources/course-registration.postman_collection.json`.
Import this file into Postman to test the course-registration API.

## Command line

    mvn test
    mvn spring-boot:run

Seed data: offering `CS201-A` (capacity 2, prerequisite `CS101`), eligible learners `L1`-`L5`, ineligible `L9`.

    B=http://localhost:8080/api/v1
    curl -i -X POST $B/offerings/CS201-A/registrations -H 'Content-Type: application/json' -d '{"learnerId":"L1"}'
    curl -i -X DELETE $B/offerings/CS201-A/registrations/L1
    curl -i $B/offerings/CS201-A
    curl -i -X PUT $B/learners/L9/completed-courses -H 'Content-Type: application/json' -d '{"courses":["CS101"]}'

## Policies
* One active registration per learner per offering. A repeated enroll returns 200 with the current state.
* Ineligible at request time: rejected (422), never waitlisted.
* Ineligible at promotion time: skipped, keeps its place.
* Re-enrolling after a drop joins the back of the queue.
* Losing a prerequisite does not remove an already enrolled learner.

## Limits
In memory, single instance, no authentication.
