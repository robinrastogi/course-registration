package com.example.registration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RegistrationApiTest {

    static final String OFFERING = "/api/v1/offerings/CS201-A";
    static final String REGISTRATIONS = OFFERING + "/registrations";

    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void enrollWaitlistDuplicateAndQueries() throws Exception {
        enroll("L1").andExpect(status().isCreated())
                .andExpect(header().string("Location", REGISTRATIONS + "/L1"));
        enroll("L2").andExpect(status().isCreated());
        enroll("L3").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.waitlistPosition").value(1));
        enroll("L3").andExpect(status().isOk());

        mvc.perform(get(REGISTRATIONS + "/L3")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));
        mvc.perform(get(OFFERING)).andExpect(status().isOk())
                .andExpect(jsonPath("$.seatsAvailable").value(0))
                .andExpect(jsonPath("$.waitlist[0]").value("L3"));
    }

    @Test
    void dropPromotesAndRepeatedDropConflicts() throws Exception {
        enroll("L1");
        enroll("L2");
        enroll("L3");
        mvc.perform(delete(REGISTRATIONS + "/L1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.promoted[0]").value("L3"));
        mvc.perform(delete(REGISTRATIONS + "/L1")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_DROPPED"));
        mvc.perform(delete(REGISTRATIONS + "/L4")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REGISTRATION_NOT_FOUND"));
    }

    @Test
    void prerequisiteFailureThenUpdate() throws Exception {
        enroll("L9").andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("PREREQUISITE_NOT_MET"));
        mvc.perform(put("/api/v1/learners/L9/completed-courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courses\":[\"CS101\"]}"))
                .andExpect(status().isOk());
        enroll("L9").andExpect(status().isCreated());
    }

    @Test
    void invalidAndUnknownRequests() throws Exception {
        enroll("").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(post(REGISTRATIONS).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());
        enroll("nobody").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LEARNER_NOT_FOUND"));
        mvc.perform(get("/api/v1/offerings/NOPE")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OFFERING_NOT_FOUND"));
    }

    private ResultActions enroll(String learnerId) throws Exception {
        return mvc.perform(post(REGISTRATIONS).contentType(MediaType.APPLICATION_JSON)
                .content("{\"learnerId\":\"" + learnerId + "\"}"));
    }
}
