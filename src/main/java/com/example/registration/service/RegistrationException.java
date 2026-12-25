package com.example.registration.service;

public class RegistrationException extends RuntimeException {

    public enum Code {
        OFFERING_NOT_FOUND, LEARNER_NOT_FOUND, REGISTRATION_NOT_FOUND,
        PREREQUISITE_NOT_MET, ALREADY_DROPPED
    }

    private final Code code;

    public RegistrationException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code code() { return code; }
}
