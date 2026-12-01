package com.hospital.admin.controller;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControllerHttpMethodTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
            AuthController.class,
            HealthController.class,
            HospitalBlockDateController.class,
            HospitalClinicalDataController.class,
            HospitalDashboardController.class,
            HospitalRegistrationController.class,
            PlatformAdminDoctorApprovalController.class);

    @Test
    void everyApplicationControllerEndpointUsesPost() {
        for (Class<?> controller : CONTROLLERS) {
            List<Method> endpoints = Arrays.stream(controller.getDeclaredMethods())
                    .filter(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
                    .toList();

            assertTrue(!endpoints.isEmpty(), controller.getSimpleName() + " should expose endpoint mappings");
            for (Method endpoint : endpoints) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(endpoint, RequestMapping.class);
                assertNotNull(mapping, endpoint.getName() + " should have an HTTP mapping");
                assertArrayEquals(new RequestMethod[]{RequestMethod.POST}, mapping.method(),
                        controller.getSimpleName() + "." + endpoint.getName() + " must use POST");
                assertTrue(Arrays.stream(endpoint.getParameterAnnotations())
                                .flatMap(Arrays::stream)
                                .noneMatch(annotation -> annotation.annotationType() == RequestParam.class),
                        controller.getSimpleName() + "." + endpoint.getName()
                                + " must receive retrieval and filter values in request DTOs");
            }
        }
    }

    @Test
    void blockDateListUsesDistinctPostPathFromCreateOperation() throws NoSuchMethodException {
        Method listBlockedDates = HospitalBlockDateController.class
                .getDeclaredMethod("listBlockedDates", Long.class);
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(listBlockedDates, RequestMapping.class);

        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/{associationId}/list"}, mapping.path());
        assertArrayEquals(new RequestMethod[]{RequestMethod.POST}, mapping.method());
    }

    @Test
    void postEndpointsUseExplicitActionPaths() throws NoSuchMethodException {
        assertPath(HospitalBlockDateController.class, "listEligibleDoctors", "/doctors/list");
        assertPath(HospitalBlockDateController.class, "addBlockedDate", "/{associationId}/add");
        assertPath(HospitalBlockDateController.class, "removeBlockedDate",
                "/{associationId}/{blockDateId}/remove");
        assertPath(HospitalClinicalDataController.class, "listConsultations", "/consultations/list");
        assertPath(HospitalClinicalDataController.class, "getConsultation",
                "/consultations/{appointmentId}/details");
        assertPath(HospitalClinicalDataController.class, "getPrescriptions",
                "/consultations/{appointmentId}/prescriptions/list");
        assertPath(HospitalDashboardController.class, "getDashboard", "/summary");
        assertPath(HospitalDashboardController.class, "renewLicense", "/license/renew");
        assertPath(HospitalDashboardController.class, "addDoctor", "/doctors/add");
        assertPath(HospitalDashboardController.class, "listDoctors", "/doctors/list");
        assertPath(HospitalDashboardController.class, "updateDoctorProfile",
                "/doctors/{associationId}/update");
        assertPath(HospitalDashboardController.class, "lookupDoctor", "/doctors/lookup");
        assertPath(HospitalRegistrationController.class, "registerHospital", "/registrations/add");
        assertPath(HospitalRegistrationController.class, "listHospitalTypes", "/hospital-types/list");
        assertPath(PlatformAdminDoctorApprovalController.class, "getPendingApprovals", "/pending/list");
        assertPath(PlatformAdminDoctorApprovalController.class, "approveDoctor", "/{doctorProfileId}/approve");
        assertPath(PlatformAdminDoctorApprovalController.class, "rejectDoctor", "/{doctorProfileId}/reject");
    }

    private void assertPath(Class<?> controller, String methodName, String expectedPath)
            throws NoSuchMethodException {
        Method endpoint = Arrays.stream(controller.getDeclaredMethods())
                .filter(method -> method.getName().equals(methodName))
                .findFirst()
                .orElseThrow(NoSuchMethodException::new);
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(endpoint, RequestMapping.class);

        assertNotNull(mapping);
        assertArrayEquals(new String[]{expectedPath}, mapping.path(),
                controller.getSimpleName() + "." + methodName + " should use an action-based path");
    }
}