package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.QuotationViewGradeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationViewDetailsPageTest {

    @Autowired
    private QuotationController quotationController;

    @Autowired
    private com.example.pravin_quotation.controller.QuotationPdfController quotationPdfController;

    @Autowired
    private QuotationRepository quotationRepository;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRoomRepository quotationRoomRepository;

    @Autowired
    private QuotationItemRepository quotationItemRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WorkCategoryRepository workCategoryRepository;

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private QuotationViewGradeService quotationViewGradeService;

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    @Autowired
    private ITemplateEngine templateEngine;

    @Autowired
    private ResourceLoader resourceLoader;

    private String loadResource(String path) throws Exception {
        Resource resource = resourceLoader.getResource("classpath:" + path);
        assertTrue(resource.exists(), "Resource must exist: " + path);
        try (InputStream is = resource.getInputStream()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("Top Menubar logo is properly styled, centered, and aspect ratio preserved in quotation-view.css")
    public void testTopMenubarLogoStylesInQuotationViewCss() throws Exception {
        String css = loadResource("static/css/quotation-view.css");

        // Body padding must be 0 to not distort fixed navbar/sidebar layout
        assertFalse(css.contains("padding: 28px 20px 48px;"), "body in quotation-view.css must not have padding pushing down layout");

        // Top navbar brand icon and logo image styles
        assertTrue(css.contains(".top-navbar .brand-icon"), "quotation-view.css must specifically style .top-navbar .brand-icon");
        assertTrue(css.contains(".top-navbar .brand-icon .brand-logo-img"), "quotation-view.css must specifically style .top-navbar .brand-icon .brand-logo-img");
        assertTrue(css.contains("object-fit: contain"), "Logo must maintain aspect ratio with object-fit: contain");
        assertTrue(css.contains("width: 100%"), "Logo must fill the brand icon box width");
        assertTrue(css.contains("height: 100%"), "Logo must fill the brand icon box height");

        // Eyebrow / page header logo scoped
        assertTrue(css.contains(".page-header .brand-logo-img"), "Page header logo must be scoped");
    }

    @Test
    @DisplayName("Internal Notes and Status History sections are removed from admin/quotation-view.html")
    public void testInternalNotesAndStatusHistoryRemovedFromTemplate() throws Exception {
        String template = loadResource("templates/admin/quotation-view.html");

        // Internal Notes removed
        assertFalse(template.contains("Internal Notes"), "Template must not contain Internal Notes heading");
        assertFalse(template.contains("Internal notes"), "Template must not contain Internal notes placeholder text");
        assertFalse(template.contains("No notes added."), "Template must not contain No notes added message");

        // Status History removed
        assertFalse(template.contains("Status History"), "Template must not contain Status History heading");
        assertFalse(template.contains("Track every status change made to this quotation."), "Template must not contain Status History subtitle");
        assertFalse(template.contains("No status history yet"), "Template must not contain No status history message");

        // Customer Requirements removed
        assertFalse(template.contains("Customer Requirements"), "Template must not contain Customer Requirements heading");
        assertFalse(template.contains("quotation.customerRequirements"), "Template must not contain quotation.customerRequirements expression");

        // Other sections preserved
        assertFalse(template.contains("Communication History"), "Communication History section must be removed");

        // Quotation status remains visible outside removed sections
        assertTrue(template.contains("quotation.status"), "Quotation status must be visible in badge and panels");
    }

    @Test
    @DisplayName("Quotation view controller endpoint loads view successfully with status and details preserved")
    public void testQuotationViewControllerLoad() {
        Quotation sampleQuotation = quotationRepository.findAll().stream().findFirst().orElse(null);
        assertNotNull(sampleQuotation, "At least one quotation should exist in test database");

        Model model = new ConcurrentModel();
        String view = quotationController.viewQuotation(sampleQuotation.getId(), model);

        assertEquals("admin/quotation-view", view, "Endpoint must return admin/quotation-view");
        assertTrue(model.containsAttribute("quotation"), "Model must contain quotation");

        Quotation modelQuotation = (Quotation) model.getAttribute("quotation");
        assertNotNull(modelQuotation.getStatus(), "Quotation status must be present");
        assertEquals(sampleQuotation.getStatus(), modelQuotation.getStatus(), "Quotation status must match database record");
    }

    @Test
    @DisplayName("Quotation Financials display section and inline recalculation script are removed from admin/quotation-view.html")
    public void testQuotationFinancialsSectionRemovedFromQuotationViewTemplate() throws Exception {
        String template = loadResource("templates/admin/quotation-view.html");

        // Financials display section removed
        assertFalse(template.contains("QUOTATION FINANCIALS"), "Template must not contain QUOTATION FINANCIALS section");
        assertFalse(template.contains("id=\"financialCard\""), "Template must not contain financialCard element");
        assertFalse(template.contains("id=\"chargesForm\""), "Template must not contain chargesForm element");
        assertFalse(template.contains("initQuotationFinancialSummary"), "Template must not contain inline financial summary recalculation script");

        // Communication history removed and customer details preserved
        assertFalse(template.contains("Communication History"), "Communication History must be removed");
        assertTrue(template.contains("quotation.customer"), "Customer details must be preserved");
    }

    @Test
    @DisplayName("Project Information section does not contain Division in quotation details templates")
    public void testProjectInformationRemovesDivision() throws Exception {
        String adminTemplate = loadResource("templates/admin/quotation-view.html");
        // Verify District, Pricing Mode, Prepared By, Status remain in Project Information
        assertTrue(adminTemplate.contains("Project Information"), "Admin view must contain Project Information");
        assertTrue(adminTemplate.contains("District"), "Project Information must retain District");
        assertTrue(adminTemplate.contains("Pricing Mode"), "Project Information must retain Pricing Mode");
        assertTrue(adminTemplate.contains("Prepared By"), "Project Information must retain Prepared By");

        // Verify Division is removed from Project Information
        int projectInfoIdx = adminTemplate.indexOf("Project Information");
        int nextSectionIdx = adminTemplate.indexOf("QUOTATION BREAKDOWN", projectInfoIdx);
        String projectInfoSection = adminTemplate.substring(projectInfoIdx, nextSectionIdx);
        assertFalse(projectInfoSection.contains("Division"), "Project Information section must not contain Division field");

        // Employee templates
        String empWorkspace = loadResource("templates/employee/quotation-workspace.html");
        int empSummaryIdx = empWorkspace.indexOf("QUOTATION SUMMARY");
        int empSummaryEnd = empWorkspace.indexOf("</section>", empSummaryIdx);
        String empSummarySection = empWorkspace.substring(empSummaryIdx, empSummaryEnd);
        assertFalse(empSummarySection.contains("Division"), "Employee Quotation Summary must not contain Division");

        String empView = loadResource("templates/employee/quotation-view.html");
        int empDetailsIdx = empView.indexOf("details-grid");
        int empDetailsEnd = empView.indexOf("</section>", empDetailsIdx);
        String empDetailsSection = empView.substring(empDetailsIdx, empDetailsEnd);
        assertFalse(empDetailsSection.contains("Division"), "Employee details grid must not contain Division");
    }

    @Test
    @DisplayName("Quotation Breakdown table removes Qty and Offer Price columns while retaining remaining columns correctly aligned")
    public void testQuotationBreakdownTableStructureAndStyling() throws Exception {
        String template = loadResource("templates/admin/quotation-view.html");

        // Semantic table elements
        assertTrue(template.contains("<table class=\"breakdown-table\""), "Must contain breakdown-table");
        assertTrue(template.contains("<thead>"), "Must contain semantic thead");
        assertTrue(template.contains("<tbody>"), "Must contain semantic tbody");
        assertTrue(template.contains("<tfoot>"), "Must contain semantic tfoot");

        // Required remaining columns present in table header
        assertTrue(template.contains("S.No."), "Must contain S.No. column");
        assertTrue(template.contains("Floor"), "Must contain Floor column");
        assertTrue(template.contains("Room No."), "Must contain Room No. column");
        assertTrue(template.contains("Category"), "Must contain Category column");
        assertTrue(template.contains("Work Type"), "Must contain Work Type column");
        assertTrue(template.contains("Material"), "Must contain Material column");
        assertTrue(template.contains("Specifications"), "Must contain Specifications column");
        assertTrue(template.contains("Size / Dimensions"), "Must contain Size / Dimensions column");
        assertTrue(template.contains("Sq.Ft."), "Must contain Sq.Ft. column");
        assertTrue(template.contains("Unit Rate"), "Must contain Unit Rate column");
        assertTrue(template.contains("Amount"), "Must contain Amount column");

        // Qty and Offer Price must be absent from table header and data rows
        assertFalse(template.contains("<th class=\"col-qty"), "Table header must not contain Qty column");
        assertFalse(template.contains("<th class=\"col-offer"), "Table header must not contain Offer Price column");
        assertFalse(template.contains("cell-qty"), "Table rows must not contain cell-qty");
        assertFalse(template.contains("cell-offer"), "Table rows must not contain cell-offer");
        assertFalse(template.contains("room-subtotal-offer"), "Subtotal row must not contain room-subtotal-offer");
        assertFalse(template.contains("tfoot-offer"), "Footer row must not contain tfoot-offer");

        // Grouping and totals
        assertTrue(template.contains("room-group-row"), "Must contain room grouping row");
        assertTrue(template.contains("room-subtotal-row"), "Must contain room subtotal row");
        assertFalse(template.contains("Total Items Subtotal"), "Must not contain total items subtotal row");
        assertTrue(template.contains("tfoot-grand-total-row"), "Must contain grand total row");

        // CSS styling verification
        String css = loadResource("static/css/quotation-view.css");
        assertTrue(css.contains(".breakdown-table"), "CSS must contain .breakdown-table styles");
        assertTrue(css.contains("#013A36"), "CSS must use dark green header color #013A36");
        assertTrue(css.contains(".breakdown-table-wrapper"), "CSS must contain responsive wrapper .breakdown-table-wrapper");
        assertTrue(css.contains("overflow-x: auto"), "Breakdown wrapper must have overflow-x: auto for mobile responsiveness");
        assertFalse(css.contains(".financial-card {"), "CSS should not contain .financial-card rules");
    }

    @Test
    @DisplayName("Employee Quotation Workspace matches Admin Quotation View layout and breakdown table structure")
    public void testEmployeeQuotationWorkspaceMatchesAdminQuotationViewLayout() throws Exception {
        String empTemplate = loadResource("templates/employee/quotation-workspace.html");

        // Breakdown table and semantic elements
        assertTrue(empTemplate.contains("<table class=\"breakdown-table\""), "Employee workspace must contain breakdown-table");
        assertTrue(empTemplate.contains("<thead>"), "Must contain thead");
        assertTrue(empTemplate.contains("<tbody>"), "Must contain tbody");
        assertTrue(empTemplate.contains("<tfoot>"), "Must contain tfoot");

        // Table header columns matching Admin
        assertTrue(empTemplate.contains("S.No."), "Must contain S.No. column");
        assertTrue(empTemplate.contains("Floor"), "Must contain Floor column");
        assertTrue(empTemplate.contains("Room No."), "Must contain Room No. column");
        assertTrue(empTemplate.contains("Category"), "Must contain Category column");
        assertTrue(empTemplate.contains("Work Type"), "Must contain Work Type column");
        assertTrue(empTemplate.contains("Material"), "Must contain Material column");
        assertTrue(empTemplate.contains("Specifications"), "Must contain Specifications column");
        assertTrue(empTemplate.contains("Size / Dimensions"), "Must contain Size / Dimensions column");
        assertTrue(empTemplate.contains("Sq.Ft."), "Must contain Sq.Ft. column");
        assertTrue(empTemplate.contains("Unit Rate"), "Must contain Unit Rate column");
        assertTrue(empTemplate.contains("Amount"), "Must contain Amount column");

        // Qty and Offer Price columns must be absent
        assertFalse(empTemplate.contains("<th class=\"col-qty"), "Must not contain col-qty in th");
        assertFalse(empTemplate.contains("<th class=\"col-offer"), "Must not contain col-offer in th");
        assertFalse(empTemplate.contains("cell-qty"), "Must not contain cell-qty");
        assertFalse(empTemplate.contains("cell-offer"), "Must not contain cell-offer");

        // Sections matching Admin layout
        assertTrue(empTemplate.contains("class=\"quotation-banner\""), "Must contain quotation-banner");
        assertTrue(empTemplate.contains("class=\"status-management\""), "Must contain status-management");
        assertTrue(empTemplate.contains("class=\"details-grid\""), "Must contain details-grid");
        assertTrue(empTemplate.contains("Customer Information"), "Must contain Customer Information");
        assertTrue(empTemplate.contains("Project Information"), "Must contain Project Information");
        assertTrue(empTemplate.contains("QUOTATION BREAKDOWN"), "Must contain QUOTATION BREAKDOWN");
        assertFalse(empTemplate.contains("Communication History"), "Must not contain Communication History");
        assertFalse(empTemplate.contains("class=\"bottom-actions\""), "Must not contain bottom-actions");

        // Obsolete Add Item, Add Room, and Financial Summary editing forms must be absent
        assertFalse(empTemplate.contains("+ Add Room<") || empTemplate.contains("+ Add Room\n"), "Must not contain obsolete + Add Room button");
        assertFalse(empTemplate.contains("+ Add Item<") || empTemplate.contains("+ Add Item\n"), "Must not contain obsolete + Add Item button");
        assertFalse(empTemplate.contains("id=\"employeeChargesForm\""), "Must not contain obsolete employeeChargesForm");
        assertFalse(empTemplate.contains("initEmployeeQuotationFinancialSummary"), "Must not contain obsolete financial summary script");
    }

    @Test
    @DisplayName("Verify bottom actions panel and preview buttons are removed from admin/quotation-view.html, with PDF download available in grade cards")
    public void testDuplicateDownloadPdfAndPreviewButtonsRemovedFromQuotationView() throws Exception {
        String template = loadResource("templates/admin/quotation-view.html");

        // 1. Upper page-header must NOT contain Download PDF or Preview button
        int headerStart = template.indexOf("<header class=\"page-header\">");
        int headerEnd = template.indexOf("</header>", headerStart);
        assertTrue(headerStart != -1 && headerEnd != -1, "page-header must exist");
        String pageHeader = template.substring(headerStart, headerEnd);

        assertFalse(pageHeader.contains("Download PDF"), "Upper page-header must NOT contain Download PDF button");
        assertFalse(pageHeader.contains("Preview"), "Upper page-header must NOT contain Preview button");
        assertFalse(pageHeader.contains("quotation-preview"), "Upper page-header must NOT link to quotation-preview");
        assertFalse(pageHeader.contains("header-actions"), "header-actions container should be removed from page-header");

        // 2. Bottom actions panel must be completely removed
        assertFalse(template.contains("class=\"bottom-actions\""), "bottom-actions must be completely removed");
        assertFalse(template.contains("Edit in Builder"), "Edit in Builder bottom button must be removed");

        // 3. Overall template must contain ZERO occurrences of quotation-preview
        assertFalse(template.contains("quotation-preview"),
                "admin/quotation-view.html must contain zero links to quotation-preview");

        // 4. PDF download is available in grade cards
        assertTrue(template.contains("btn-grade-pdf"), "Grade cards must retain PDF download buttons");
    }

    @Test
    @DisplayName("Verify the remaining Download PDF endpoint downloads the quotation PDF successfully")
    public void testRemainingDownloadPdfButtonWorks() {
        Quotation sampleQuotation = quotationRepository.findAll().stream().findFirst().orElse(null);
        assertNotNull(sampleQuotation, "A sample quotation must exist in database");

        org.springframework.http.ResponseEntity<byte[]> response =
                quotationPdfController.downloadQuotationPdf(sampleQuotation.getId());

        assertEquals(org.springframework.http.HttpStatus.OK, response.getStatusCode(),
                "Download PDF must return HTTP 200 OK");
        assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, response.getHeaders().getContentType(),
                "Content type must be application/pdf");
        assertNotNull(response.getBody(), "PDF byte array must not be null");
        assertTrue(response.getBody().length > 0, "PDF byte array must not be empty");
    }

    @Test
    @DisplayName("Admin and Employee Quotation Details pages remove grade labels from MATERIAL column while preserving material names, brackets, and specs")
    public void testDetailsPagesRemoveGradeLabelsFromMaterialColumn() {
        long ts = System.nanoTime();

        Branch branch = new Branch();
        branch.setName("Details-Branch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        Customer customer = new Customer();
        customer.setName("Details Test Customer");
        customer.setPhone("98111" + (ts % 100000));
        customer.setBranch(branch);
        customer = customerRepository.save(customer);

        User emp = new User();
        emp.setName("Details Employee");
        emp.setEmail("details_emp_" + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        WorkCategory cat = workCategoryRepository.findByNameIgnoreCase("FOYER").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("FOYER");
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });

        Material matUpper = saveMaterial("MARINE PLY LAMINATION BOX TYPE");
        Material matLower = saveMaterial("marine ply lamination partition type");
        Material matEcon = saveMaterial("MDF BOARD (Economy)");
        Material matMid = saveMaterial("STANDARD GYPSUM BOARD (Middle)");
        Material matBracketed = saveMaterial("FLUSH DOOR (WATERPROOF) (Standard)");

        for (PricingMode mode : List.of(PricingMode.PREMIUM, PricingMode.MIDDLE, PricingMode.ECONOMY)) {
            Quotation q = new Quotation();
            q.setQuotationNumber("QT-DET-" + mode.name() + "-" + ts);
            q.setCustomer(customer);
            q.setBranch(branch);
            q.setEmployee(emp);
            q.setPricingMode(mode);
            q.setSelectedGrade(mode);
            q.setQuotationDate(LocalDate.now());
            q.setStatus(QuotationStatus.PENDING);
            q.setSubtotal(new BigDecimal("50000.00"));
            q.setTotalAmount(new BigDecimal("50000.00"));
            q.setGrandTotal(new BigDecimal("50000.00"));
            q = quotationRepository.save(q);

            QuotationRoom room = new QuotationRoom();
            room.setQuotation(q);
            room.setFloor("Ground Floor");
            room.setRoom("1");
            room.setActive(true);
            room = quotationRoomRepository.save(room);

            for (Material mat : List.of(matUpper, matLower, matEcon, matMid, matBracketed)) {
                QuotationItem item = new QuotationItem();
                item.setQuotationRoom(room);
                item.setWorkCategory(cat);
                item.setMaterial(mat);
                item.setPricingMode(mode);
                item.setSpecification("Marine Ply 710 Grade, 16mm Thickness");
                item.setRate(new BigDecimal("1000.00"));
                item.setAmount(new BigDecimal("10000.00"));
                item.setActive(true);
                quotationItemRepository.save(item);
            }

            // 1. Admin Quotation Details page render
            ConcurrentModel adminModel = new ConcurrentModel();
            String adminViewName = quotationController.viewQuotation(q.getId(), adminModel);
            assertEquals("admin/quotation-view", adminViewName);
            String adminHtml = renderTemplate(adminViewName, adminModel);
            assertMaterialColumnClean(adminHtml, mode);

            // 2. Employee Quotation Details page render
            Authentication empAuth = new UsernamePasswordAuthenticationToken(
                    emp.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
            ConcurrentModel empModel = new ConcurrentModel();
            String empViewName = employeeQuotationController.viewQuotation(q.getId(), empAuth, empModel);
            assertEquals("employee/quotation-workspace", empViewName);
            String empHtml = renderTemplate(empViewName, empModel);
            assertMaterialColumnClean(empHtml, mode);

            // 3. Dynamic Grade Switcher JSON service (QuotationViewGradeService)
            QuotationViewGradeService.GradeViewResponse gradeResp = quotationViewGradeService.getGradeViewData(q.getId(), mode);
            assertTrue(gradeResp.success());
            for (QuotationViewGradeService.GradeViewItemDto dto : gradeResp.rooms().get(0).items()) {
                assertFalse(dto.materialName().contains("(Premium)"), "DTO materialName must not contain (Premium): " + dto.materialName());
                assertFalse(dto.materialName().contains("(Middle)"), "DTO materialName must not contain (Middle): " + dto.materialName());
                assertFalse(dto.materialName().contains("(Standard)"), "DTO materialName must not contain (Standard): " + dto.materialName());
                assertFalse(dto.materialName().contains("(Economy)"), "DTO materialName must not contain (Economy): " + dto.materialName());
            }
        }

        // Confirm DB values remain untouched (Material entity uppercases names on persist)
        assertEquals("MDF BOARD (ECONOMY)", materialRepository.findById(matEcon.getId()).orElseThrow().getName());
        assertEquals("STANDARD GYPSUM BOARD (MIDDLE)", materialRepository.findById(matMid.getId()).orElseThrow().getName());
        assertEquals("FLUSH DOOR (WATERPROOF) (STANDARD)", materialRepository.findById(matBracketed.getId()).orElseThrow().getName());

        // Verify formatter preserves original lowercase/mixed capitalization directly
        assertEquals("marine ply lamination partition type",
                com.example.pravin_quotation.util.MaterialNameFormatter.formatDisplayMaterialName("marine ply lamination partition type (Premium)"));
        assertEquals("marine ply lamination door type",
                com.example.pravin_quotation.util.MaterialNameFormatter.formatDisplayMaterialName("marine ply lamination door type (Standard)"));
        assertEquals("Flush Door (Waterproof)",
                com.example.pravin_quotation.util.MaterialNameFormatter.formatDisplayMaterialName("Flush Door (Waterproof) (Economy)"));
        assertEquals("STANDARD GYPSUM BOARD",
                com.example.pravin_quotation.util.MaterialNameFormatter.formatDisplayMaterialName("STANDARD GYPSUM BOARD (Middle)"));
    }

    private Material saveMaterial(String name) {
        Material m = new Material();
        m.setName(name);
        m.setActive(true);
        return materialRepository.save(m);
    }

    private String renderTemplate(String templateName, Model model) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        DefaultCsrfToken csrfToken = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "test-token");
        request.setAttribute("_csrf", csrfToken);
        var application = JakartaServletWebApplication.buildApplication(request.getServletContext());
        var exchange = application.buildExchange(request, response);
        WebContext context = new WebContext(exchange, request.getLocale(), model.asMap());
        context.setVariable(
                org.thymeleaf.spring6.expression.ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                new org.thymeleaf.spring6.expression.ThymeleafEvaluationContext(applicationContext, null)
        );
        context.setVariable("_csrf", csrfToken);
        return templateEngine.process(templateName, context);
    }

    private static void assertMaterialColumnClean(String html, PricingMode mode) {
        assertTrue(html.contains("<div class=\"material-name\">MARINE PLY LAMINATION BOX TYPE</div>"),
                mode + " must render uppercase material name without grade");
        assertTrue(html.contains("<div class=\"material-name\">MARINE PLY LAMINATION PARTITION TYPE</div>"),
                mode + " must render partition material name without grade");
        assertTrue(html.contains("<div class=\"material-name\">MDF BOARD</div>"),
                mode + " must strip (ECONOMY) from MDF BOARD");
        assertTrue(html.contains("<div class=\"material-name\">STANDARD GYPSUM BOARD</div>"),
                mode + " must strip (MIDDLE) from STANDARD GYPSUM BOARD");
        assertTrue(html.contains("<div class=\"material-name\">FLUSH DOOR (WATERPROOF)</div>"),
                mode + " must preserve non-grade bracketed text (WATERPROOF)");
        assertTrue(html.contains("Marine Ply 710 Grade, 16mm Thickness"),
                mode + " must preserve SPECIFICATIONS column unchanged");

        assertFalse(html.contains("(Premium)"));
        assertFalse(html.contains("(Middle)"));
        assertFalse(html.contains("(Standard)"));
        assertFalse(html.contains("(Economy)"));
        assertFalse(html.contains("(ECONOMY)"));
        assertFalse(html.contains("(MIDDLE)"));
        assertFalse(html.contains("(STANDARD)"));
    }

    @Test
    @DisplayName("Employee and Admin Quotation Details render formula-specific dimensions identically without unused 0.00 values")
    public void testAdminAndEmployeeDetailsFormulaBasedDimensionsDisplay() {
        long ts = System.nanoTime();
        Branch branch = new Branch();
        branch.setName("DimBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Dim Emp");
        emp.setEmail("dimemp_" + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer cust = new Customer();
        cust.setName("Dim Customer");
        cust.setPhone("9876543210");
        cust.setBranch(branch);
        cust.setActive(true);
        cust = customerRepository.save(cust);

        WorkCategory cat = new WorkCategory();
        cat.setName("MODULAR KITCHEN");
        cat.setActive(true);
        cat.setDisplayOrder(1);
        cat = workCategoryRepository.save(cat);

        Material matLxW = saveMaterial("MDF BOARD");
        matLxW.setFormula("L × W");
        matLxW = materialRepository.save(matLxW);

        Material matLplusWxH = saveMaterial("ENGINEERING WOOD BOX TYPE");
        matLplusWxH.setFormula("(L + W) × H");
        matLplusWxH = materialRepository.save(matLplusWxH);

        Material matLxH = saveMaterial("PARTICLE BOARD");
        matLxH.setFormula("L × H");
        matLxH = materialRepository.save(matLxH);

        Material matQty = saveMaterial("BASKET");
        matQty.setMeasurementType(MeasurementType.QUANTITY);
        matQty = materialRepository.save(matQty);

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-DIM-" + ts);
        q.setCustomer(cust);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setPricingMode(PricingMode.PREMIUM);
        q.setStatus(QuotationStatus.WORKING);
        q.setShowSize(true);
        q.setShowSqft(true);
        q.setSubtotal(new BigDecimal("5000.00"));
        q.setGrandTotal(new BigDecimal("5000.00"));
        q = quotationRepository.save(q);

        QuotationRoom room = new QuotationRoom();
        room.setQuotation(q);
        room.setFloor("Ground Floor");
        room.setRoom("Room 1");
        room.setActive(true);
        room.setSubtotal(new BigDecimal("5000.00"));
        room = quotationRoomRepository.save(room);

        QuotationItem itemLxW = new QuotationItem();
        itemLxW.setQuotationRoom(room);
        itemLxW.setWorkCategory(cat);
        itemLxW.setMaterial(matLxW);
        itemLxW.setMeasurementType(MeasurementType.SQFT);
        itemLxW.setFormula("L × W");
        itemLxW.setLengthValue(new BigDecimal("56.00"));
        itemLxW.setWidthValue(new BigDecimal("56.00"));
        itemLxW.setHeightValue(new BigDecimal("0.00"));
        itemLxW.setCalculatedSqft(new BigDecimal("21.78"));
        itemLxW.setRate(new BigDecimal("70.00"));
        itemLxW.setAmount(new BigDecimal("1524.60"));
        itemLxW.setActive(true);
        quotationItemRepository.save(itemLxW);

        QuotationItem itemLplusWxH = new QuotationItem();
        itemLplusWxH.setQuotationRoom(room);
        itemLplusWxH.setWorkCategory(cat);
        itemLplusWxH.setMaterial(matLplusWxH);
        itemLplusWxH.setMeasurementType(MeasurementType.SQFT);
        itemLplusWxH.setFormula("(L + W) × H");
        itemLplusWxH.setLengthValue(new BigDecimal("45.00"));
        itemLplusWxH.setWidthValue(new BigDecimal("45.00"));
        itemLplusWxH.setHeightValue(new BigDecimal("45.00"));
        itemLplusWxH.setCalculatedSqft(new BigDecimal("28.13"));
        itemLplusWxH.setRate(new BigDecimal("1000.00"));
        itemLplusWxH.setAmount(new BigDecimal("28130.00"));
        itemLplusWxH.setActive(true);
        quotationItemRepository.save(itemLplusWxH);

        QuotationItem itemLxH = new QuotationItem();
        itemLxH.setQuotationRoom(room);
        itemLxH.setWorkCategory(cat);
        itemLxH.setMaterial(matLxH);
        itemLxH.setMeasurementType(MeasurementType.SQFT);
        itemLxH.setFormula("L × H");
        itemLxH.setLengthValue(new BigDecimal("56.00"));
        itemLxH.setWidthValue(new BigDecimal("0.00"));
        itemLxH.setHeightValue(new BigDecimal("56.00"));
        itemLxH.setCalculatedSqft(new BigDecimal("21.78"));
        itemLxH.setRate(new BigDecimal("80.00"));
        itemLxH.setAmount(new BigDecimal("1742.40"));
        itemLxH.setActive(true);
        quotationItemRepository.save(itemLxH);

        QuotationItem itemQty = new QuotationItem();
        itemQty.setQuotationRoom(room);
        itemQty.setWorkCategory(cat);
        itemQty.setMaterial(matQty);
        itemQty.setMeasurementType(MeasurementType.QUANTITY);
        itemQty.setQuantity(new BigDecimal("1.00"));
        itemQty.setRate(new BigDecimal("500.00"));
        itemQty.setAmount(new BigDecimal("500.00"));
        itemQty.setActive(true);
        quotationItemRepository.save(itemQty);

        Model adminModel = new ConcurrentModel();
        assertEquals("admin/quotation-view", quotationController.viewQuotation(q.getId(), adminModel));
        String adminHtml = renderTemplate("admin/quotation-view", adminModel);

        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        Model empModel = new ConcurrentModel();
        assertEquals("employee/quotation-workspace", employeeQuotationController.viewQuotation(q.getId(), empAuth, empModel));
        String empHtml = renderTemplate("employee/quotation-workspace", empModel);

        for (String html : List.of(adminHtml, empHtml)) {
            assertTrue(html.contains("L : 56 × W : 56 in."), "Missing L × W formatted dimensions in rendered HTML");
            assertTrue(html.contains("(L : 45 + W : 45) × H : 45 in."), "Missing (L + W) × H formatted dimensions in rendered HTML");
            assertTrue(html.contains("L : 56 × H : 56 in."), "Missing L × H formatted dimensions in rendered HTML");
            assertTrue(html.contains("Qty: 1"), "Missing Qty: 1 for quantity item");
            assertFalse(html.contains("0.00 in."), "Must never display unused dimensions as 0.00 in.");
            assertFalse(html.contains("56.00 × 56.00 × 0.00 in."), "Must not render raw 3-dimension 0.00 format");
            assertFalse(html.contains("56.00 × 0.00 × 56.00 in."), "Must not render raw 3-dimension 0.00 format");
        }
    }
}
