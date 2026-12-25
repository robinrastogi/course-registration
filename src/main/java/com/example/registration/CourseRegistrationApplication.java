package com.example.registration;

import com.example.registration.domain.CourseOffering;
import com.example.registration.domain.Learner;
import com.example.registration.service.RegistrationService;
import java.util.List;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class CourseRegistrationApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseRegistrationApplication.class, args);
    }

    /** Demo data: one offering, five eligible learners (L1-L5) and one ineligible (L9). */
    @Bean
    RegistrationService registrationService() {
        var offering = new CourseOffering("CS201-A", 2, Set.of("CS101"));
        var learners = new java.util.ArrayList<Learner>();
        for (int i = 1; i <= 5; i++) {
            learners.add(new Learner("L" + i, Set.of("CS101")));
        }
        learners.add(new Learner("L9", Set.of()));
        return new RegistrationService(List.of(offering), learners);
    }
}
