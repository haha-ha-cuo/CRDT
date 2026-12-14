package com.crdtsever;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:documents;MODE=MySQL")
@Sql({"file:../sql/setup/user.sql", "file:../sql/setup/document.sql"})
class DocumentTests {
    private static final String BASE = "/api/file";
    private static final String AUTH = "Authorization";
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void documentLifecycle(@Autowired WebApplicationContext context, @Autowired JdbcTemplate db)
            throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String owner = register(mvc, "owner");
        String member = register(mvc, "member");
        mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE).header(AUTH, owner).param("page", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        String response =
                mvc.perform(
                                post(BASE)
                                        .header(AUTH, owner)
                                        .contentType("application/json")
                                        .content(
                                                "{\"title\":\" Budget 100% \",\"type\":\"spreadsheet\"}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.data.title").value("Budget 100%"))
                        .andExpect(jsonPath("$.data.role").value("owner"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String id = mapper.readTree(response).at("/data/documentId").asString();
        String path = BASE + "/" + id;
        mvc.perform(get(BASE).header(AUTH, owner).param("scope", "mine").param("keyword", "budget"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(20))
                .andExpect(jsonPath("$.data.items[0].documentId").value(id))
                .andExpect(jsonPath("$.data.items[0].role").value("owner"));
        mvc.perform(get(BASE).header(AUTH, member)).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get(path).header(AUTH, member)).andExpect(status().isForbidden());
        mvc.perform(
                        post("/api/admin/" + id + "/members")
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content("{\"account\":\"member\",\"role\":\"edit\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get(BASE).header(AUTH, member).param("scope", "shared"))
                .andExpect(jsonPath("$.data.items[0].role").value("edit"));
        mvc.perform(delete(path).header(AUTH, member)).andExpect(status().isForbidden());
        mvc.perform(delete(path + "/permanent").header(AUTH, owner))
                .andExpect(status().isConflict());
        mvc.perform(
                        patch(path)
                                .header(AUTH, owner)
                                .contentType("application/json")
                                .content("{\"title\":\"Report\"}"))
                .andExpect(jsonPath("$.data.title").value("Report"));
        mvc.perform(delete(path).header(AUTH, owner)).andExpect(status().isOk());
        mvc.perform(get(path).header(AUTH, member)).andExpect(status().isNotFound());
        mvc.perform(get(BASE).header(AUTH, owner).param("scope", "trash"))
                .andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(post(path + "/restore").header(AUTH, owner)).andExpect(status().isOk());
        mvc.perform(get(path).header(AUTH, member))
                .andExpect(jsonPath("$.data.role").value("edit"));
        mvc.perform(delete(path).header(AUTH, owner)).andExpect(status().isOk());
        mvc.perform(delete(path + "/permanent").header(AUTH, owner)).andExpect(status().isOk());
        mvc.perform(get(path).header(AUTH, owner)).andExpect(status().isNotFound());
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM DocumentMember WHERE 文档编号 = ?", Integer.class, id));
    }

    private String register(MockMvc mvc, String account) throws Exception {
        String body =
                """
				{"account":"%s","password":"example123"}
				"""
                        .formatted(account);
        mvc.perform(post("/api/user/register").contentType("application/json").content(body))
                .andExpect(status().isCreated());
        String response =
                mvc.perform(post("/api/user/login").contentType("application/json").content(body))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return "Bearer " + mapper.readTree(response).at("/data/accessToken").asString();
    }
}
