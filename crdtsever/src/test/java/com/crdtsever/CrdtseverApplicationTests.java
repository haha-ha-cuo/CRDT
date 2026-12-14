package com.crdtsever;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:users;MODE=MySQL",
            "crdt.user.token-ttl=90m",
            "crdt.admin.node-service-token="
        })
class CrdtseverApplicationTests {
    @Test
    @Sql("file:../sql/setup/user.sql")
    void accountLifecycle(@Autowired WebApplicationContext context, @Autowired JdbcTemplate db)
            throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String body =
                """
				{"account":"Alice","password":"example123"}
				""";
        mvc.perform(post("/api/user/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.account").value("alice"));
        mvc.perform(post("/api/user/register").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        long start = System.currentTimeMillis();
        String auth = login(mvc, body);
        long expiresAt = db.queryForObject("SELECT 过期时间 FROM UserSession", Long.class);
        long issuedAt = expiresAt - Duration.ofMinutes(90).toMillis();
        assertTrue(issuedAt >= start && issuedAt <= System.currentTimeMillis());
        mvc.perform(
                        post("/api/admin/internal/example/authorize")
                                .header("Authorization", auth)
                                .header("X-Service-Token", ""))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/user/me").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.account").value("alice"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.tokenDigest").doesNotHaveJsonPath());
        mvc.perform(
                        patch("/api/user/me")
                                .header("Authorization", auth)
                                .contentType("application/json")
                                .content("{\"email\":\"alice@example.com\"}"))
                .andExpect(jsonPath("$.data.nickname").value("alice"))
                .andExpect(jsonPath("$.data.email").value("alice@example.com"));
        mvc.perform(post("/api/user/logout").header("Authorization", auth))
                .andExpect(jsonPath("$.code").value(0));
        mvc.perform(get("/api/user/me").header("Authorization", auth))
                .andExpect(status().isUnauthorized());
        String session = login(mvc, body);
        mvc.perform(
                        put("/api/user/me/password")
                                .header("Authorization", session)
                                .contentType("application/json")
                                .content(
                                        "{\"currentPassword\":\"example123\",\"newPassword\":\"changed123\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/user/me").header("Authorization", session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
        mvc.perform(post("/api/user/login").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        login(mvc, body.replace("example123", "changed123"));
    }

    private String login(MockMvc mvc, String body) throws Exception {
        String response =
                mvc.perform(post("/api/user/login").contentType("application/json").content(body))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.accessToken").isString())
                        .andExpect(jsonPath("$.data.user.userId").isString())
                        .andExpect(jsonPath("$.data.user.passwordHash").doesNotHaveJsonPath())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return "Bearer " + new ObjectMapper().readTree(response).at("/data/accessToken").asString();
    }
}
