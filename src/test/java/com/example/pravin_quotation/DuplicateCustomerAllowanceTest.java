package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.CustomerController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
import com.example.pravin_quotation.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class DuplicateCustomerAllowanceTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerController customerController;

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRepository quotationRepository;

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
    private User adminUser;
    private User employeeUser;
    private Authentication adminAuth;
    private Authentication empAuth;
    private WorkCategory category;
    private Division division;
    private Material material;

    @BeforeEach
    void setUp() {
        long ts = System.currentTimeMillis();

        branch = new Branch();
        branch.setName("DupBranch-" + ts);
        branch.setBranchAddress("Marthandam");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        adminUser = new User();
        adminUser.setName("DupAdmin " + ts);
        adminUser.setEmail("dupadmin_" + ts + "@test.com");
        adminUser.setPassword("secret");
        adminUser.setRole(Role.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        employeeUser = new User();
        employeeUser.setName("DupEmp " + ts);
        employeeUser.setEmail("dupemp_" + ts + "@test.com");
        employeeUser.setPassword("secret");
        employeeUser.setRole(Role.EMPLOYEE);
        employeeUser.setBranch(branch);
        employeeUser.setActive(true);
        employeeUser = userRepository.save(employeeUser);

        adminAuth = new UsernamePasswordAuthenticationToken(
                adminUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));
        empAuth = new UsernamePasswordAuthenticationToken(
                employeeUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        category = new WorkCategory();
        category.setName("Kitchen " + ts);
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        division = new Division();
        division.setName("Base Unit " + ts);
        division.setWorkCategory(category);
        division.setActive(true);
        division.setDisplayOrder(1);
        division = divisionRepository.save(division);

        material = new Material();
        material.setName("MARINE PLY TEST");
        material.setDivision(division);
        material.setPricingGrade(PricingMode.PREMIUM);
        material.setRate(new BigDecimal("1500.00"));
        material.setMeasurementType(MeasurementType.SQFT);
        material.setFormula("(L + W) × H");
        material.setUnit("Sq.ft");
        material.setActive(true);
        material = materialRepository.save(material);
    }

    @Test
    @DisplayName("Admin customer management allows creating and updating multiple customers with identical name, phone, email, and address")
    void testAdminAllowsDuplicateCustomersAndSafeQueries() {
        String phone = "7092191231";
        String email = "abin@gmail.com";

        Customer c1 = customerService.createCustomer("Abin", email, phone, "Marthandam", branch.getId());
        Customer c2 = customerService.createCustomer("Abin", email, phone, "Marthandam", branch.getId());
        String redirect = customerController.saveCustomer("Abin", email, phone, "Marthandam", branch.getId());
        assertEquals("redirect:/admin/customers", redirect);

        assertNotNull(c1.getId());
        assertNotNull(c2.getId());
        assertNotEquals(c1.getId(), c2.getId());

        // Repository lookups must return all duplicates safely without NonUniqueResultException
        List<Customer> byPhone = customerRepository.findByPhone(phone);
        List<Customer> byEmail = customerRepository.findByEmailIgnoreCase("ABIN@GMAIL.COM");
        assertTrue(byPhone.size() >= 3);
        assertTrue(byEmail.size() >= 3);

        // Update customer with different details back to identical duplicate details must succeed
        Customer other = customerService.createCustomer("Different Name", "other@test.com", "9998887776", "Nagercoil", branch.getId());
        Customer updated = customerService.updateCustomer(other.getId(), "Abin", email, phone, "Marthandam", branch.getId());
        assertEquals(other.getId(), updated.getId());
        assertEquals(phone, updated.getPhone());
        assertEquals(email, updated.getEmail());
    }

    @Test
    @DisplayName("Admin Quotation Builder creates separate customer IDs for identical details and maintains linkage on edit/reopen")
    @SuppressWarnings("unchecked")
    void testAdminQuotationCreationForIdenticalCustomersAndReopen() {
        AdminQuotationBuilderService.BuilderRequest req1 = buildNewQuotationRequest(
                null, null, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "Ground Floor");
        ResponseEntity<?> autoSave1 = adminBuilderController.autoSave(req1, adminAuth);
        assertEquals(200, autoSave1.getStatusCode().value());
        Map<String, Object> body1 = (Map<String, Object>) autoSave1.getBody();
        assertNotNull(body1);
        Long q1Id = ((Number) body1.get("quotationId")).longValue();
        Long p1Id = body1.get("parentId") != null ? ((Number) body1.get("parentId")).longValue() : q1Id;
        Long c1Id = ((Number) body1.get("customerId")).longValue();

        // Create second quotation with exact same customer details (no customerId passed)
        AdminQuotationBuilderService.BuilderRequest req2 = buildNewQuotationRequest(
                null, null, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "1st Floor");
        Quotation q2 = builderService.save(req2, adminUser.getEmail());
        Long q2Id = q2.getId();
        Long p2Id = q2.getParent() != null ? q2.getParent().getId() : q2Id;
        Long c2Id = q2.getCustomer().getId();

        assertNotNull(c1Id);
        assertNotNull(c2Id);
        assertNotEquals(c1Id, c2Id, "Each quotation for newly entered customer details must create a separate customer record");

        // Edit Q1 (auto-save/save with quotationId set) even with 2 identical customers in DB -> must NOT throw NonUniqueResultException
        AdminQuotationBuilderService.BuilderRequest editQ1 = buildNewQuotationRequest(
                q1Id, c1Id, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "Ground Floor");
        Quotation editedQ1 = builderService.save(editQ1, adminUser.getEmail());
        assertEquals(c1Id, editedQ1.getCustomer().getId());

        // Reopen both quotations and verify each points to its own customer ID
        Map<String, Object> load1 = (Map<String, Object>) adminBuilderController.loadQuotation(p1Id, null).getBody();
        Map<String, Object> load2 = (Map<String, Object>) adminBuilderController.loadQuotation(p2Id, null).getBody();
        assertNotNull(load1);
        assertNotNull(load2);
        assertEquals(c1Id, ((Number) load1.get("customerId")).longValue());
        assertEquals(c2Id, ((Number) load2.get("customerId")).longValue());

        // Selecting an existing customer by ID must reuse that exact customer ID
        AdminQuotationBuilderService.BuilderRequest reqExisting = buildNewQuotationRequest(
                null, c1Id, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "2nd Floor");
        Quotation q3 = builderService.save(reqExisting, adminUser.getEmail());
        assertEquals(c1Id, q3.getCustomer().getId());
    }

    @Test
    @DisplayName("Employee Quotation Creation and Edit allow multiple identical customers without NonUniqueResultException")
    @SuppressWarnings("unchecked")
    void testEmployeeQuotationCreationAndEditForIdenticalCustomers() {
        // 1. Create two separate customers via Employee Quotation Builder with identical details
        AdminQuotationBuilderService.BuilderRequest req1 = buildNewQuotationRequest(
                null, null, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "Ground Floor");
        ResponseEntity<?> empSave1 = employeeQuotationController.autoSaveBuilderQuotation(req1, empAuth);
        assertEquals(200, empSave1.getStatusCode().value());
        Map<String, Object> body1 = (Map<String, Object>) empSave1.getBody();
        assertNotNull(body1);
        Long q1Id = ((Number) body1.get("quotationId")).longValue();
        Long p1Id = body1.get("parentId") != null ? ((Number) body1.get("parentId")).longValue() : q1Id;
        Long c1Id = ((Number) body1.get("customerId")).longValue();

        AdminQuotationBuilderService.BuilderRequest req2 = buildNewQuotationRequest(
                null, null, "Abin", "7092191231", "abin@gmail.com", "Marthandam", "1st Floor");
        ResponseEntity<?> empSave2 = employeeQuotationController.autoSaveBuilderQuotation(req2, empAuth);
        assertEquals(200, empSave2.getStatusCode().value());
        Map<String, Object> body2 = (Map<String, Object>) empSave2.getBody();
        assertNotNull(body2);
        Long q2Id = ((Number) body2.get("quotationId")).longValue();
        Long p2Id = body2.get("parentId") != null ? ((Number) body2.get("parentId")).longValue() : q2Id;
        Long c2Id = ((Number) body2.get("customerId")).longValue();

        assertNotEquals(c1Id, c2Id, "Employee must get separate customer records when creating quotations with identical details");

        // 2. Edit via Employee legacy updateBuilderCustomer & saveAndFinishBuilder while duplicate records exist
        String updateRedirect = employeeQuotationController.updateBuilderCustomer(
                q1Id, c1Id, "Abin", "7092191231", "abin@gmail.com", "Marthandam",
                LocalDate.now().toString(), null, "Req 1", "Note 1", empAuth);
        assertTrue(updateRedirect.contains("saved=customer"));

        String finishRedirect = employeeQuotationController.saveAndFinishBuilder(
                q2Id, "Abin", "7092191231", "abin@gmail.com", "Marthandam",
                LocalDate.now().toString(), null, "Req 2", "Note 2", empAuth, new RedirectAttributesModelMap());
        assertTrue(finishRedirect.contains("/employee/quotations/view/"));

        // 3. Reopen both quotations via Employee builderLoadQuotation -> verify exact customer IDs preserved
        Map<String, Object> empLoad1 = (Map<String, Object>) employeeQuotationController.builderLoadQuotation(p1Id, null, empAuth).getBody();
        Map<String, Object> empLoad2 = (Map<String, Object>) employeeQuotationController.builderLoadQuotation(p2Id, null, empAuth).getBody();
        assertNotNull(empLoad1);
        assertNotNull(empLoad2);
        assertEquals(c1Id, ((Number) empLoad1.get("customerId")).longValue());
        assertEquals(c2Id, ((Number) empLoad2.get("customerId")).longValue());

        // Also confirm quotation entities in DB point to their respective customers
        assertEquals(c1Id, quotationRepository.findById(q1Id).orElseThrow().getCustomer().getId());
        assertEquals(c2Id, quotationRepository.findById(q2Id).orElseThrow().getCustomer().getId());
    }

    private AdminQuotationBuilderService.BuilderRequest buildNewQuotationRequest(
            Long quotationId,
            Long customerId,
            String customerName,
            String phone,
            String email,
            String address,
            String floor) {
        AdminQuotationBuilderService.CustomerRequest custReq =
                new AdminQuotationBuilderService.CustomerRequest(customerId, customerName, phone, email, address);
        AdminQuotationBuilderService.ItemRequest itemReq = new AdminQuotationBuilderService.ItemRequest(
                category.getId(),
                division.getId(),
                null,
                material.getId(),
                material.getName(),
                null,
                null,
                null,
                null,
                List.of(new AdminQuotationBuilderService.SizeRequest(
                        new BigDecimal("40"), new BigDecimal("20"), new BigDecimal("24"), null)),
                MeasurementType.SQFT,
                BigDecimal.ONE,
                null,
                new BigDecimal("1500.00"),
                null,
                PricingMode.PREMIUM,
                material.getId(),
                PricingMode.PREMIUM,
                material.getName(),
                null,
                0
        );
        AdminQuotationBuilderService.RoomRequest roomReq =
                new AdminQuotationBuilderService.RoomRequest(floor, "1", null, List.of(itemReq));
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId, custReq, branch.getId(), LocalDate.now(), PricingMode.PREMIUM, null, null, List.of(roomReq));
    }
}
