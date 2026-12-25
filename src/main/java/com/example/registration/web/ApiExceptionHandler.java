package com.example.registration.web;

import com.example.registration.service.RegistrationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** All errors are RFC 9457 problem details with a stable "code" property. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RegistrationException.class)
    ProblemDetail handle(RegistrationException ex) {
        int status = switch (ex.code()) {
            case OFFERING_NOT_FOUND, LEARNER_NOT_FOUND, REGISTRATION_NOT_FOUND -> 404;
            case ALREADY_DROPPED -> 409;
            case PREREQUISITE_NOT_MET -> 422;
        };
        var problem = ProblemDetail.forStatusAndDetail(
                HttpStatusCode.valueOf(status), ex.getMessage());
        problem.setProperty("code", ex.code().name());
        return problem;
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var response = super.handleExceptionInternal(ex, body, headers, status, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            problem.setProperty("code", "INVALID_REQUEST");
        }
        return response;
    }
}
