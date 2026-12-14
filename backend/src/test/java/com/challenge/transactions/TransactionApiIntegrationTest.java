package com.challenge.transactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.challenge.transactions.domain.TransactionType;
import com.challenge.transactions.repository.TransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionApiIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired TransactionRepository repository;
    @Autowired ObjectMapper objectMapper;

    private JsonNode list(String query) throws Exception {
        MvcResult r = mockMvc.perform(get("/api/suppliers/1001/transactions" + query))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    @Test
    void defaultPageReturnsAtMostTenWithFilterAccurateTotals() throws Exception {
        JsonNode page = list("");
        assertThat(page.get("transactions").size()).isEqualTo(10);
        assertThat(page.get("totalElements").asLong()).isEqualTo(32);
        assertThat(page.get("totalPages").asInt()).isEqualTo(4);
        assertThat(page.get("hasNext").asBoolean()).isTrue();
        assertThat(page.get("size").asInt()).isEqualTo(10);
    }

    @Test
    void oversizedPageRequestIsClampedToTen() throws Exception {
        JsonNode page = list("?size=50");
        assertThat(page.get("transactions").size()).isEqualTo(10);
        assertThat(page.get("size").asInt()).isEqualTo(10);
    }

    @Test
    void pagesPartitionTheFullSetWithoutOverlapOrGaps() throws Exception {
        Set<String> ids = new HashSet<>();
        int total = 0;
        for (int p = 0; p < 4; p++) {
            JsonNode page = list("?page=" + p + "&size=10");
            page.get("transactions").forEach(t -> ids.add(t.get("id").asText()));
            total += page.get("transactions").size();
        }
        assertThat(total).isEqualTo(32);
        assertThat(ids).hasSize(32);
        JsonNode last = list("?page=3&size=10");
        assertThat(last.get("transactions").size()).isEqualTo(2);
        assertThat(last.get("hasNext").asBoolean()).isFalse();
    }

    @Test
    void typeFilterTotalsReflectTheFilterNotTheWholeTable() throws Exception {
        // Seed: 4 PAYOUT rows out of 32.
        mockMvc.perform(get("/api/suppliers/1001/transactions?type=PAYOUT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.transactions.length()").value(4));
    }

    @Test
    void webhookCollisionAcrossTypesCreatesTwoRows() throws Exception {
        String body = """
                {"transactionType":"%s","supplierId":2002,"sourceId":"999","referenceId":"r1",
                 "reference":"R","description":"d","status":"%s","currency":"EUR",
                 "amount":10.00,"netAmount":10.00,"feeAmount":0,"taxAmount":0,
                 "paymentMethod":"CARD","fulfilmentDate":"2026-01-01","payAtVenue":false,"newCustomer":false}
                """;
        mockMvc.perform(post("/api/webhooks/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("ORDER", "COMPLETED"))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/webhooks/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("PAYOUT", "PAID"))).andExpect(status().isCreated());

        assertThat(repository.findBySourceIdAndTransactionType("999", TransactionType.ORDER)).isPresent();
        assertThat(repository.findBySourceIdAndTransactionType("999", TransactionType.PAYOUT)).isPresent();

        // Same-type repeat updates in place: still exactly one ORDER row for sourceId 999.
        mockMvc.perform(post("/api/webhooks/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("ORDER", "REFUNDED"))).andExpect(status().isCreated());
        assertThat(repository.findBySourceIdAndTransactionType("999", TransactionType.ORDER))
                .get().extracting(t -> t.getStatus().name()).isEqualTo("REFUNDED");
    }
}
