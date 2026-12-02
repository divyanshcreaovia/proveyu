package com.proveyu.security;

import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** A JWT counts only in the Authorization header: not in the URL (logs, history and Referer headers would keep it). */
class JwtOnlyInHeaderIT extends IntegrationTestBase {

    @Test
    void aTokenInTheQueryStringDoesNotAuthenticate() throws Exception {
        String tpo = registerCollege("jwt");

        assertThat(get("/api/v1/college/me", tpo).status()).isEqualTo(200);
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/college/me").param("token", tpo)).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/college/students").param("token", tpo)).andReturn().getResponse().getStatus()).isEqualTo(401);
        // the header still wins when both are present, and a wrong header is not rescued by a right query token
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/college/me").header("Authorization", "Bearer wrong").param("token", tpo)).andReturn().getResponse().getStatus()).isEqualTo(401);
    }
}
