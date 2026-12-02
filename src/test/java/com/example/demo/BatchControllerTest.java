package com.example.demo;

import com.example.demo.model.BatchStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class BatchControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void crudSellAndExpireFlowWorks() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productName": "Bread",
                                  "quantity": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value("Bread"))
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.status").value(BatchStatus.ACTIVE.value()))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long batchId = createdJson.get("id").asLong();

        mockMvc.perform(get("/batches/{id}", batchId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(batchId))
                .andExpect(jsonPath("$.quantity").value(10));

        mockMvc.perform(get("/batches").param("productName", "Bread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) batchId)));

        mockMvc.perform(post("/batches/{id}/sell", batchId).param("quantity", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(4))
                .andExpect(jsonPath("$.status").value(BatchStatus.ACTIVE.value()));

        mockMvc.perform(post("/batches/{id}/sell", batchId).param("quantity", "5"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/batches/{id}/sell", batchId).param("quantity", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$.status").value(BatchStatus.SOLD_OUT.value()));

        mockMvc.perform(get("/batches").param("productName", "Bread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) batchId))));

        mockMvc.perform(get("/batches/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void expireCheckExpiresShortLivedBatch() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productName": "Cheese",
                                  "quantity": 5,
                                  "ttlSeconds": 0
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        long batchId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/batches/expire-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiredCount").isNumber());

        mockMvc.perform(get("/batches/{id}", batchId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(BatchStatus.EXPIRED.value()))
                .andExpect(jsonPath("$.quantity").value(0));

        mockMvc.perform(post("/batches/{id}/sell", batchId).param("quantity", "1"))
                .andExpect(status().isConflict());
    }
}
