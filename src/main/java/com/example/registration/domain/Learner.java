package com.example.registration.domain;

import java.util.Set;

public record Learner(String id, Set<String> completedCourses) {
    public Learner {
        completedCourses = Set.copyOf(completedCourses);
    }
}
