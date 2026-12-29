package com.tms.owner.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tms.owner.dto.OwnerRequestDTO;
import com.tms.owner.dto.OwnerResponseDTO;
import com.tms.owner.enums.OwnerStatus;
import com.tms.owner.exception.DuplicateResourceException;
import com.tms.owner.exception.ResourceNotFoundException;
import com.tms.owner.service.OwnerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OwnerController.class)
class OwnerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OwnerService ownerService;

    @Test
    void createOwner_validPayload_returns201AndCorrelationHeader() throws Exception {
        OwnerRequestDTO request = buildValidRequest();
        OwnerResponseDTO response = buildResponse(1L, OwnerStatus.ACTIVE);

        when(ownerService.createOwner(any(OwnerRequestDTO.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/owners")
                        .header("X-Correlation-ID", "req-test-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-ID", "req-test-123"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.ownerCode").value("OWN-1234ABCD"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createOwner_invalidPayload_returns400WithStandardErrorBody() throws Exception {
        OwnerRequestDTO invalid = OwnerRequestDTO.builder()
                .ownerName("")
                .email("not-an-email")
                .phone("123")
                .address("ab")
                .city("")
                .state("")
                .pincode("5600")
                .build();

        mockMvc.perform(post("/api/v1/owners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/owners"));
    }

    @Test
    void createOwner_duplicateEmail_returns409Conflict() throws Exception {
        when(ownerService.createOwner(any(OwnerRequestDTO.class)))
                .thenThrow(new DuplicateResourceException("An owner with this email address already exists"));

        mockMvc.perform(post("/api/v1/owners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/api/v1/owners"));
    }

    @Test
    void getOwnerById_notFound_returns404() throws Exception {
        when(ownerService.getOwnerById(99L))
                .thenThrow(new ResourceNotFoundException("Owner not found with id: 99"));

        mockMvc.perform(get("/api/v1/owners/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Owner not found with id: 99"))
                .andExpect(jsonPath("$.path").value("/api/v1/owners/99"));
    }

    @Test
    void updateOwnerStatus_invalidEnum_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/owners/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELETED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/v1/owners/1/status"));
    }

    @Test
    void searchOwners_validKeyword_returns200() throws Exception {
        when(ownerService.searchOwners(eq("rajesh"), eq(0), eq(10), eq("ownerName"), eq("asc")))
                .thenReturn(new PageImpl<>(List.of(buildResponse(1L, OwnerStatus.ACTIVE))));

        mockMvc.perform(get("/api/v1/owners/search").param("keyword", "rajesh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    private OwnerRequestDTO buildValidRequest() {
        return OwnerRequestDTO.builder()
                .ownerName("Rajesh Transport")
                .email("ops@rajeshtransport.com")
                .phone("+919876543210")
                .address("Plot 42, Industrial Area")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560058")
                .build();
    }

    private OwnerResponseDTO buildResponse(Long id, OwnerStatus status) {
        return OwnerResponseDTO.builder()
                .id(id)
                .ownerCode("OWN-1234ABCD")
                .ownerName("Rajesh Transport")
                .email("ops@rajeshtransport.com")
                .phone("+919876543210")
                .address("Plot 42, Industrial Area")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560058")
                .status(status)
                .createdAt(LocalDateTime.of(2026, 12, 19, 6, 30))
                .updatedAt(LocalDateTime.of(2026, 12, 19, 6, 30))
                .build();
    }
}
