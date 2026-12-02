package de.campusshop.dispatch.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.campusshop.dispatch.model.ShipmentItem;
import de.campusshop.dispatch.model.ShipmentState;
import de.campusshop.dispatch.repository.ManifestArchive;
import de.campusshop.dispatch.repository.ShipmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Drives the whole API in-process with the {@code inmemory} profile (in-memory S3 and DynamoDB
 * replacements) and simulated tariffs, so no Docker is needed.
 */
@SpringBootTest(properties = "tariff-service.mode=simulation")
@ActiveProfiles("inmemory")
@AutoConfigureMockMvc
class ShipmentApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ShipmentRepository shipments;
    @Autowired
    private ManifestArchive archive;

    @Nested
    @DisplayName("C/A/D — Selected-requirement workflow")
    class SelectedRequirementWorkflow {

        @DisplayName("C/A/D — register, retrieve, list and delete")
        @Test
        void registerReadListAndDelete() throws Exception {
            String carrier = UUID.randomUUID().toString();
            String manifestNo = UUID.randomUUID().toString();
            byte[] raw = manifestJson(manifestNo, carrier).getBytes(StandardCharsets.UTF_8);

            MvcResult registered = mvc.perform(post("/dispatch/manifests")
                            .contentType(MediaType.APPLICATION_JSON).content(raw))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.manifestNo").value(manifestNo))
                    .andExpect(jsonPath("$.carrierId").value(carrier))
                    .andExpect(jsonPath("$.state").value("REGISTERED"))
                    .andExpect(jsonPath("$.parcelCount").value(2))
                    .andExpect(jsonPath("$.totalCharge").value(16.99))
                    .andExpect(jsonPath("$.parcels[0].parcelNo").value(1))
                    .andExpect(jsonPath("$.parcels[1].parcelNo").value(2))
                    .andExpect(jsonPath("$.parcels[0].charge").value(8.25))
                    .andExpect(jsonPath("$.parcels[1].charge").value(8.74))
                    .andExpect(jsonPath("$.parcels[0].rating").value("RATED"))
                    .andExpect(jsonPath("$.parcels[1].rating").value("RATED"))
                    .andReturn();
            JsonNode result = objectMapper.readTree(registered.getResponse().getContentAsByteArray());
            String ref = result.path("shipmentRef").asText();
            assertThat(UUID.fromString(ref).toString()).isEqualTo(ref);
            String key = "manifests/" + carrier + "/" + ref + ".json";
            assertThat(result.path("manifestKey").asText()).isEqualTo(key);

            assertThat(archive.fetch(key).orElseThrow()).containsExactly(raw);
            assertThat(shipments.get(ref)).contains(new ShipmentItem(ref, manifestNo, carrier,
                    LocalDate.parse("2026-11-20"), Instant.parse(result.path("registeredAt").asText()),
                    ShipmentState.REGISTERED, 2, new BigDecimal("16.99"), key));

            mvc.perform(get("/shipments/{ref}", ref)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.shipmentRef").value(ref))
                    .andExpect(jsonPath("$.manifestNo").value(manifestNo))
                    .andExpect(jsonPath("$.carrierId").value(carrier))
                    .andExpect(jsonPath("$.dispatchDate").value("2026-11-20"))
                    .andExpect(jsonPath("$.registeredAt").value(result.path("registeredAt").asText()))
                    .andExpect(jsonPath("$.state").value("REGISTERED"))
                    .andExpect(jsonPath("$.parcelCount").value(2))
                    .andExpect(jsonPath("$.totalCharge").value(16.99))
                    .andExpect(jsonPath("$.manifestKey").value(key))
                    .andExpect(jsonPath("$.parcels").doesNotExist());
            mvc.perform(get("/shipments/{ref}/manifest", ref)).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().bytes(raw));
            mvc.perform(get("/carriers/{carrier}/shipments", carrier)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].shipmentRef").value(ref))
                    .andExpect(jsonPath("$[0].manifestKey").value(key));

            mvc.perform(delete("/shipments/{ref}", ref)).andExpect(status().isNoContent())
                    .andExpect(content().string(""));
            assertThat(shipments.get(ref)).isEmpty();
            assertThat(archive.fetch(key)).isEmpty();
            mvc.perform(get("/shipments/{ref}", ref)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("SHIPMENT_NOT_FOUND"));
            mvc.perform(get("/shipments/{ref}/manifest", ref)).andExpect(status().isNotFound());
            mvc.perform(get("/carriers/{carrier}/shipments", carrier)).andExpect(status().isOk())
                    .andExpect(content().json("[]"));
        }
    }

    @Nested
    @DisplayName("O — Other project requirements")
    class OtherRequirements {

        @DisplayName("O9 — health endpoint")
        @Test
        void healthIsUp() throws Exception {
            mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }

        @DisplayName("O1 — reject invalid manifests")
        @Test
        void invalidManifestsAreRejected() throws Exception {
            for (String scenario : new String[]{"missing-carrier-id", "invalid-email", "empty-parcels",
                    "zero-weight", "negative-weight"}) {
                String manifestNo = UUID.randomUUID().toString();
                String carrierId = UUID.randomUUID().toString();
                ObjectNode body = (ObjectNode) objectMapper.readTree(manifestJson(manifestNo, carrierId));
                ObjectNode carrier = (ObjectNode) body.get("carrier");
                ObjectNode firstParcel = (ObjectNode) body.get("parcels").get(0);
                switch (scenario) {
                    case "missing-carrier-id" -> carrier.remove("carrierId");
                    case "invalid-email" -> carrier.put("contactEmail", "not-an-email");
                    case "empty-parcels" -> body.set("parcels", objectMapper.createArrayNode());
                    case "zero-weight" -> firstParcel.put("weightKg", 0);
                    case "negative-weight" -> firstParcel.put("weightKg", -1);
                    default -> throw new IllegalArgumentException(scenario);
                }

                mvc.perform(post("/dispatch/manifests").contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsBytes(body)))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                        .andExpect(jsonPath("$.path").value("/dispatch/manifests"))
                        .andExpect(jsonPath("$.occurredAt").exists());
                assertThat(shipments.manifestExists(manifestNo)).as(scenario).isFalse();
                assertThat(shipments.listByCarrier(carrierId)).as(scenario).isEmpty();
            }
        }

        @DisplayName("O2 — reject duplicate registration")
        @Test
        void duplicateManifestIsAConflict() throws Exception {
            String manifestNo = UUID.randomUUID().toString();
            String carrier = UUID.randomUUID().toString();
            byte[] raw = manifestJson(manifestNo, carrier).getBytes(StandardCharsets.UTF_8);
            MvcResult first = mvc.perform(post("/dispatch/manifests")
                            .contentType(MediaType.APPLICATION_JSON).content(raw))
                    .andExpect(status().isCreated()).andReturn();
            String ref = objectMapper.readTree(first.getResponse().getContentAsByteArray())
                    .path("shipmentRef").asText();

            mvc.perform(post("/dispatch/manifests").contentType(MediaType.APPLICATION_JSON).content(raw))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("DUPLICATE_MANIFEST"))
                    .andExpect(jsonPath("$.path").value("/dispatch/manifests"));
            assertThat(shipments.listByCarrier(carrier)).hasSize(1);
            ShipmentItem stored = shipments.get(ref).orElseThrow();
            assertThat(stored.manifestNo()).isEqualTo(manifestNo);
            assertThat(stored.totalCharge()).isEqualByComparingTo("16.99");
            assertThat(archive.fetch(stored.manifestKey()).orElseThrow()).containsExactly(raw);
        }
    }

    private String manifestJson(String manifestNo, String carrierId) {
        return """
                {
                  "manifestNo": "%s",
                  "carrier": {
                    "carrierId": "%s",
                    "name": "Campus Couriers",
                    "contactEmail": "ops@campus-couriers.example"
                  },
                  "dispatchDate": "2026-11-20",
                  "originWarehouse": "EDI-01",
                  "parcels": [
                    { "tariffCode": "TRF-1", "weightKg": 2.5 },
                    { "tariffCode": "TRF-2", "weightKg": 0.8 }
                  ],
                  "carrierInternalNotes": "preserve  these spaces"
                }
                """.formatted(manifestNo, carrierId);
    }
}
