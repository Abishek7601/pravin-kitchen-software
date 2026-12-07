package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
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
public class QuotationBuilderMaterialDisplayTest {

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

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

    @Test
    @DisplayName("Admin and Employee Quotation Builder templates remove grade badges next to material names while preserving specs and grade subtotals")
    void testBuilderTemplatesRemoveGradeLabelsNextToMaterialNames() throws Exception {
        String adminSource = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        String empSource = Files.readString(Path.of("src/main/resources/templates/employee/quotation-builder.html"));

        for (String content : List.of(adminSource, empSource)) {
            assertFalse(content.contains("gradeBadgeHtml"), "Builder Quote Summary must not append gradeBadgeHtml");
            assertFalse(content.contains("item-grade-badge"), "Builder Quote Summary must not render item-grade-badge next to material name");
            assertTrue(content.contains("function formatBuilderMaterialName(name)"), "Builder must define formatBuilderMaterialName");
            assertTrue(content.contains("esc(formatBuilderMaterialName(item.materialName) || 'Material')"),
                    "Builder Quote Summary must format materialName cleanly without grade suffixes");
            assertTrue(content.contains("<div class=\"mat-spec\">${displaySpec}</div>"),
                    "Builder Quote Summary must keep specifications below material name");
            assertTrue(content.contains("gradeSubtotals[itemGradeNormalized] += finalItemAmt;"),
                    "Builder must continue tracking grade subtotals internally");
        }

        long ts = System.currentTimeMillis();
        Branch branch = createBranch(ts);
        User admin = createUser("Admin_" + ts, "admin_" + ts + "@test.com", Role.SUPER_ADMIN, branch);
        User employee = createUser("Emp_" + ts, "emp_" + ts + "@test.com", Role.EMPLOYEE, branch);

        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                employee.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        ExtendedModelMap adminModel = new ExtendedModelMap();
        assertEquals("admin/quotation-builder", adminBuilderController.builder(branch.getId(), adminModel));

        ExtendedModelMap empModel = new ExtendedModelMap();
        assertEquals("employee/quotation-builder", employeeQuotationController.builder(null, branch.getId(), empAuth, empModel));

        String adminRendered = renderTemplate("admin/quotation-builder", adminModel);
        String empRendered = renderTemplate("employee/quotation-builder", empModel);

        assertFalse(adminRendered.contains("item-grade-badge"));
        assertFalse(empRendered.contains("item-grade-badge"));
        assertTrue(adminRendered.contains("formatBuilderMaterialName"));
        assertTrue(empRendered.contains("formatBuilderMaterialName"));
        assertNotNull(admin);
    }

    @Test
    @DisplayName("Admin and Employee Quotation Builder load and switch-grade preserve clean material names, specs, rates, and offer prices across all 3 grades")
    @SuppressWarnings("unchecked")
    void testBuilderSaveLoadAndSwitchGradeAcrossAllGrades() {
        long ts = System.currentTimeMillis();
        Branch branch = createBranch(ts);
        User employee = createUser("EmpBuilder_" + ts, "emp_builder_" + ts + "@test.com", Role.EMPLOYEE, branch);
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                employee.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        Customer customer = new Customer();
        customer.setName("Builder Test Customer");
        customer.setPhone("9876543210");
        customer.setEmail("cust_" + ts + "@test.com");
        customer.setAddress("Nagercoil");
        customer.setBranch(branch);
        customer = customerRepository.save(customer);

        WorkCategory category = new WorkCategory();
        category.setName("Foyer");
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        Division division = new Division();
        division.setName("Shoe Rack");
        division.setWorkCategory(category);
        division.setActive(true);
        division.setDisplayOrder(1);
        division = divisionRepository.save(division);

        Material matPrem = saveGradedMaterial("MARINE PLY LAMINATION BOX TYPE",
                "Marine Ply 710 Grade, 16mm Thickness", division, branch, PricingMode.PREMIUM, new BigDecimal("2000.00"), 1);
        Material matMid = saveGradedMaterial("STANDARD GYPSUM BOARD",
                "Gypsum 12mm Standard Spec", division, branch, PricingMode.MIDDLE, new BigDecimal("1400.00"), 2);
        Material matEcon = saveGradedMaterial("MDF BOARD",
                "Commercial MDF 16mm", division, branch, PricingMode.ECONOMY, new BigDecimal("950.00"), 3);

        AdminQuotationBuilderService.ItemRequest itemReq = new AdminQuotationBuilderService.ItemRequest(
                category.getId(),
                division.getId(),
                null,
                matPrem.getId(),
                matPrem.getName(),
                null,
                null,
                null,
                matPrem.getSpecification(),
                List.of(new AdminQuotationBuilderService.SizeRequest(
                        new BigDecimal("45"), new BigDecimal("45"), new BigDecimal("23"), new BigDecimal("27000.00"))),
                MeasurementType.SQFT,
                BigDecimal.ONE,
                null,
                new BigDecimal("2000.00"),
                null,
                PricingMode.PREMIUM,
                matPrem.getId(),
                PricingMode.PREMIUM,
                matPrem.getName(),
                matPrem.getSpecification(),
                0
        );

        AdminQuotationBuilderService.BuilderRequest saveReq = new AdminQuotationBuilderService.BuilderRequest(
                null,
                new AdminQuotationBuilderService.CustomerRequest(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(),
                LocalDate.now(),
                PricingMode.PREMIUM,
                null,
                null,
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "1", null, List.of(itemReq)))
        );

        Quotation saved = builderService.save(saveReq, employee.getEmail());
        Long parentId = saved.getParent() != null ? saved.getParent().getId() : saved.getId();

        // Reload in both Admin and Employee builder endpoints
        ResponseEntity<?> adminLoadResp = adminBuilderController.loadQuotation(parentId, "PREMIUM");
        ResponseEntity<?> empLoadResp = employeeQuotationController.builderLoadQuotation(parentId, "PREMIUM", empAuth);
        assertEquals(200, adminLoadResp.getStatusCode().value());
        assertEquals(200, empLoadResp.getStatusCode().value());

        for (ResponseEntity<?> loadResp : List.of(adminLoadResp, empLoadResp)) {
            Map<String, Object> body = (Map<String, Object>) loadResp.getBody();
            assertNotNull(body);
            List<Map<String, Object>> rooms = (List<Map<String, Object>>) body.get("rooms");
            assertEquals(1, rooms.size());
            List<Map<String, Object>> items = (List<Map<String, Object>>) rooms.get(0).get("items");
            assertEquals(1, items.size());
            assertEquals("MARINE PLY LAMINATION BOX TYPE", items.get(0).get("materialName"));
            assertTrue(String.valueOf(items.get(0).get("specification")).contains("Marine Ply 710 Grade"));
        }

        // Switch across PREMIUM -> MIDDLE -> ECONOMY via builderService / admin switch-grade endpoint
        for (PricingMode target : List.of(PricingMode.PREMIUM, PricingMode.MIDDLE, PricingMode.ECONOMY)) {
            AdminQuotationBuilderService.SwitchGradeRequest switchReq =
                    new AdminQuotationBuilderService.SwitchGradeRequest(branch.getId(), target, List.of(
                            new AdminQuotationBuilderService.RoomRequest("Ground Floor", "1", null, List.of(itemReq))
                    ));
            ResponseEntity<?> switchResp = adminBuilderController.switchGrade(switchReq);
            assertEquals(200, switchResp.getStatusCode().value());
            AdminQuotationBuilderService.SwitchGradeResponse body =
                    (AdminQuotationBuilderService.SwitchGradeResponse) switchResp.getBody();
            assertNotNull(body);
            AdminQuotationBuilderService.SwitchGradeItemResponse switchedItem = body.rooms().get(0).items().get(0);

            String matName = switchedItem.materialName();
            assertNotNull(matName);
            assertFalse(matName.endsWith(" Premium") || matName.endsWith(" Middle")
                            || matName.endsWith(" Standard") || matName.endsWith(" Economy"),
                    target + " must not append grade suffix to materialName: " + matName);

            if (target == PricingMode.PREMIUM) {
                assertEquals("MARINE PLY LAMINATION BOX TYPE", matName);
                assertEquals(0, new BigDecimal("2000.00").compareTo(switchedItem.rate()));
            } else if (target == PricingMode.MIDDLE) {
                assertEquals("STANDARD GYPSUM BOARD", matName);
                assertEquals(0, new BigDecimal("1400.00").compareTo(switchedItem.rate()));
            } else {
                assertEquals("MDF BOARD", matName);
                assertEquals(0, new BigDecimal("950.00").compareTo(switchedItem.rate()));
            }
            assertNotNull(switchedItem.lineAmount());
            assertTrue(switchedItem.lineAmount().compareTo(BigDecimal.ZERO) > 0);
        }

        assertNotNull(matMid);
        assertNotNull(matEcon);
    }

    private Branch createBranch(long ts) {
        Branch b = new Branch();
        b.setName("BuilderBranch-" + ts);
        b.setBranchAddress("Address " + ts);
        b.setActive(true);
        return branchRepository.save(b);
    }

    private User createUser(String name, String email, Role role, Branch branch) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword("secret");
        u.setRole(role);
        u.setBranch(branch);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Material saveGradedMaterial(
            String name,
            String spec,
            Division division,
            Branch branch,
            PricingMode grade,
            BigDecimal rate,
            int displayOrder) {
        Material m = new Material();
        m.setName(name);
        m.setSpecification(spec);
        m.setDivision(division);
        m.setPricingGrade(grade);
        m.setRate(rate);
        m.setUnit("Sq.ft");
        m.setMeasurementType(MeasurementType.SQFT);
        m.setFormula("(L + W) × H");
        m.setActive(true);
        m.setDisplayOrder(displayOrder);
        m = materialRepository.save(m);

        MaterialOption opt = new MaterialOption();
        opt.setName("Default");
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
