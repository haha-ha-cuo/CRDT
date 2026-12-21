package com.crdtsever;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.crdtsever.admin.api.AdminApi;
import com.crdtsever.file.api.DocumentApi;
import com.crdtsever.history.api.dto.HistoryAccess;
import com.crdtsever.history.service.HistoryService;
import com.crdtsever.user.api.UserApi;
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
            "spring.datasource.url=jdbc:h2:mem:history;MODE=MySQL",
            "crdt.admin.node-service-token=history-service"
        })
@Sql({
    "file:../sql/setup/user.sql",
    "file:../sql/setup/document.sql",
    "file:../sql/setup/admin.sql",
    "file:../sql/setup/history.sql"
})
class HistoryTests {
    private static final String AUTH = "Authorization";
    private static final String SERVICE = "X-Service-Token";
    private static final String KEY = "history-service";
    private static final String CELL = "AQEqACgBBWNlbGxzAkExAXcFaGVsbG8A";
    private static final String STYLE = "AQEqASgBBnN0eWxlcwJBMQF3BGJvbGQA";
    private static final String EDIT = "AQEqAqgqAAF3BWxhdGVyASoBAAE=";
    private MockMvc mvc;
    private String owner;
    private String ownerId;
    private String id;
    private String versions;
    private String internal;

    @BeforeEach
    void setup(
            @Autowired WebApplicationContext context,
            @Autowired UserApi users,
            @Autowired DocumentApi files) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String account = UUID.randomUUID().toString();
        ownerId = users.register(account, "example123", null).getUserId();
        owner = "Bearer " + users.login(account, "example123").getAccessToken();
        id = files.create(ownerId, "Sheet", "spreadsheet").getDocumentId();
        versions = "/api/history/" + id + "/versions";
        internal = "/api/history/internal/" + id;
    }

    @Test
    void restoresSnapshotAndPendingUpdatesWithBackup(
            @Autowired DocumentApi files, @Autowired JdbcTemplate db) throws Exception {
        latest().andExpect(jsonPath("$.data.throughSeq").value(0))
                .andExpect(jsonPath("$.data.snapshot").isEmpty());
        String empty = save(owner).get("versionId").asString();
        append("first", CELL, 0).andExpect(jsonPath("$.data.seq").value(1));
        append("first", CELL, 0).andExpect(jsonPath("$.data.seq").value(1));
        append("first", EDIT, 0).andExpect(status().isConflict());
        snapshot(2).andExpect(status().isConflict());
        snapshot(1).andExpect(status().isOk());
        append("format", STYLE, 0).andExpect(jsonPath("$.data.seq").value(2));
        String target = save(owner).get("versionId").asString();
        append("edit", EDIT, 0).andExpect(jsonPath("$.data.seq").value(3));
        mvc.perform(get(versions + "/" + target).header(AUTH, owner))
                .andExpect(jsonPath("$.data.snapshot.snapshot").value(CELL))
                .andExpect(jsonPath("$.data.updates.length()").value(1))
                .andExpect(jsonPath("$.data.updates[0].update").value(STYLE));
        JsonNode result = data(restore(target, owner).andExpect(status().isOk()));
        assertEquals(4, result.get("generation").asLong());
        assertEquals(5, result.get("latestSeq").asLong());
        latest().andExpect(jsonPath("$.data.throughSeq").value(4))
                .andExpect(jsonPath("$.data.snapshot").value(CELL));
        updates(3).andExpect(status().isConflict());
        updates(4)
                .andExpect(jsonPath("$.data.items[0].update").value(STYLE))
                .andExpect(jsonPath("$.data.items[0].seq").value(5));
        append("late", EDIT, 0).andExpect(status().isConflict());
        append("new", EDIT, 4).andExpect(jsonPath("$.data.seq").value(6));
        String backup = result.get("backupVersionId").asString();
        mvc.perform(get(versions + "/" + backup).header(AUTH, owner))
                .andExpect(jsonPath("$.data.version.name").value("恢复前备份"))
                .andExpect(jsonPath("$.data.updates[1].update").value(EDIT));
        restore(empty, owner).andExpect(status().isOk());
        latest().andExpect(jsonPath("$.data.snapshot").isEmpty())
                .andExpect(jsonPath("$.data.generation").value(7));
        files.trash(id, ownerId);
        latest().andExpect(status().isNotFound());
        files.delete(id, ownerId);
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM DocumentSnapshot WHERE 文档编号 = ?", Integer.class, id));
    }

    @Test
    void staleTabCannotSaveOrRestoreAfterAnotherRestore() throws Exception {
        String versionId = save(owner).get("versionId").asString();
        String path = versions + "/" + versionId + "/restore";
        mvc.perform(post(path).param("generation", "0").header(AUTH, owner))
                .andExpect(status().isOk());
        mvc.perform(post(path).param("generation", "0").header(AUTH, owner))
                .andExpect(status().isConflict());
        mvc.perform(
                        post(versions)
                                .param("generation", "0")
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content("{\"name\":\"stale\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get(versions).header(AUTH, owner)).andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void failedRestoreRollsBackBackupAndSnapshot(
            @Autowired JdbcTemplate db, @Autowired HistoryService history) throws Exception {
        append("first", CELL, 0).andExpect(status().isOk());
        String target = save(owner).get("versionId").asString();
        db.update("DELETE FROM DocumentUpdate WHERE 文档编号 = ?", id);
        HistoryAccess access = new HistoryAccess(id, ownerId, null);
        assertThrows(IllegalStateException.class, () -> history.restore(access, target, 0L));
        assertEquals(1, history.versions(access, 1, 20).getTotal());
        assertEquals(0, history.latest(access).getSnapshot().getThroughSeq());
        assertEquals(0, history.latest(access).getGeneration());
    }

    @Test
    void checksServiceActorDocumentAndRole(
            @Autowired UserApi users, @Autowired AdminApi admin, @Autowired DocumentApi files)
            throws Exception {
        mvc.perform(get(internal + "/updates").header(AUTH, owner))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(internal + "/updates").header(SERVICE, KEY))
                .andExpect(status().isUnauthorized());
        append("broken", "%", 0).andExpect(status().isBadRequest());
        String account = UUID.randomUUID().toString();
        String userId = users.register(account, "example123", null).getUserId();
        String member = "Bearer " + users.login(account, "example123").getAccessToken();
        mvc.perform(get(versions).header(AUTH, member)).andExpect(status().isForbidden());
        admin.addMember(id, ownerId, account, "view");
        mvc.perform(get(versions).header(AUTH, member))
                .andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(
                        post(versions)
                                .header(AUTH, member)
                                .contentType("application/json")
                                .content("{\"name\":\"v1\"}"))
                .andExpect(status().isForbidden());
        admin.changeRole(id, ownerId, userId, "edit");
        String target = save(member).get("versionId").asString();
        mvc.perform(get(versions).header(AUTH, owner))
                .andExpect(
                        jsonPath("$.data.items[0].creatorNickname")
                                .value(users.me(member).getNickname()));
        restore(target, member).andExpect(status().isForbidden());
        String other = files.create(ownerId, "Other", "spreadsheet").getDocumentId();
        mvc.perform(get("/api/history/" + other + "/versions/" + target).header(AUTH, owner))
                .andExpect(status().isNotFound());
        mvc.perform(
                        post(internal + "/updates")
                                .header(SERVICE, KEY)
                                .header(AUTH, member)
                                .contentType("application/json")
                                .content(updateBody("fake", CELL, 0)))
                .andExpect(status().isForbidden());
    }

    @Test
    void guestWritesRequireLivePublicAccess(@Autowired DocumentApi files) throws Exception {
        String links = "/api/admin/" + id + "/share-links";
        String settings = links + "/current";
        mvc.perform(get(settings).header(AUTH, owner))
                .andExpect(jsonPath("$.data.scope").value("members"));
        JsonNode link = data(configure(settings, null, "anyone", "view", false));
        String linkId = link.get("linkId").asString();
        String token = link.get("token").asString();
        mvc.perform(get(settings).header(AUTH, owner))
                .andExpect(jsonPath("$.data.token").value(token));
        String body = "{\"token\":\"" + token + "\"}";
        JsonNode grant =
                data(
                        mvc.perform(
                                post(links + "/redeem")
                                        .contentType("application/json")
                                        .content(body)));
        String guest = grant.get("userId").asString();
        String credential = grant.get("documentToken").asString();
        String guestAuth = "Bearer guest";
        String header = "X-Document-Token";
        mvc.perform(get("/api/file/" + id).header(AUTH, guestAuth).header(header, credential))
                .andExpect(jsonPath("$.data.role").value("view"));
        String other = files.create(ownerId, "Other", "spreadsheet").getDocumentId();
        mvc.perform(get("/api/file/" + other).header(AUTH, guestAuth).header(header, credential))
                .andExpect(status().isForbidden());
        mvc.perform(get(versions).header(AUTH, guestAuth).header(header, credential))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(settings).header(AUTH, guestAuth).header(header, credential))
                .andExpect(status().isUnauthorized());
        var write =
                post(internal + "/updates")
                        .header(SERVICE, KEY)
                        .header(AUTH, guestAuth)
                        .header(header, credential)
                        .contentType("application/json")
                        .content(updateBody("guest", CELL, 0).replace(ownerId, guest));
        mvc.perform(write).andExpect(status().isForbidden());
        configure(settings, linkId, "anyone", "edit", false)
                .andExpect(jsonPath("$.data.token").value(token));
        mvc.perform(write).andExpect(jsonPath("$.data.seq").value(1));
        mvc.perform(write).andExpect(jsonPath("$.data.seq").value(1));
        String version = save(owner).get("versionId").asString();
        restore(version, owner).andExpect(status().isOk());
        configure(settings, linkId, "signedIn", "edit", false);
        mvc.perform(write).andExpect(status().isForbidden());
        mvc.perform(post(links + "/redeem").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        JsonNode rotated = data(configure(settings, linkId, "anyone", "edit", true));
        mvc.perform(post(links + "/redeem").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        configure(settings, rotated.get("linkId").asString(), "members", "view", false)
                .andExpect(jsonPath("$.data.scope").value("members"));
        mvc.perform(
                        post(links + "/redeem")
                                .contentType("application/json")
                                .content(body.replace(token, rotated.get("token").asString())))
                .andExpect(status().isForbidden());
    }

    private ResultActions configure(
            String path, String linkId, String scope, String role, boolean reset) throws Exception {
        return mvc.perform(
                        put(path)
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content(
                                        """
                {"linkId":%s,"scope":"%s","role":"%s","reset":%s}
                """
                                                .formatted(
                                                        linkId == null
                                                                ? "null"
                                                                : "\"" + linkId + "\"",
                                                        scope,
                                                        role,
                                                        reset)))
                .andExpect(status().isOk());
    }

    private ResultActions latest() throws Exception {
        return mvc.perform(
                get(internal + "/snapshots/latest").header(AUTH, owner).header(SERVICE, KEY));
    }

    private ResultActions updates(int after) throws Exception {
        return mvc.perform(
                get(internal + "/updates")
                        .param("afterSeq", String.valueOf(after))
                        .header(AUTH, owner)
                        .header(SERVICE, KEY));
    }

    private ResultActions snapshot(int seq) throws Exception {
        return mvc.perform(
                post(internal + "/snapshots")
                        .header(AUTH, owner)
                        .header(SERVICE, KEY)
                        .contentType("application/json")
                        .content(
                                """
						{"throughSeq":%d,"encodingVersion":1,"snapshot":"%s"}
						"""
                                        .formatted(seq, CELL)));
    }

    private JsonNode save(String auth) throws Exception {
        return data(
                mvc.perform(
                                post(versions)
                                        .header(AUTH, auth)
                                        .contentType("application/json")
                                        .content("{\"name\":\"v1\"}"))
                        .andExpect(status().isCreated()));
    }

    private ResultActions restore(String versionId, String auth) throws Exception {
        return mvc.perform(post(versions + "/" + versionId + "/restore").header(AUTH, auth));
    }

    private ResultActions append(String key, String update, long generation) throws Exception {
        return mvc.perform(
                post(internal + "/updates")
                        .header(AUTH, owner)
                        .header(SERVICE, KEY)
                        .contentType("application/json")
                        .content(updateBody(key, update, generation)));
    }

    private String updateBody(String key, String update, long generation) {
        return """
				{"updateId":"%s","userId":"%s","update":"%s","generation":%d}
				"""
                .formatted(key, ownerId, update, generation);
    }

    private JsonNode data(ResultActions result) throws Exception {
        return new ObjectMapper()
                .readTree(result.andReturn().getResponse().getContentAsString())
                .get("data");
    }
}
