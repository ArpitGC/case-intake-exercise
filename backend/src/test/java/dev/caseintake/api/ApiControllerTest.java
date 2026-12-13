package dev.caseintake.api;

import dev.caseintake.TestRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiControllerTest {

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void repo(DynamicPropertyRegistry registry) throws Exception {
        Path reviewState = Files.createTempDirectory("review-state");
        registry.add("app.root", () -> TestRepo.root().toString());
        registry.add("app.review-state", reviewState::toString);
    }

    @Test
    void servesTheCatalog() throws Exception {
        mvc.perform(get("/api/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catalog_version").value(TestRepo.catalog().version()))
                .andExpect(jsonPath("$.fields.length()").value(TestRepo.catalog().fields().size()));
    }

    @Test
    void listsDocumentsWithTitlesCaseCountsAndFlags() throws Exception {
        mvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("D01"))
                .andExpect(jsonPath("$[0].title").isNotEmpty())
                .andExpect(jsonPath("$[0].caseCount").isNumber())
                .andExpect(jsonPath("$[0].flags").isArray());
    }

    @Test
    void servesTextAndExtraction() throws Exception {
        mvc.perform(get("/api/documents/D01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").isNotEmpty())
                .andExpect(jsonPath("$.extraction.document_id").value("D01"));
    }

    @Test
    void unknownDocumentIs404() throws Exception {
        mvc.perform(get("/api/documents/NOPE")).andExpect(status().isNotFound());
    }

    @Test
    void reviewDecisionsAreValidatedAgainstTheCatalog() throws Exception {
        String field = TestRepo.catalog().fields().get(0).id();
        String url = "/api/documents/D01/cases/0/fields/" + field;
        mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"accepted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("accepted"));
        mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"edited\",\"value\":12345}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"shrug\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"reset\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/api/documents/D01/cases/0/fields/no_such_field").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"accepted\"}"))
                .andExpect(status().isNotFound());
    }
}
