package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationBuilderGradeSyncTest {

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
    private CustomerRepository customerRepository;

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

    @Autowired
    private ITemplateEngine templateEngine;

    private Branch branch;
    private User adminUser;
    private User empUser;
    private Authentication empAuth;
    private Customer customer;
    private WorkCategory category;
    private Division division;
    private Material matPrem;
    private Material matMid;
    private Material matEcon;

    @BeforeEach
    void setUp() {
        long ts = System.currentTimeMillis();

        branch = new Branch();
        branch.setName("SyncGradeBranch-" + ts);
        branch.setBranchAddress("Marthandam");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        adminUser = new User();
        adminUser.setName("SyncAdmin " + ts);
        adminUser.setEmail("sync_admin_" + ts + "@test.com");
        adminUser.setPassword("secret");
        adminUser.setRole(Role.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        empUser = new User();
        empUser.setName("SyncEmp " + ts);
        empUser.setEmail("sync_emp_" + ts + "@test.com");
        empUser.setPassword("secret");
        empUser.setRole(Role.EMPLOYEE);
        empUser.setBranch(branch);
        empUser.setActive(true);
        empUser = userRepository.save(empUser);
        empAuth = new UsernamePasswordAuthenticationToken(
                empUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        customer = new Customer();
        customer.setName("Sync Customer");
        customer.setPhone("9888777666");
        customer.setEmail("sync_cust_" + ts + "@test.com");
        customer.setAddress("Marthandam");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        category = new WorkCategory();
        category.setName("Modular Kitchen " + ts);
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        division = new Division();
        division.setName("Base Cabinet " + ts);
        division.setWorkCategory(category);
        division.setActive(true);
        division.setDisplayOrder(1);
        division = divisionRepository.save(division);

        matPrem = saveMaterial("MARINE PLY BOX", PricingMode.PREMIUM, new BigDecimal("2000.00"), 1);
        matMid = saveMaterial("MARINE PLY BOX", PricingMode.MIDDLE, new BigDecimal("1500.00"), 1);
        matEcon = saveMaterial("MDF BOARD BOX", PricingMode.ECONOMY, new BigDecimal("1000.00"), 1);
    }

    @Test
    @DisplayName("Admin and Employee Quotation Builders synchronize top Pricing Mode and Quote Summary Grade bidirectionally")
    void testTemplatesSynchronizePricingModeAndQuoteGrade() throws Exception {
        String adminSource = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        String empSource = Files.readString(Path.of("src/main/resources/templates/employee/quotation-builder.html"));

        for (String content : List.of(adminSource, empSource)) {
            assertTrue(content.contains("function syncGradeControlsUI(grade)"),
                    "Builder must define shared syncGradeControlsUI helper");
            assertTrue(content.contains("async function switchUnifiedGrade(newGrade)"),
                    "Builder must define unified switchUnifiedGrade handler");
            assertTrue(content.contains("document.querySelectorAll('input[name=\"pricingMode\"]').forEach(r => r.addEventListener('change', () => {\r\n            switchUnifiedGrade(r.value);\r\n        }));")
                            || content.contains("document.querySelectorAll('input[name=\"pricingMode\"]').forEach(r => r.addEventListener('change', () => {\n            switchUnifiedGrade(r.value);\n        }));"),
                    "Top pricingMode radio listener must invoke switchUnifiedGrade");
            assertTrue(content.contains("document.querySelectorAll('input[name=\"summaryPricingMode\"]').forEach(r => r.addEventListener('change', () => {\r\n            switchUnifiedGrade(r.value);\r\n        }));")
                            || content.contains("document.querySelectorAll('input[name=\"summaryPricingMode\"]').forEach(r => r.addEventListener('change', () => {\n            switchUnifiedGrade(r.value);\n        }));"),
                    "Bottom summaryPricingMode radio listener must invoke switchUnifiedGrade");
            assertTrue(content.contains("const loadedGrade = data.selectedGrade || data.pricingMode || getFirstConfiguredGrade();"),
                    "loadQuotationData must resolve and sync loaded grade into both controls");
        }

        // Render both templates through Thymeleaf to confirm valid compilation
        ExtendedModelMap adminModel = new ExtendedModelMap();
        assertEquals("admin/quotation-builder", adminBuilderController.builder(branch.getId(), adminModel));
        String adminRendered = renderTemplate("admin/quotation-builder", adminModel);
        assertTrue(adminRendered.contains("switchUnifiedGrade"));

        ExtendedModelMap empModel = new ExtendedModelMap();
        assertEquals("employee/quotation-builder", employeeQuotationController.builder(null, branch.getId(), empAuth, empModel));
        String empRendered = renderTemplate("employee/quotation-builder", empModel);
        assertTrue(empRendered.contains("switchUnifiedGrade"));
    }

    @Test
    @DisplayName("Switching grades across Premium, Middle, and Economy updates materials/rates cleanly and persists selected grade on save & reload")
    @SuppressWarnings("unchecked")
    void testBidirectionalGradeSwitchSaveAndReload() {
        AdminQuotationBuilderService.ItemRequest premItemReq = new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, matPrem.getId(), matPrem.getName(),
                null, null, null, null,
                List.of(new AdminQuotationBuilderService.SizeRequest(new BigDecimal("24"), new BigDecimal("24"), new BigDecimal("12"), null)),
                MeasurementType.SQFT, BigDecimal.ONE, null, new BigDecimal("2000.00"), null,
                PricingMode.PREMIUM, matPrem.getId(), PricingMode.PREMIUM, matPrem.getName(), null, 0
        );
        AdminQuotationBuilderService.RoomRequest roomReq =
                new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(premItemReq));

        // Save in PREMIUM (as Admin)
        Quotation saved = builderService.save(new AdminQuotationBuilderService.BuilderRequest(
                null,
                new AdminQuotationBuilderService.CustomerRequest(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(), LocalDate.now(), PricingMode.PREMIUM, null, null, List.of(roomReq)),
                adminUser.getEmail());

        // Save in PREMIUM (as Employee)
        Quotation empSaved = builderService.save(new AdminQuotationBuilderService.BuilderRequest(
                null,
                new AdminQuotationBuilderService.CustomerRequest(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(), LocalDate.now(), PricingMode.PREMIUM, null, null, List.of(roomReq)),
                empUser.getEmail());

        // Switch PREMIUM -> ECONOMY -> MIDDLE via switch-grade
        ResponseEntity<?> econResp = adminBuilderController.switchGrade(
                new AdminQuotationBuilderService.SwitchGradeRequest(branch.getId(), PricingMode.ECONOMY, List.of(roomReq)));
        assertEquals(200, econResp.getStatusCode().value());
        AdminQuotationBuilderService.SwitchGradeResponse econBody =
                (AdminQuotationBuilderService.SwitchGradeResponse) econResp.getBody();
        assertNotNull(econBody);
        AdminQuotationBuilderService.SwitchGradeItemResponse econItem = econBody.rooms().get(0).items().get(0);
        assertEquals("MDF BOARD BOX", econItem.materialName());
        assertEquals(0, new BigDecimal("1000.00").compareTo(econItem.rate()));

        ResponseEntity<?> midResp = adminBuilderController.switchGrade(
                new AdminQuotationBuilderService.SwitchGradeRequest(branch.getId(), PricingMode.MIDDLE, List.of(roomReq)));
        assertEquals(200, midResp.getStatusCode().value());
        AdminQuotationBuilderService.SwitchGradeResponse midBody =
                (AdminQuotationBuilderService.SwitchGradeResponse) midResp.getBody();
        assertNotNull(midBody);
        AdminQuotationBuilderService.SwitchGradeItemResponse midItem = midBody.rooms().get(0).items().get(0);
        assertEquals("MARINE PLY BOX", midItem.materialName());
        assertEquals(0, new BigDecimal("1500.00").compareTo(midItem.rate()));

        // Persist switched MIDDLE item for both Admin and Employee quotations and confirm reload returns pricingMode = MIDDLE
        AdminQuotationBuilderService.ItemRequest switchedMidReq = new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, midItem.materialId(), midItem.materialName(),
                null, null, null, null,
                List.of(new AdminQuotationBuilderService.SizeRequest(new BigDecimal("24"), new BigDecimal("24"), new BigDecimal("12"), null)),
                MeasurementType.SQFT, BigDecimal.ONE, null, midItem.rate(), null,
                PricingMode.MIDDLE, matPrem.getId(), PricingMode.PREMIUM, matPrem.getName(), null, 0
        );
        Quotation adminResaved = builderService.save(new AdminQuotationBuilderService.BuilderRequest(
                saved.getId(),
                new AdminQuotationBuilderService.CustomerRequest(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(), LocalDate.now(), PricingMode.MIDDLE, null, null,
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(switchedMidReq)))),
                adminUser.getEmail());

        Quotation empResaved = builderService.save(new AdminQuotationBuilderService.BuilderRequest(
                empSaved.getId(),
                new AdminQuotationBuilderService.CustomerRequest(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(), LocalDate.now(), PricingMode.MIDDLE, null, null,
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(switchedMidReq)))),
                empUser.getEmail());

        for (ResponseEntity<?> loadResp : List.of(
                adminBuilderController.loadQuotation(adminResaved.getId(), null),
                employeeQuotationController.builderLoadQuotation(empResaved.getId(), null, empAuth))) {
            Map<String, Object> body = (Map<String, Object>) loadResp.getBody();
            assertNotNull(body);
            assertEquals("MIDDLE", body.get("pricingMode"));
            List<Map<String, Object>> loadedRooms = (List<Map<String, Object>>) body.get("rooms");
            assertEquals(1, loadedRooms.size());
            assertEquals(1, ((List<?>) loadedRooms.get(0).get("items")).size());
        }

        assertNotNull(matMid);
        assertNotNull(matEcon);
    }

    private Material saveMaterial(String name, PricingMode grade, BigDecimal rate, int order) {
        Material m = new Material();
        m.setName(name);
        m.setDivision(division);
        m.setPricingGrade(grade);
        m.setMeasurementType(MeasurementType.SQFT);
        m.setUnit("Sq.ft");
        m.setFormula("(L + W) × H");
        m.setRate(rate);
        m.setActive(true);
        m.setDisplayOrder(order);
        m = materialRepository.save(m);

        MaterialOption opt = new MaterialOption();
        opt.setName(name);
        opt.setMaterial(m);
        opt.setActive(true);
        opt.setDisplayOrder(1);
        opt = materialOptionRepository.save(opt);

        Pricing p = new Pricing();
        p.setMaterialOption(opt);
        p.setPricingMode(grade);
        p.setRate(rate);
        p.setFormula("(L + W) × H");
        p.setUnit("SQFT");
        p = pricingRepository.save(p);

        DistrictPricing dp = new DistrictPricing();
        dp.setBranch(branch);
        dp.setPricing(p);
        dp.setRate(rate);
        dp.setActive(true);
        districtPricingRepository.save(dp);

        return m;
    }

    private String renderTemplate(String templateName, ExtendedModelMap model) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var servletApp = JakartaServletWebApplication.buildApplication(request.getServletContext());
        var webExchange = servletApp.buildExchange(request, response);
        WebContext context = new WebContext(webExchange, request.getLocale(), model.asMap());
        return templateEngine.process(templateName, context);
    }
}
