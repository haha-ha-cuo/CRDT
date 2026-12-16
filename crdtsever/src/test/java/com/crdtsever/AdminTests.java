package com.crdtsever;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.crdtsever.file.api.DocumentApi;
import com.crdtsever.user.api.UserApi;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:permissions;MODE=MySQL",
            "crdt.admin.document-token-ttl=20m",
            "crdt.node-service-token=test-service"
        })
@Sql({
    "file:../sql/setup/user.sql",
    "file:../sql/setup/document.sql",
    "file:../sql/setup/admin.sql"
})
class AdminTests {
    private static final String AUTH = "Authorization";
    private static final String TOKEN = "X-Document-Token";
    private static final String SERVICE = "X-Service-Token";
    private final ObjectMapper mapper = new ObjectMapper();
    private MockMvc mvc;
    private String owner;
    private String reader;
    private String readerId;
    private String documentId;
    private String members;
    private String links;
    private String authorize;

    @BeforeEach
    void setup(
            @Autowired WebApplicationContext context,
            @Autowired UserApi users,
            @Autowired DocumentApi files) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String suffix = UUID.randomUUID().toString();
        String account = "owner-" + suffix;
        String ownerId = users.register(account, "example123", null).getUserId();
        owner = "Bearer " + users.login(account, "example123").getAccessToken();
        readerId = users.register(suffix, "example123", "Reader").getUserId();
        reader = "Bearer " + users.login(suffix, "example123").getAccessToken();
        documentId = files.create(ownerId, "Budget", "spreadsheet").getDocumentId();
        members = "/api/admin/" + documentId + "/members";
        links = "/api/admin/" + documentId + "/share-links";
        authorize = "/api/admin/internal/" + documentId + "/authorize";
    }

    @Test
    void onlyOwnerManagesMembers(@Autowired UserApi users) throws Exception {
        String account = users.me(reader).getAccount();
        mvc.perform(get(members)).andExpect(status().isUnauthorized());
        add(account, "owner").andExpect(status().isBadRequest());
        add(users.me(owner).getAccount(), "edit").andExpect(status().isConflict());
        add(account, "edit").andExpect(status().isCreated());
        add(account, "view").andExpect(status().isConflict());
        mvc.perform(get(members).header(AUTH, owner).param("pageSize", "1"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].nickname").value("Reader"))
                .andExpect(jsonPath("$.data.items[0].email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].phone").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].userId").value(readerId));
        mvc.perform(get(links).header(AUTH, reader)).andExpect(status().isForbidden());
        mvc.perform(get("/api/file?scope=shared").header(AUTH, reader))
                .andExpect(
                        jsonPath("$.data.items[0].ownerNickname")
                                .value(users.me(owner).getNickname()));
        mvc.perform(get(members).header(AUTH, reader)).andExpect(status().isForbidden());
        mvc.perform(
                        post(links)
                                .header(AUTH, reader)
                                .contentType("application/json")
                                .content("{\"role\":\"edit\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        put(members + "/" + readerId)
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content("{\"role\":\"view\"}"))
                .andExpect(jsonPath("$.data.role").value("view"));
        mvc.perform(delete(members + "/" + readerId).header(AUTH, owner))
                .andExpect(status().isOk());
        mvc.perform(get("/api/file/" + documentId).header(AUTH, reader))
                .andExpect(status().isForbidden());
    }

    @Test
    void linkAccessFollowsLivePermissions(
            @Autowired UserApi users, @Autowired DocumentApi files, @Autowired JdbcTemplate db)
            throws Exception {
        mvc.perform(
                        post(links)
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content(
                                        "{\"role\":\"view\",\"expiresAt\":\"2020-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        String expiry = Instant.now().plusSeconds(600).truncatedTo(ChronoUnit.SECONDS).toString();
        JsonNode limited =
                data(
                        mvc.perform(
                                        post(links)
                                                .header(AUTH, owner)
                                                .contentType("application/json")
                                                .content(
                                                        "{\"role\":\"view\",\"expiresAt\":\"%s\"}"
                                                                .formatted(expiry)))
                                .andExpect(status().isCreated()));
        mvc.perform(get(links).header(AUTH, owner))
                .andExpect(jsonPath("$.data[0].linkId").value(limited.get("linkId").asString()))
                .andExpect(jsonPath("$.data[0].role").value("view"))
                .andExpect(jsonPath("$.data[0].expiresAt").value(expiry))
                .andExpect(jsonPath("$.data[0].createdAt").exists())
                .andExpect(jsonPath("$.data[0].token").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data[0].tokenDigest").doesNotHaveJsonPath());
        String limitedToken = limited.get("token").asString();
        String linkPath = links + "/" + limited.get("linkId").asString();
        JsonNode original =
                data(
                        redeem(limitedToken)
                                .andExpect(jsonPath("$.data.expiresAt").value(expiry))
                                .andExpect(jsonPath("$.data.tokenDigest").doesNotHaveJsonPath())
                                .andExpect(jsonPath("$.data.role").value("view")));
        String existingGrant = original.get("documentToken").asString();
        changeLink(linkPath, reader, "edit").andExpect(status().isForbidden());
        changeLink(linkPath, owner, "owner").andExpect(status().isBadRequest());
        changeLink(linkPath, owner, "edit").andExpect(status().isOk());
        decision(existingGrant).andExpect(jsonPath("$.data.role").value("edit"));
        redeem(limitedToken).andExpect(jsonPath("$.data.role").value("edit"));
        changeLink(linkPath, owner, "view").andExpect(status().isOk());
        decision(existingGrant).andExpect(jsonPath("$.data.role").value("view"));
        db.update(
                "UPDATE DocumentShareLink SET 过期时间 = 0 WHERE 链接编号 = ?",
                limited.get("linkId").asString());
        redeem(limitedToken).andExpect(status().isForbidden());
        changeLink(linkPath, owner, "edit").andExpect(status().isNotFound());
        JsonNode link =
                data(
                        mvc.perform(
                                        post(links)
                                                .header(AUTH, owner)
                                                .contentType("application/json")
                                                .content("{\"role\":\"edit\"}"))
                                .andExpect(status().isCreated()));
        String token = link.get("token").asString();
        long start = System.currentTimeMillis();
        JsonNode result = data(redeem(token).andExpect(status().isOk()));
        String grant = result.get("documentToken").asString();
        long issuedAt =
                Instant.parse(result.get("expiresAt").asString())
                        .minus(Duration.ofMinutes(20))
                        .toEpochMilli();
        assertTrue(issuedAt >= start && issuedAt <= System.currentTimeMillis());
        String path = "/api/file/" + documentId;
        mvc.perform(get(path).header(AUTH, reader).header(TOKEN, token))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).header(AUTH, reader).header(TOKEN, grant))
                .andExpect(jsonPath("$.data.role").value("edit"));
        String other =
                files.create(users.me(owner).getUserId(), "Other", "spreadsheet").getDocumentId();
        mvc.perform(get("/api/file/" + other).header(AUTH, reader).header(TOKEN, grant))
                .andExpect(status().isForbidden());
        String account = "other-" + documentId;
        users.register(account, "example123", null);
        String otherAuth = "Bearer " + users.login(account, "example123").getAccessToken();
        mvc.perform(get(path).header(AUTH, otherAuth).header(TOKEN, grant))
                .andExpect(status().isForbidden());
        mvc.perform(post(authorize).header(AUTH, reader).header(TOKEN, grant))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(authorize).header(SERVICE, "test-service"))
                .andExpect(status().isUnauthorized());
        decision(grant)
                .andExpect(jsonPath("$.data.role").value("edit"))
                .andExpect(jsonPath("$.data.userId").value(readerId));
        add(users.me(reader).getAccount(), "view").andExpect(status().isCreated());
        decision(grant).andExpect(jsonPath("$.data.role").value("view"));
        mvc.perform(delete(members + "/" + readerId).header(AUTH, owner))
                .andExpect(status().isOk());
        mvc.perform(delete(path).header(AUTH, owner)).andExpect(status().isOk());
        decision(grant).andExpect(status().isNotFound());
        mvc.perform(post(path + "/restore").header(AUTH, owner)).andExpect(status().isOk());
        decision(grant).andExpect(jsonPath("$.data.role").value("edit"));
        db.update("UPDATE DocumentGrant SET 过期时间 = 0 WHERE 用户编号 = ?", readerId);
        decision(grant).andExpect(status().isForbidden());
        String renewed = data(redeem(token)).get("documentToken").asString();
        mvc.perform(delete(links + "/" + link.get("linkId").asString()).header(AUTH, owner))
                .andExpect(status().isOk());
        mvc.perform(get(links).header(AUTH, owner)).andExpect(jsonPath("$.data").isEmpty());
        decision(renewed).andExpect(status().isForbidden());
        changeLink(links + "/" + link.get("linkId").asString(), owner, "view")
                .andExpect(status().isNotFound());
        redeem(token).andExpect(status().isForbidden());
    }

    private ResultActions add(String account, String role) throws Exception {
        return mvc.perform(
                post(members)
                        .header(AUTH, owner)
                        .contentType("application/json")
                        .content("{\"account\":\"%s\",\"role\":\"%s\"}".formatted(account, role)));
    }

    private ResultActions changeLink(String path, String auth, String role) throws Exception {
        return mvc.perform(
                put(path)
                        .header(AUTH, auth)
                        .contentType("application/json")
                        .content("{\"role\":\"%s\"}".formatted(role)));
    }

    private ResultActions redeem(String token) throws Exception {
        return mvc.perform(
                post(links + "/redeem")
                        .header(AUTH, reader)
                        .contentType("application/json")
                        .content("{\"token\":\"%s\"}".formatted(token)));
    }

    private ResultActions decision(String grant) throws Exception {
        return mvc.perform(
                post(authorize)
                        .header(AUTH, reader)
                        .header(SERVICE, "test-service")
                        .header(TOKEN, grant));
    }

    private JsonNode data(ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }
}
