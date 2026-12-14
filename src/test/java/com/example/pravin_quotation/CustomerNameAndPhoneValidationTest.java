package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.CustomerController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
import com.example.pravin_quotation.service.CustomerService;
import com.example.pravin_quotation.util.CustomerValidationUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
public class CustomerNameAndPhoneValidationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerController customerController;

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private AdminQuotationBuilderService builderService;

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

    @Autowired
    private MaterialOptionRepository materialOptionRepository;

    @Autowired
    private PricingRepository pricingRepository;

    @Autowired
    private DistrictPricingRepository districtPricingRepository;

    private MockMvc mockMvc;
    private Branch branch;
    private User adminUser;
    private User empUser;
    private WorkCategory category;
    private Division division;
    private Material material;
    private Authentication adminAuth;
    private Authentication empAuth;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        branch = new Branch();
        branch.setName("ValBranch-" + System.nanoTime());
        branch.setActive(true);
        branch = branchRepository.save(branch);

        adminUser = new User();
        adminUser.setName("Validation Admin");
        adminUser.setEmail("val.admin." + System.nanoTime() + "@test.com");
        adminUser.setPassword("secret");
        adminUser.setRole(Role.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        empUser = new User();
        empUser.setName("Validation Employee");
        empUser.setEmail("val.emp." + System.nanoTime() + "@test.com");
        empUser.setPassword("secret");
        empUser.setRole(Role.EMPLOYEE);
        empUser.setBranch(branch);
        empUser.setActive(true);
        empUser = userRepository.save(empUser);

        adminAuth = new UsernamePasswordAuthenticationToken(
                adminUser.getEmail(),
                "N/A",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );
        empAuth = new UsernamePasswordAuthenticationToken(
                empUser.getEmail(),
                "N/A",
                List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE"))
        );

        long ts = System.nanoTime();
        category = new WorkCategory();
        category.setName("ValCat " + ts);
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        division = new Division();
        division.setName("ValDiv " + ts);
        division.setWorkCategory(category);
        division.setActive(true);
        division.setDisplayOrder(1);
        division = divisionRepository.save(division);

        material = new Material();
        material.setName("VAL MATERIAL");
        material.setDivision(division);
        material.setPricingGrade(PricingMode.PREMIUM);
        material.setMeasurementType(MeasurementType.FILES);
        material.setUnit("Files");
        material.setRate(new BigDecimal("500.00"));
        material.setActive(true);
        material.setDisplayOrder(1);
        material = materialRepository.save(material);

        MaterialOption opt = new MaterialOption();
        opt.setName("VAL MATERIAL");
        opt.setMaterial(material);
        opt.setActive(true);
        opt.setDisplayOrder(1);
        opt = materialOptionRepository.save(opt);

        Pricing p = new Pricing();
        p.setMaterialOption(opt);
        p.setPricingMode(PricingMode.PREMIUM);
        p.setRate(new BigDecimal("500.00"));
        p.setUnit("FILES");
        p = pricingRepository.save(p);

        DistrictPricing dp = new DistrictPricing();
        dp.setBranch(branch);
        dp.setPricing(p);
        dp.setRate(new BigDecimal("500.00"));
        dp.setActive(true);
        districtPricingRepository.save(dp);
    }

    @Test
    @DisplayName("Validation utility accepts valid names and Indian mobile numbers and rejects invalid formats")
    void testCustomerValidationUtils() {
        // Valid Customer Names
        assertEquals("Abishek", CustomerValidationUtils.validateCustomerName("Abishek"));
        assertEquals("Abishek S R", CustomerValidationUtils.validateCustomerName("  Abishek S R  "));
        assertEquals("John David", CustomerValidationUtils.validateCustomerName("John David"));
        assertEquals("A. R. Rahman", CustomerValidationUtils.validateCustomerName("A. R. Rahman"));
        assertEquals("Anne-Marie O'Connor", CustomerValidationUtils.validateCustomerName("Anne-Marie O'Connor"));

        // Invalid Customer Names
        for (String invalidName : List.of("Abishek123", "12345", "Abishek@123", "Abishek#", "123Abishek", ".", "---", "", "   ")) {
            assertThrows(IllegalArgumentException.class,
                    () -> CustomerValidationUtils.validateCustomerName(invalidName),
                    "Expected name to fail validation: " + invalidName);
        }

        // Valid Indian Mobile Numbers
        for (String validPhone : List.of("9876543210", "6000000000", "7123456789", "8999999999")) {
            assertEquals(validPhone, CustomerValidationUtils.validateIndianMobileNumber(validPhone));
        }

        // Invalid Phone Numbers
        for (String invalidPhone : List.of("5123456789", "0123456789", "987654321", "98765432101", "98765abc10", "98765-43210", "abcdefghij", "", "   ")) {
            assertThrows(IllegalArgumentException.class,
                    () -> CustomerValidationUtils.validateIndianMobileNumber(invalidPhone),
                    "Expected phone to fail validation: " + invalidPhone);
        }
    }

    @Test
    @DisplayName("CustomerService and CustomerController enforce validation on create and update without persisting invalid records")
    void testAdminCustomerServiceAndControllerValidation() {
        long initialCount = customerRepository.count();

        // Invalid name in CustomerService create & createOrUpdateForQuotation
        assertThrows(IllegalArgumentException.class,
                () -> customerService.createCustomer("Abishek123", "a@test.com", "9876543210", "Nagercoil", branch.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> customerService.createOrUpdateForQuotation("Abishek@123", "a@test.com", "9876543210", "Nagercoil", branch.getId()));

        // Invalid phone in CustomerService
        assertThrows(IllegalArgumentException.class,
                () -> customerService.createCustomer("Abishek", "a@test.com", "5876543210", "Nagercoil", branch.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> customerService.createCustomer("Abishek", "a@test.com", "987654321", "Nagercoil", branch.getId()));

        // Controller returns form with errorMessage instead of saving or crashing
        ExtendedModelMap model = new ExtendedModelMap();
        String view = customerController.saveCustomer("Abishek123", "a@test.com", "9876543210", "Nagercoil", branch.getId(), model);
        assertEquals("admin/customer-form", view);
        assertNotNull(model.getAttribute("errorMessage"));
        assertEquals(initialCount, customerRepository.count());

        // Valid create succeeds
        Customer created = customerService.createCustomer("Abishek S R", "abishek@test.com", "9876543210", "Marthandam", branch.getId());
        assertNotNull(created.getId());
        assertEquals("Abishek S R", created.getName());
        assertEquals("9876543210", created.getPhone());

        // Invalid update fails cleanly via service & controller
        assertThrows(IllegalArgumentException.class,
                () -> customerService.updateCustomer(created.getId(), "12345", "abishek@test.com", "9876543210", "Marthandam", branch.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> customerService.updateCustomer(created.getId(), "Abishek S R", "abishek@test.com", "98765abc10", "Marthandam", branch.getId()));

        ExtendedModelMap updateModel = new ExtendedModelMap();
        String updateView = customerController.updateCustomer(
                created.getId(), "Abishek S R", "abishek@test.com", "4123456789", "Marthandam", branch.getId(), updateModel);
        assertEquals("admin/customer-form", updateView);
        assertNotNull(updateModel.getAttribute("errorMessage"));

        Customer persisted = customerRepository.findById(created.getId()).orElseThrow();
        assertEquals("Abishek S R", persisted.getName());
        assertEquals("9876543210", persisted.getPhone());
    }

    @Test
    @DisplayName("Admin and Employee Quotation Builders reject invalid Customer Name and Phone on create and edit while allowing valid inputs")
    void testAdminAndEmployeeBuilderValidation() {
        MockHttpServletRequest jsonReq = new MockHttpServletRequest();
        jsonReq.addHeader("Accept", "application/json");

        // 1. Admin invalid name & invalid phone rejected with 400
        Object adminBadNameResp = adminBuilderController.save(
                buildRequest(null, null, "Abishek@123", "9876543210"),
                jsonReq, adminAuth, new RedirectAttributesModelMap());
        assertTrue(adminBadNameResp instanceof ResponseEntity<?>);
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) adminBadNameResp).getStatusCode());

        Object adminBadPhoneResp = adminBuilderController.save(
                buildRequest(null, null, "Abishek S R", "5123456789"),
                jsonReq, adminAuth, new RedirectAttributesModelMap());
        assertTrue(adminBadPhoneResp instanceof ResponseEntity<?>);
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) adminBadPhoneResp).getStatusCode());

        // 2. Employee invalid name & invalid phone rejected with 400
        Object empBadNameResp = employeeQuotationController.saveBuilderQuotation(
                buildRequest(null, null, "12345", "9876543210"),
                jsonReq, empAuth, new RedirectAttributesModelMap());
        assertTrue(empBadNameResp instanceof ResponseEntity<?>);
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) empBadNameResp).getStatusCode());

        Object empBadPhoneResp = employeeQuotationController.saveBuilderQuotation(
                buildRequest(null, null, "John David", "987654321"),
                jsonReq, empAuth, new RedirectAttributesModelMap());
        assertTrue(empBadPhoneResp instanceof ResponseEntity<?>);
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) empBadPhoneResp).getStatusCode());

        // 3. Valid save works for Admin and Employee
        Object adminGoodResp = adminBuilderController.save(
                buildRequest(null, null, "Abishek S R", "9876543210"),
                jsonReq, adminAuth, new RedirectAttributesModelMap());
        assertTrue(adminGoodResp instanceof ResponseEntity<?>);
        ResponseEntity<?> adminOk = (ResponseEntity<?>) adminGoodResp;
        assertEquals(HttpStatus.OK, adminOk.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> adminBody = (Map<String, Object>) adminOk.getBody();
        Long adminQuoteId = ((Number) adminBody.get("quotationId")).longValue();
        Long adminCustId = ((Number) adminBody.get("customerId")).longValue();

        // 4. Editing existing Admin quotation with invalid name/phone must also be rejected
        Object adminEditBadPhone = adminBuilderController.save(
                buildRequest(adminQuoteId, adminCustId, "Abishek S R", "1234567890"),
                jsonReq, adminAuth, new RedirectAttributesModelMap());
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) adminEditBadPhone).getStatusCode());

        Object empGoodResp = employeeQuotationController.saveBuilderQuotation(
                buildRequest(null, null, "John David", "6789012345"),
                jsonReq, empAuth, new RedirectAttributesModelMap());
        assertEquals(HttpStatus.OK, ((ResponseEntity<?>) empGoodResp).getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> empBody = (Map<String, Object>) ((ResponseEntity<?>) empGoodResp).getBody();
        Long empQuoteId = ((Number) empBody.get("quotationId")).longValue();
        Long empCustId = ((Number) empBody.get("customerId")).longValue();

        // Editing existing Employee quotation with invalid name must be rejected
        Object empEditBadName = employeeQuotationController.saveBuilderQuotation(
                buildRequest(empQuoteId, empCustId, "John123", "6789012345"),
                jsonReq, empAuth, new RedirectAttributesModelMap());
        assertEquals(HttpStatus.BAD_REQUEST, ((ResponseEntity<?>) empEditBadName).getStatusCode());

        // 5. Legacy Employee quotation save rejects invalid input gracefully with flash error redirect
        RedirectAttributesModelMap redirectAttrs = new RedirectAttributesModelMap();
        String legacyRedirect = employeeQuotationController.saveQuotation(
                null, "Abishek123", "9876543210", null, "Test", null, null, null, null, null, empAuth, redirectAttrs);
        assertEquals("redirect:/employee/quotations/new", legacyRedirect);
        assertNotNull(redirectAttrs.getFlashAttributes().get("errorMessage"));

        // 6. Auto-save remains resilient if user has only entered partial digits so typing is never broken
        Quotation draft = builderService.autoSave(
                buildRequest(null, null, "Abishek", "98"), adminUser.getEmail());
        assertNotNull(draft.getId());
        assertNull(draft.getCustomer());
    }

    @Test
    @DisplayName("Admin and Employee HTML pages include strict customer validation script and HTML input constraints")
    void testRenderedTemplatesAndStaticValidationScript() throws Exception {
        String adminBuilderHtml = mockMvc.perform(get("/admin/quotations/builder")
                        .with(user(adminUser.getEmail()).roles("SUPER_ADMIN"))
                        .sessionAttr("OTP_VERIFIED", true))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(adminBuilderHtml.contains("/js/customer-validation.js"));
        assertTrue(adminBuilderHtml.contains("id=\"customerNameError\""));
        assertTrue(adminBuilderHtml.contains("id=\"customerPhoneError\""));
        assertTrue(adminBuilderHtml.contains("maxlength=\"10\""));
        assertTrue(adminBuilderHtml.contains("inputmode=\"numeric\""));
        assertTrue(adminBuilderHtml.contains("validateCustomerFormFields"));

        String empBuilderHtml = mockMvc.perform(get("/employee/quotations/new")
                        .with(user(empUser.getEmail()).roles("EMPLOYEE"))
                        .sessionAttr("OTP_VERIFIED", true))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(empBuilderHtml.contains("/js/customer-validation.js"));
        assertTrue(empBuilderHtml.contains("id=\"customerNameError\""));
        assertTrue(empBuilderHtml.contains("id=\"customerPhoneError\""));
        assertTrue(empBuilderHtml.contains("maxlength=\"10\""));
        assertTrue(empBuilderHtml.contains("inputmode=\"numeric\""));
        assertTrue(empBuilderHtml.contains("validateCustomerFormFields"));

        String adminCustFormHtml = mockMvc.perform(get("/admin/customers/new")
                        .with(user(adminUser.getEmail()).roles("SUPER_ADMIN"))
                        .sessionAttr("OTP_VERIFIED", true))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(adminCustFormHtml.contains("/js/customer-validation.js"));
        assertTrue(adminCustFormHtml.contains("id=\"nameError\""));
        assertTrue(adminCustFormHtml.contains("id=\"phoneError\""));
        assertTrue(adminCustFormHtml.contains("maxlength=\"10\""));
        assertTrue(adminCustFormHtml.contains("inputmode=\"numeric\""));
        assertTrue(adminCustFormHtml.contains("validateCustomerFormFields"));

        String empNewTemplate = Files.readString(Path.of("src/main/resources/templates/employee/quotation-new.html"));
        assertTrue(empNewTemplate.contains("customer-validation.js"));
        assertTrue(empNewTemplate.contains("id=\"customerNameError\""));
        assertTrue(empNewTemplate.contains("id=\"phoneError\""));
        assertTrue(empNewTemplate.contains("maxlength=\"10\""));
        assertTrue(empNewTemplate.contains("inputmode=\"numeric\""));
        assertTrue(empNewTemplate.contains("validateCustomerFormFields"));

        String jsContent = Files.readString(Path.of("src/main/resources/static/js/customer-validation.js"));
        assertTrue(jsContent.contains("[6-9][0-9]{9}"));
        assertTrue(jsContent.contains("attachCustomerFieldValidation"));
    }

    private AdminQuotationBuilderService.BuilderRequest buildRequest(
            Long quotationId,
            Long customerId,
            String customerName,
            String phone) {
        AdminQuotationBuilderService.ItemRequest item = new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, material.getId(), material.getName(),
                null, null, null, null, List.of(),
                MeasurementType.FILES, BigDecimal.ONE, null, new BigDecimal("500.00"), null,
                PricingMode.PREMIUM, material.getId(), PricingMode.PREMIUM, material.getName(), null, 0
        );
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId,
                new AdminQuotationBuilderService.CustomerRequest(customerId, customerName, phone, "test@example.com", "Marthandam"),
                branch.getId(),
                LocalDate.now(),
                PricingMode.PREMIUM,
                "",
                "",
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(item)))
        );
    }
}
