package com.tms.driver.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tms.driver.dto.DriverEligibilityDTO;
import com.tms.driver.dto.DriverRequestDTO;
import com.tms.driver.dto.DriverResponseDTO;
import com.tms.driver.enums.DriverAvailability;
import com.tms.driver.exception.ResourceNotFoundException;
import com.tms.driver.service.DriverService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(DriverController.class)
class DriverControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DriverService driverService;

    @Test
    void createDriver_validRequest_returns201AndLocation() throws Exception {
        DriverRequestDTO req = new DriverRequestDTO(
                "Ravi Kumar", "ravi@tms.com", "+919876543210",
                "KA01-20200012345", "HMV",
                LocalDate.of(2020, 1, 10), LocalDate.of(2030, 1, 10),
                "docs/drivers/ravi.pdf"
        );
        DriverResponseDTO res = new DriverResponseDTO(
                1L, "DRV-1234ABCD", "Ravi Kumar", "ravi@tms.com", "+919876543210",
                "KA01-20200012345", "HMV",
                LocalDate.of(2020, 1, 10), LocalDate.of(2030, 1, 10),
                DriverAvailability.AVAILABLE, "docs/drivers/ravi.pdf",
                LocalDateTime.of(2026, 12, 23, 7, 0), LocalDateTime.of(2026, 12, 23, 7, 0)
        );
        when(driverService.createDriver(any(DriverRequestDTO.class))).thenReturn(res);

        mockMvc.perform(post("/api/v1/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.driverCode").value("DRV-1234ABCD"))
                .andExpect(jsonPath("$.availability").value("AVAILABLE"));
    }

    @Test
    void createDriver_invalidPayload_returns400() throws Exception {
        DriverRequestDTO invalid = new DriverRequestDTO("", "bad-email", "123", "x", "", null, null, null);

        mockMvc.perform(post("/api/v1/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/v1/drivers"));
    }

    @Test
    void getDriverById_notFound_returns404() throws Exception {
        when(driverService.getDriverById(99L)).thenThrow(new ResourceNotFoundException("Driver not found with id: 99"));

        mockMvc.perform(get("/api/v1/drivers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateAvailability_invalidEnum_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/drivers/1/availability")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availability\":\"DELETED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void checkEligibility_returns200() throws Exception {
        when(driverService.checkEligibility(1L))
                .thenReturn(new DriverEligibilityDTO(1L, DriverAvailability.AVAILABLE, true, List.of()));

        mockMvc.perform(get("/api/v1/drivers/1/eligibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true));
    }
}
