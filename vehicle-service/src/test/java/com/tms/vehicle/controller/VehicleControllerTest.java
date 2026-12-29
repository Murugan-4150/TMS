package com.tms.vehicle.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tms.vehicle.dto.VehicleEligibilityDTO;
import com.tms.vehicle.dto.VehicleRequestDTO;
import com.tms.vehicle.dto.VehicleResponseDTO;
import com.tms.vehicle.enums.FuelType;
import com.tms.vehicle.enums.VehicleCategory;
import com.tms.vehicle.enums.VehicleStatus;
import com.tms.vehicle.exception.ServiceUnavailableException;
import com.tms.vehicle.service.VehicleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VehicleController.class)
class VehicleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private VehicleService vehicleService;

    @Test
    void createVehicle_validRequest_returns201AndLocation() throws Exception {
        VehicleRequestDTO req = buildValidRequest();
        VehicleResponseDTO res = new VehicleResponseDTO(
                1L, "VEH-1234ABCD", "KA01AB1234", 1L,
                VehicleCategory.TRUCK, "Tata Prima 5530.S", FuelType.DIESEL, new BigDecimal("28.50"),
                LocalDate.of(2028, 1, 10), LocalDate.of(2028, 1, 10), LocalDate.of(2027, 6, 10),
                VehicleStatus.AVAILABLE,
                LocalDateTime.of(2026, 12, 23, 14, 0), LocalDateTime.of(2026, 12, 23, 14, 0)
        );
        when(vehicleService.createVehicle(any(VehicleRequestDTO.class))).thenReturn(res);

        mockMvc.perform(post("/api/v1/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.vehicleCode").value("VEH-1234ABCD"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void createVehicle_ownerServiceDown_returns503() throws Exception {
        when(vehicleService.createVehicle(any(VehicleRequestDTO.class)))
                .thenThrow(new ServiceUnavailableException("Owner service is currently unavailable. Please try again later"));

        mockMvc.perform(post("/api/v1/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidRequest())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void createVehicle_invalidPayload_returns400() throws Exception {
        VehicleRequestDTO invalid = new VehicleRequestDTO("", -1L, null, "", null, BigDecimal.ZERO, null, null, null);

        mockMvc.perform(post("/api/v1/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updateStatus_invalidEnum_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/vehicles/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCRAPPED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void checkEligibility_returns200() throws Exception {
        when(vehicleService.checkEligibility(1L))
                .thenReturn(new VehicleEligibilityDTO(1L, VehicleStatus.AVAILABLE, true, List.of()));

        mockMvc.perform(get("/api/v1/vehicles/1/eligibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true));
    }

    private VehicleRequestDTO buildValidRequest() {
        return new VehicleRequestDTO(
                "KA01AB1234", 1L, VehicleCategory.TRUCK, "Tata Prima 5530.S",
                FuelType.DIESEL, new BigDecimal("28.50"),
                LocalDate.of(2028, 1, 10), LocalDate.of(2028, 1, 10), LocalDate.of(2027, 6, 10)
        );
    }
}
