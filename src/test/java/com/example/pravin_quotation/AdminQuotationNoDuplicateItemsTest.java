package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationController;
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
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class AdminQuotationNoDuplicateItemsTest {

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private QuotationController quotationController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRepository quotationRepository;

    @Autowired
    private QuotationRoomRepository quotationRoomRepository;

    @Autowired
    private QuotationItemRepository quotationItemRepository;

    @Autowired
    private QuotationItemSizeRepository quotationItemSizeRepository;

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
    private PricingRepository pricingRepository;

    @Autowired
    private DistrictPricingRepository districtPricingRepository;

    @Autowired
    private MaterialOptionRepository materialOptionRepository;

    @Autowired
    private ITemplateEngine templateEngine;

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    private Branch branch;
    private User adminUser;
    private User empUser;
    private Authentication adminAuth;
    private Authentication empAuth;
    private Customer customer;
    private WorkCategory category;
    private Division division;
    private Material matPhoto;
    private Material matGypsum;
    private Material matPanel;

    @BeforeEach
    @Transactional
    void initData() {
        // Data is created per-test inside @Transactional tests (or committed & cleaned up in concurrency test)
    }

    private void seedEntities(long ts) {
        branch = new Branch();
        branch.setName("NoDupBranch-" + ts);
        branch.setBranchAddress("Marthandam");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        adminUser = new User();
        adminUser.setName("NoDupAdmin " + ts);
        adminUser.setEmail("nodup_admin_" + ts + "@test.com");
        adminUser.setPassword("secret");
        adminUser.setRole(Role.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        empUser = new User();
        empUser.setName("NoDupEmp " + ts);
        empUser.setEmail("nodup_emp_" + ts + "@test.com");
        empUser.setPassword("secret");
        empUser.setRole(Role.EMPLOYEE);
        empUser.setBranch(branch);
        empUser.setActive(true);
        empUser = userRepository.save(empUser);

        adminAuth = new UsernamePasswordAuthenticationToken(
                adminUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));
        empAuth = new UsernamePasswordAuthenticationToken(
                empUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        customer = new Customer();
        customer.setName("NoDup Customer");
        customer.setPhone("9123456780");
        customer.setEmail("nodup_cust_" + ts + "@test.com");
        customer.setAddress("Marthandam");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        category = new WorkCategory();
        category.setName("False Ceiling " + ts);
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        division = new Division();
        division.setName("Gypsum Ceiling " + ts);
        division.setWorkCategory(category);
        division.setActive(true);
        division.setDisplayOrder(1);
        division = divisionRepository.save(division);

        matPhoto = createMaterial("PHOTO", MeasurementType.FILES, new BigDecimal("400.00"), 1);
        matGypsum = createMaterial("PREMIUM GYPSUM BOARD + FINISH", MeasurementType.SQFT, new BigDecimal("120.00"), 2);
        matPanel = createMaterial("PREMIUM DECORATIVE PANEL", MeasurementType.SQFT, new BigDecimal("240.00"), 3);
    }

    private Material createMaterial(String name, MeasurementType type, BigDecimal rate, int order) {
        Material m = new Material();
        m.setName(name);
        m.setDivision(division);
        m.setPricingGrade(PricingMode.PREMIUM);
        m.setMeasurementType(type);
        m.setUnit(type == MeasurementType.FILES ? "Files" : "Sq.ft");
        m.setFormula(type == MeasurementType.FILES ? null : "(L + W) × H");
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
        p.setPricingMode(PricingMode.PREMIUM);
        p.setRate(rate);
        p.setFormula(m.getFormula());
        p.setUnit(type == MeasurementType.FILES ? "FILES" : "SQFT");
        p = pricingRepository.save(p);

        DistrictPricing dp = new DistrictPricing();
        dp.setBranch(branch);
        dp.setPricing(p);
        dp.setRate(rate);
        dp.setActive(true);
        districtPricingRepository.save(dp);

        return m;
    }

    @Test
    @Transactional
    @DisplayName("Admin quotation builder create, multi-item, same-material-different-dimensions, edit without change, add item, and Details page show no duplicates; Employee flow unchanged")
    @SuppressWarnings("unchecked")
    void testAdminCreateEditReopenAndEmployeeFlowNoDuplicates() throws Exception {
        seedEntities(System.currentTimeMillis());

        // Frontend guard check: Admin builder awaits inFlightAutoSavePromise and removes duplicate click listeners
        String adminHtmlSource = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        assertTrue(adminHtmlSource.contains("let inFlightAutoSavePromise = null;"));
        assertTrue(adminHtmlSource.contains("if (inFlightAutoSavePromise) {"));
        assertFalse(adminHtmlSource.contains("if ($('saveQuoteBtn')) $('saveQuoteBtn').addEventListener('click'"),
                "saveQuoteBtn must not have duplicate addEventListener on top of onclick");
        assertFalse(adminHtmlSource.contains("if ($('saveQuotationBtn')) $('saveQuotationBtn').addEventListener('click'"),
                "saveQuotationBtn must not have duplicate addEventListener on top of onclick");

        // 1. Admin creates quotation and adds ONE material once
        AdminQuotationBuilderService.ItemRequest photoItem = buildFilesItem(matPhoto, new BigDecimal("400.00"), 0);
        Quotation q = builderService.save(buildRequest(null, List.of(photoItem)), adminUser.getEmail());

        List<QuotationRoom> activeRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(q.getId());
        assertEquals(1, activeRooms.size());
        List<QuotationItem> activeItems = quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(activeRooms.get(0).getId());
        assertEquals(1, activeItems.size(), "Single added material must persist exactly once");

        // 2. Admin edits and adds multiple different materials + same material with different dimensions
        AdminQuotationBuilderService.ItemRequest gypsumItem = buildSqftItem(matGypsum, "120.00", "78", "12", "56", 1);
        AdminQuotationBuilderService.ItemRequest gypsumItemDifferentSize = buildSqftItem(matGypsum, "120.00", "40", "12", "30", 2);
        List<AdminQuotationBuilderService.ItemRequest> threeItems = List.of(photoItem, gypsumItem, gypsumItemDifferentSize);
        q = builderService.save(buildRequest(q.getId(), threeItems), adminUser.getEmail());

        activeRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(q.getId());
        assertEquals(1, activeRooms.size());
        activeItems = quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(activeRooms.get(0).getId());
        assertEquals(3, activeItems.size(), "All 3 distinct line items (including same material with different sizes) must persist once each");

        // 3. Edit existing Admin quotation without adding new materials (autoSave then save)
        ResponseEntity<?> autoSaveResp = adminBuilderController.autoSave(buildRequest(q.getId(), threeItems), adminAuth);
        assertEquals(200, autoSaveResp.getStatusCode().value());
        q = builderService.save(buildRequest(q.getId(), threeItems), adminUser.getEmail());

        activeRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(q.getId());
        assertEquals(1, activeRooms.size());
        assertEquals(3, quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(activeRooms.get(0).getId()).size(),
                "Re-saving unchanged items must not duplicate existing rows");

        // 4. Add a new material to existing quotation and save
        AdminQuotationBuilderService.ItemRequest panelItem = buildSqftItem(matPanel, "240.00", "23", "34", "34", 3);
        List<AdminQuotationBuilderService.ItemRequest> fourItems = List.of(photoItem, gypsumItem, gypsumItemDifferentSize, panelItem);
        q = builderService.save(buildRequest(q.getId(), fourItems), adminUser.getEmail());

        activeRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(q.getId());
        assertEquals(1, activeRooms.size());
        activeItems = quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(activeRooms.get(0).getId());
        assertEquals(4, activeItems.size(), "Adding 1 new material must result in 4 items total, not 8");

        // 5. Reopen Builder (/load) and Admin Quotation Details (/view/{id})
        Map<String, Object> loaded = (Map<String, Object>) adminBuilderController.loadQuotation(q.getId(), null).getBody();
        assertNotNull(loaded);
        List<Map<String, Object>> loadedRooms = (List<Map<String, Object>>) loaded.get("rooms");
        assertEquals(1, loadedRooms.size());
        List<Map<String, Object>> loadedItems = (List<Map<String, Object>>) loadedRooms.get(0).get("items");
        assertEquals(4, loadedItems.size(), "Builder reload must return exact 4 items");

        ConcurrentModel viewModel = new ConcurrentModel();
        assertEquals("admin/quotation-view", quotationController.viewQuotation(q.getId(), viewModel));
        String renderedDetails = renderTemplate("admin/quotation-view", viewModel);
        assertEquals(1, countOccurrences(renderedDetails, "PREMIUM DECORATIVE PANEL"),
                "Admin Quotation Details must display newly added material once");
        assertEquals(2, countOccurrences(renderedDetails, "PREMIUM GYPSUM BOARD + FINISH"),
                "Admin Quotation Details must preserve both deliberately added Gypsum items with different sizes");

        // 6. Confirm Employee workflow continues working accurately without duplication
        Quotation empQ = builderService.save(buildRequest(null, List.of(photoItem, gypsumItem)), empUser.getEmail());
        List<QuotationRoom> empRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(empQ.getId());
        assertEquals(1, empRooms.size());
        assertEquals(2, quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(empRooms.get(0).getId()).size());
        Map<String, Object> empLoaded = (Map<String, Object>) employeeQuotationController.builderLoadQuotation(empQ.getId(), null, empAuth).getBody();
        assertNotNull(empLoaded);
        List<Map<String, Object>> empLoadedRooms = (List<Map<String, Object>>) empLoaded.get("rooms");
        assertEquals(2, ((List<?>) empLoadedRooms.get(0).get("items")).size());
    }

    @Test
    @DisplayName("Concurrent auto-save and save on the same Admin quotation serialize cleanly without creating duplicate active rooms")
    void testConcurrentAutoSaveAndSaveDoNotDuplicateRoomsOrItems() throws Exception {
        long ts = System.currentTimeMillis();
        seedEntities(ts);

        AdminQuotationBuilderService.ItemRequest photoItem = buildFilesItem(matPhoto, new BigDecimal("400.00"), 0);
        AdminQuotationBuilderService.ItemRequest gypsumItem = buildSqftItem(matGypsum, "120.00", "78", "12", "56", 1);

        Quotation initial = builderService.autoSave(buildRequest(null, List.of(photoItem, gypsumItem)), adminUser.getEmail());
        Long quotationId = initial.getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Quotation> t1 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return builderService.autoSave(buildRequest(quotationId, List.of(photoItem, gypsumItem)), adminUser.getEmail());
            };
            Callable<Quotation> t2 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return builderService.save(buildRequest(quotationId, List.of(photoItem, gypsumItem)), adminUser.getEmail());
            };

            Future<Quotation> f1 = pool.submit(t1);
            Future<Quotation> f2 = pool.submit(t2);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);

            List<QuotationRoom> activeRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(quotationId);
            assertEquals(1, activeRooms.size(), "Concurrent saves must never leave multiple active rooms for the same quotation");
            List<QuotationItem> activeItems = quotationItemRepository.findByQuotationRoomIdAndActiveTrueOrderByIdAsc(activeRooms.get(0).getId());
            assertEquals(2, activeItems.size(), "Concurrent saves must never duplicate quotation items");
        } finally {
            pool.shutdownNow();
            // Clean up committed rows from this non-@Transactional concurrency test
            cleanupCommittedQuotationData(quotationId);
        }
    }

    private void cleanupCommittedQuotationData(Long quotationId) {
        try {
            List<QuotationRoom> rooms = quotationRoomRepository.findByQuotationId(quotationId);
            for (QuotationRoom r : rooms) {
                for (QuotationItem qi : quotationItemRepository.findByQuotationRoomId(r.getId())) {
                    quotationItemSizeRepository.deleteAll(
                            quotationItemSizeRepository.findByQuotationItemIdOrderByDisplayOrderAsc(qi.getId()));
                }
            }
            quotationItemRepository.deleteByQuotationIds(List.of(quotationId));
            quotationRoomRepository.deleteByQuotationIds(List.of(quotationId));
            quotationRepository.deleteById(quotationId);
            List<Material> mats = List.of(matPhoto, matGypsum, matPanel);
            for (Material m : mats) {
                List<MaterialOption> opts = materialOptionRepository.findByMaterialIdOrderByDisplayOrderAsc(m.getId());
                for (MaterialOption o : opts) {
                    pricingRepository.findByMaterialOptionIdAndPricingMode(o.getId(), PricingMode.PREMIUM)
                            .ifPresent(p -> {
                                districtPricingRepository.deleteByPricingId(p.getId());
                                pricingRepository.delete(p);
                            });
                }
                materialOptionRepository.deleteAll(opts);
            }
            materialRepository.deleteAll(mats);
            divisionRepository.deleteById(division.getId());
            workCategoryRepository.deleteById(category.getId());
            customerRepository.deleteById(customer.getId());
            userRepository.deleteById(adminUser.getId());
            userRepository.deleteById(empUser.getId());
            branchRepository.deleteById(branch.getId());
        } catch (Exception ignored) {
        }
    }

    private AdminQuotationBuilderService.ItemRequest buildFilesItem(Material mat, BigDecimal rate, int pos) {
        return new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, mat.getId(), mat.getName(),
                null, null, null, null, List.of(),
                MeasurementType.FILES, BigDecimal.ONE, null, rate, null,
                PricingMode.PREMIUM, mat.getId(), PricingMode.PREMIUM, mat.getName(), null, pos
        );
    }

    private AdminQuotationBuilderService.ItemRequest buildSqftItem(Material mat, String rate, String l, String w, String h, int pos) {
        return new AdminQuotationBuilderService.ItemRequest(
                category.getId(), division.getId(), null, mat.getId(), mat.getName(),
                null, null, null, null,
                List.of(new AdminQuotationBuilderService.SizeRequest(new BigDecimal(l), new BigDecimal(w), new BigDecimal(h), null)),
                MeasurementType.SQFT, BigDecimal.ONE, null, new BigDecimal(rate), null,
                PricingMode.PREMIUM, mat.getId(), PricingMode.PREMIUM, mat.getName(), null, pos
        );
    }

    private AdminQuotationBuilderService.BuilderRequest buildRequest(Long quotationId, List<AdminQuotationBuilderService.ItemRequest> items) {
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId,
                new AdminQuotationBuilderService.CustomerRequest(
                        customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(),
                LocalDate.now(),
                PricingMode.PREMIUM,
                null,
                null,
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, items))
        );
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

    private static int countOccurrences(String haystack, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) != -1) {
            count++;
            idx += needle.length();
        }
        return count;
    }
}
