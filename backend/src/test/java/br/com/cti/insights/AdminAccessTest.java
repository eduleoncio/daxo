package br.com.cti.insights;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin_access_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@daxo.com.br",
        "app.admin.initial-password=admin123"
})
@AutoConfigureMockMvc
class AdminAccessTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void apenasAdminCadastraConsultores() throws Exception {
        String novoConsultor = "{\"nome\":\"Consultor Teste\",\"email\":\"teste@daxo.com.br\",\"senha\":\"teste1234\"}";

        mvc.perform(post("/consultores").contentType(MediaType.APPLICATION_JSON).content(novoConsultor))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(novoConsultor))
                .andExpect(status().isUnauthorized());

        String respostaAdmin = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@daxo.com.br\",\"senha\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();
        String tokenAdmin = json.readTree(respostaAdmin).get("token").asText();

        mvc.perform(post("/consultores").header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON).content(novoConsultor))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("USER"))
                .andExpect(jsonPath("$.senha").doesNotExist());

        mvc.perform(get("/consultores").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'teste@daxo.com.br')]").isNotEmpty());

        String respostaUsuario = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"teste@daxo.com.br\",\"senha\":\"teste1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("USER"))
                .andReturn().getResponse().getContentAsString();
        String tokenUsuario = json.readTree(respostaUsuario).get("token").asText();

        mvc.perform(post("/consultores").header("Authorization", "Bearer " + tokenUsuario)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outro\",\"email\":\"outro@daxo.com.br\",\"senha\":\"outro1234\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/consultores").header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());
    }
}
