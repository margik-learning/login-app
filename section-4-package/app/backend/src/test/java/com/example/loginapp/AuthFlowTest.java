package com.example.loginapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.loginapp.user.UserRepository;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end tests of the login flow: real Spring Security, real Postgres, no browser. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestSupport.class})
class AuthFlowTest {

    static final String PASSWORD = "correct horse battery staple";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired TestSupport.RecordingMailer mailer;
    @Autowired TestSupport.MovableClock clock;

    String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    void signup(String email, String password) throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"displayName\":\"Asha\"}"))
            .andExpect(status().isCreated());
    }

    MockHttpSession login(String email, String password, int expectedStatus) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email).param("password", password))
            .andExpect(status().is(expectedStatus))
            .andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    @Test
    void signUpStoresABcryptHashNotThePassword() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        String hash = users.findByEmail(email).orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("{bcrypt}$2a$10$").doesNotContain(PASSWORD);
    }

    @Test
    void sameEmailTwiceIsRefusedEvenWithDifferentCase() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"B\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("email_taken"));
    }

    @Test
    void shortPasswordAndBadEmailGetFieldMessages() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"displayName\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("validation"))
            .andExpect(jsonPath("$.fields.email").exists())
            .andExpect(jsonPath("$.fields.password").exists())
            .andExpect(jsonPath("$.fields.displayName").exists());
    }

    @Test
    void passwordOverSeventyTwoBytesIsRefused() throws Exception {
        String longUnicode = "ééééééééééééééééééééééééééééééééééééééé";   // 39 characters, 78 bytes
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + newEmail() + "\",\"password\":\"" + longUnicode + "\",\"displayName\":\"A\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void logInThenProfileThenLogOut() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        MockHttpSession session = login(email, PASSWORD, 200);

        mvc.perform(get("/api/me").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mvc.perform(put("/api/me").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"Asha K\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Asha K"));

        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").session(session))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void profileNeedsLogin() throws Exception {
        mvc.perform(get("/api/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("not_logged_in"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        MvcResult wrong = mvc.perform(post("/api/auth/login").with(csrf())
                .param("email", email).param("password", "wrong password entirely"))
            .andExpect(status().isUnauthorized()).andReturn();
        MvcResult unknown = mvc.perform(post("/api/auth/login").with(csrf())
                .param("email", newEmail()).param("password", "wrong password entirely"))
            .andExpect(status().isUnauthorized()).andReturn();
        assertThat(wrong.getResponse().getContentAsString()).isEqualTo(unknown.getResponse().getContentAsString());
    }

    // Session fixation (a new session id after log in) is checked against the real server by
    // scripts/smoke-test.sh: MockMvc's pretend sessions do not show the id change.

    @Test
    void postWithoutCsrfTokenIsRefused() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + newEmail() + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"A\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void csrfEndpointGivesAWorkingToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult r = mvc.perform(get("/api/auth/csrf").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
            .andReturn();
        String token = com.jayway.jsonpath.JsonPath.read(r.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/signup").session(session).header("X-CSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + newEmail() + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"A\"}"))
            .andExpect(status().isCreated());
    }

    @Test
    void sixthFailureIsBlockedEvenWithTheRightPasswordThenFreedLater() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        for (int i = 0; i < 5; i++) {
            login(email, "wrong password number " + i, 401);
        }
        mvc.perform(post("/api/auth/login").with(csrf()).param("email", email).param("password", PASSWORD))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.error").value("too_many_attempts"));
        clock.advance(Duration.ofMinutes(16));
        login(email, PASSWORD, 200);
    }

    @Test
    void passwordResetWorksOnceAndExpires() throws Exception {
        String email = newEmail();
        signup(email, PASSWORD);
        mailer.links.clear();

        mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"))
            .andExpect(status().isAccepted());
        assertThat(mailer.links).hasSize(1);
        String token = mailer.links.get(0).substring(mailer.links.get(0).indexOf("token=") + 6);

        String newPassword = "a brand new long passphrase";
        String body = "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}";
        mvc.perform(post("/api/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isNoContent());
        login(email, newPassword, 200);
        login(email, PASSWORD, 401);

        // the same link a second time
        mvc.perform(post("/api/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("invalid_or_expired_token"));

        // a fresh link used after 31 minutes
        mailer.links.clear();
        mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"));
        String late = mailer.links.get(0).substring(mailer.links.get(0).indexOf("token=") + 6);
        clock.advance(Duration.ofMinutes(31));
        mvc.perform(post("/api/auth/reset-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + late + "\",\"newPassword\":\"" + newPassword + "\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordForUnknownEmailLooksTheSame() throws Exception {
        mailer.links.clear();
        mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + newEmail() + "\"}"))
            .andExpect(status().isAccepted());
        assertThat(mailer.links).isEmpty();
    }

    @Test
    void healthIsPublicButOtherActuatorEndpointsAreNot() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }
}
