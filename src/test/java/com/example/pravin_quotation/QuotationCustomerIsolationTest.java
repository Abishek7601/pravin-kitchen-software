package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationCustomerIsolationTest {

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRepository quotationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WorkCategoryRepository workCategoryRepository;

    @Autowired
    private DivisionRepository divisionRepository;

    @Autowired
    private MaterialRepository materialRepository;

    private Branch branch;
    private User admin;
    private User employee;
    private Authentication empAuth;
    private Customer sharedCustomer;
    private WorkCategory category;
    private Division division;
    private Material material;

    @BeforeEach
    void setUp() {
        long ts = System.nanoTime();

        branch = new Branch();
        branch.setName("Isolation Branch " + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        admin = new User();
        admin.setName("Admin Isolation");
        admin.setEmail("admin-iso-" + ts + "@test.com");
        admin.setPassword("pass");
        admin.setRole(Role.SUPER_ADMIN);
        admin.setBranch(branch);
        admin.setActive(true);
        admin = userRepository.save(admin);

        employee = new User();
        employee.setName("Emp Isolation");
        employee.setEmail("emp-iso-" + ts + "@test.com");
        employee.setPassword("pass");
        employee.setRole(Role.EMPLOYEE);
        employee.setBranch(branch);
        employee.setActive(true);
        employee = userRepository.save(employee);

        empAuth = new UsernamePasswordAuthenticationToken(
                employee.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        sharedCustomer = new Customer();
        sharedCustomer.setName("Arun Kumar");
        sharedCustomer.setPhone("9876543210");
        sharedCustomer.setEmail("arun@example.com");
        sharedCustomer.setAddress("Nagercoil");
        sharedCustomer.setBranch(branch);
        sharedCustomer.setActive(true);
        sharedCustomer = customerRepository.save(sharedCustomer);

        category = new WorkCategory();
        category.setName("Iso Cat " + ts);
        category.setActive(true);
        category = workCategoryRepository.save(category);

        division = new Division();
        division.setName("Iso Div " + ts);
        division.setWorkCategory(category);
        division.setActive(true);
        division = divisionRepository.save(division);

        material = new Material();
        material.setName("Iso Plywood");
        material.setUnit("Sq.ft");
        material.setMeasurementType(MeasurementType.SQFT);
        material.setFormula("(L + W) × H");
        material.setRate(new BigDecimal("1000.00"));
        material.setPricingGrade(PricingMode.PREMIUM);
        material.setDivision(division);
        material.setActive(true);
        material = materialRepository.save(material);
    }

    private AdminQuotationBuilderService.BuilderRequest buildReq(
            Long quotationId, Long customerId, String name, String phone, String email, String address) {
        AdminQuotationBuilderService.SizeRequest size = new AdminQuotationBuilderService.SizeRequest(
                new BigDecimal("10"), new BigDecimal("12"), new BigDecimal("8"), null);
        AdminQuotationBuilderService.ItemRequest item = new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, material.getId(), null, null,
                "Work", "Spec", List.of(size), MeasurementType.SQFT, BigDecimal.ONE, null, new BigDecimal("1000.00"));
        AdminQuotationBuilderService.RoomRequest room = new AdminQuotationBuilderService.RoomRequest(
                "Ground Floor", "1", "Desc", List.of(item));
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId,
                new AdminQuotationBuilderService.CustomerRequest(customerId, name, phone, email, address),
                branch.getId(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2027, 12, 14),
                PricingMode.PREMIUM,
                "Req", "Notes",
                List.of(room),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                true);
    }

    @Test
    @DisplayName("Admin: Editing customer on one of three quotations only updates that quotation's customer")
    void testEditingCustomerOnOneOfThreeQuotationsDoesNotAffectOthers() {
        Quotation q1 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), admin.getEmail());
        Quotation q2 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), admin.getEmail());
        Quotation q3 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), admin.getEmail());

        // Edit customer details only on Q1
        Quotation editedQ1 = builderService.save(buildReq(q1.getId(), sharedCustomer.getId(),
                "Vijay Sethu", "9123456789", "vijay@example.com", "Madurai"), admin.getEmail());

        Quotation reloadedQ1 = quotationRepository.findById(editedQ1.getId()).orElseThrow();
        Quotation reloadedQ2 = quotationRepository.findById(q2.getId()).orElseThrow();
        Quotation reloadedQ3 = quotationRepository.findById(q3.getId()).orElseThrow();

        assertEquals("Vijay Sethu", reloadedQ1.getCustomer().getName());
        assertEquals("9123456789", reloadedQ1.getCustomer().getPhone());
        assertEquals("Madurai", reloadedQ1.getCustomer().getAddress());
        assertNotEquals(sharedCustomer.getId(), reloadedQ1.getCustomer().getId(),
                "Edited quotation must get its own isolated customer record");

        assertEquals(sharedCustomer.getId(), reloadedQ2.getCustomer().getId());
        assertEquals("Arun Kumar", reloadedQ2.getCustomer().getName());
        assertEquals("9876543210", reloadedQ2.getCustomer().getPhone());

        assertEquals(sharedCustomer.getId(), reloadedQ3.getCustomer().getId());
        assertEquals("Arun Kumar", reloadedQ3.getCustomer().getName());
        assertEquals("Nagercoil", reloadedQ3.getCustomer().getAddress());

        // Subsequent edit on Q1 updates Q1's own customer in place without affecting Q2/Q3
        Long isolatedId = reloadedQ1.getCustomer().getId();
        Quotation editedQ1Again = builderService.save(buildReq(q1.getId(), isolatedId,
                "Vijay Updated", "9123456789", "vijay@example.com", "Chennai"), admin.getEmail());
        assertEquals(isolatedId, editedQ1Again.getCustomer().getId());
        assertEquals("Vijay Updated", editedQ1Again.getCustomer().getName());
        assertEquals("Arun Kumar", quotationRepository.findById(q2.getId()).orElseThrow().getCustomer().getName());
        assertEquals("Arun Kumar", quotationRepository.findById(q3.getId()).orElseThrow().getCustomer().getName());
    }

    @Test
    @DisplayName("Employee & New Quotation: Editing customer on one quotation or creating with changed name isolates customer")
    void testEmployeeLegacyEndpointsAndNewQuotationWithEditedCustomer() {
        Quotation q1 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), employee.getEmail());
        Quotation q2 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), employee.getEmail());

        // Creating a third quotation with sharedCustomer.id selected but a different name creates its own customer
        Quotation q3 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Suresh Raina", "9876543210", "arun@example.com", "Nagercoil"), employee.getEmail());
        assertEquals("Suresh Raina", q3.getCustomer().getName());
        assertNotEquals(sharedCustomer.getId(), q3.getCustomer().getId());

        // Employee updateBuilderCustomer on Q1 isolates Q1 without mutating Q2
        employeeQuotationController.updateBuilderCustomer(
                q1.getId(), sharedCustomer.getId(), "Karthik Emp", "9876500000", "karthik@example.com", "Trichy",
                LocalDate.now().toString(), null, "Req", "Notes", empAuth);

        Quotation reloadedQ1 = quotationRepository.findById(q1.getId()).orElseThrow();
        Quotation reloadedQ2 = quotationRepository.findById(q2.getId()).orElseThrow();

        assertEquals("Karthik Emp", reloadedQ1.getCustomer().getName());
        assertNotEquals(sharedCustomer.getId(), reloadedQ1.getCustomer().getId());
        assertEquals(sharedCustomer.getId(), reloadedQ2.getCustomer().getId());
        assertEquals("Arun Kumar", reloadedQ2.getCustomer().getName());

        // Employee saveAndFinishBuilder on Q2 (still sharing with original customer if another existed)
        Quotation q4 = builderService.save(buildReq(null, sharedCustomer.getId(),
                "Arun Kumar", "9876543210", "arun@example.com", "Nagercoil"), employee.getEmail());
        employeeQuotationController.saveAndFinishBuilder(
                q4.getId(), "Mani Ratnam", "9876543210", "arun@example.com", "Coimbatore",
                LocalDate.now().toString(), null, "Req", "Notes", empAuth, new RedirectAttributesModelMap());

        assertEquals("Mani Ratnam", quotationRepository.findById(q4.getId()).orElseThrow().getCustomer().getName());
        assertEquals("Arun Kumar", quotationRepository.findById(q2.getId()).orElseThrow().getCustomer().getName());
    }
}
