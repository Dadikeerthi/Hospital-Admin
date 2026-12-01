package com.hospital.admin.controller;

import com.hospital.admin.service.HospitalClinicalDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class HospitalClinicalDataControllerTest {

    private HospitalClinicalDataService clinicalDataService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        clinicalDataService = mock(HospitalClinicalDataService.class);
        mockMvc = standaloneSetup(new HospitalClinicalDataController(clinicalDataService)).build();
    }

    @Test
    void consultationListAcceptsFiltersAndPaginationInPostBody() throws Exception {
        when(clinicalDataService.listConsultations("Demo Doctor", "Demo Patient", 2, 25))
                .thenReturn(List.of());

        mockMvc.perform(post("/api/v1/hospital-admin/hospitals/consultations/list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "doctorName": "Demo Doctor",
                                  "patientName": "Demo Patient",
                                  "page": 2,
                                  "size": 25
                                }
                                """))
                .andExpect(status().isOk());

        verify(clinicalDataService).listConsultations("Demo Doctor", "Demo Patient", 2, 25);
    }

    @Test
    void consultationListRetainsDefaultPaginationWhenBodyOmitsValues() throws Exception {
        when(clinicalDataService.listConsultations(null, null, 0, 50)).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/hospital-admin/hospitals/consultations/list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        verify(clinicalDataService).listConsultations(null, null, 0, 50);
    }
}