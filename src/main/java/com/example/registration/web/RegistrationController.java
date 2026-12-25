package com.example.registration.web;

import com.example.registration.service.RegistrationService;
import com.example.registration.service.RegistrationService.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class RegistrationController {

    public record EnrollRequest(@NotBlank String learnerId) {}
    public record CompletedCoursesRequest(@NotNull Set<@NotBlank String> courses) {}

    private final RegistrationService service;

    public RegistrationController(RegistrationService service) {
        this.service = service;
    }

    /** 201 enrolled, 202 waitlisted, 200 duplicate request. */
    @PostMapping("/offerings/{offeringId}/registrations")
    public ResponseEntity<Registration> enroll(@PathVariable String offeringId,
                                               @Valid @RequestBody EnrollRequest request) {
        var result = service.enroll(offeringId, request.learnerId());
        var body = result.registration();
        if (!result.created()) {
            return ResponseEntity.ok(body);
        }
        var location = URI.create("/api/v1/offerings/" + offeringId
                + "/registrations/" + body.learnerId());
        return switch (body.status()) {
            case ENROLLED -> ResponseEntity.created(location).body(body);
            default -> ResponseEntity.accepted().location(location).body(body);
        };
    }

    @DeleteMapping("/offerings/{offeringId}/registrations/{learnerId}")
    public DropResult drop(@PathVariable String offeringId, @PathVariable String learnerId) {
        return service.drop(offeringId, learnerId);
    }

    @GetMapping("/offerings/{offeringId}/registrations/{learnerId}")
    public Registration registration(@PathVariable String offeringId,
                                     @PathVariable String learnerId) {
        return service.getRegistration(offeringId, learnerId);
    }

    @GetMapping("/offerings/{offeringId}")
    public Offering offering(@PathVariable String offeringId) {
        return service.getOffering(offeringId);
    }

    /** Administrative endpoint: must be secured before production use. */
    @PutMapping("/learners/{learnerId}/completed-courses")
    public List<Promotion> completedCourses(@PathVariable String learnerId,
                                            @Valid @RequestBody CompletedCoursesRequest request) {
        return service.updateCompletedCourses(learnerId, request.courses());
    }
}
