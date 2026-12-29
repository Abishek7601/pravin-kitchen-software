package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationController;
import com.example.pravin_quotation.controller.QuotationPdfController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.AdminQuotationBuilderService;
import com.example.pravin_quotation.service.QuotationNumberGeneratorService;
import com.example.pravin_quotation.service.QuotationService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class GlobalQuotationNumberingTest {

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationController quotationController;

    @Autowired
    private QuotationPdfController quotationPdfController;

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private QuotationService quotationService;

    @Autowired
    private QuotationNumberGeneratorService quotationNumberGeneratorService;

    @Autowired
    private QuotationNumberSequenceRepository sequenceRepository;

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

    @Autowired
    private ItemRepository itemRepository;

    @Test
    @Transactional
    @DisplayName("1-4 & 6: Admin and Employee share global sequential quotation numbering, preview matches, edit/resume preserves number, and deleted numbers are never reused")
    public void testSharedSequentialPreviewEditDeleteAndNoManualOverride() throws Exception {
        long ts = System.nanoTime();

        Branch branch = new Branch();
        branch.setName("SeqBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User admin = new User();
        admin.setName("Admin Seq");
        admin.setEmail("admin.seq." + ts + "@test.com");
        admin.setPassword("secret");
        admin.setRole(Role.SUPER_ADMIN);
        admin.setBranch(branch);
        admin.setActive(true);
        admin = userRepository.save(admin);

        User emp = new User();
        emp.setName("Emp Seq");
        emp.setEmail("emp.seq." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer cust = new Customer();
        cust.setName("Arun Kumar");
        cust.setPhone("9876501234");
        cust.setBranch(branch);
        cust.setActive(true);
        cust = customerRepository.save(cust);

        WorkCategory cat = new WorkCategory();
        cat.setName("SEQ CAT " + ts);
        cat.setActive(true);
        cat.setDisplayOrder(1);
        cat = workCategoryRepository.save(cat);

        Division div = new Division();
        div.setName("SEQ DIV");
        div.setWorkCategory(cat);
        div.setActive(true);
        div.setDisplayOrder(1);
        div = divisionRepository.save(div);

        Material mat = new Material();
        mat.setName("SEQ MAT");
        mat.setDivision(div);
        mat.setPricingGrade(PricingMode.PREMIUM);
        mat.setMeasurementType(MeasurementType.FILES);
        mat.setUnit("Files");
        mat.setRate(new BigDecimal("500.00"));
        mat.setActive(true);
        mat = materialRepository.save(mat);

        Authentication adminAuth = new UsernamePasswordAuthenticationToken(
                admin.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        MockHttpServletRequest jsonReq = new MockHttpServletRequest();
        jsonReq.addHeader("Accept", MediaType.APPLICATION_JSON_VALUE);

        long baseline = Math.max(
                sequenceRepository.findById(QuotationNumberSequence.GLOBAL_SEQUENCE_ID)
                        .map(QuotationNumberSequence::getLastValue).orElse(0L),
                quotationNumberGeneratorService.findMaxExistingSequenceValue()
        );
        String expected1 = QuotationNumberGeneratorService.formatQuotationNumber(baseline + 1);
        String expected2 = QuotationNumberGeneratorService.formatQuotationNumber(baseline + 2);
        String expected3 = QuotationNumberGeneratorService.formatQuotationNumber(baseline + 3);
        String expected4 = QuotationNumberGeneratorService.formatQuotationNumber(baseline + 4);
        String expected5 = QuotationNumberGeneratorService.formatQuotationNumber(baseline + 5);

        // Both Admin and Employee creation forms preview the exact next global number
        Model adminModel = new ConcurrentModel();
        adminBuilderController.builder(branch.getId(), adminModel);
        assertEquals(expected1, adminModel.getAttribute("nextQuotationNumber"));

        Model empModel = new ConcurrentModel();
        employeeQuotationController.builder(null, null, null, null, branch.getId(), empAuth, empModel);
        assertEquals(expected1, empModel.getAttribute("nextQuotationNumber"));

        // 1. Admin creates quotation -> receives baseline + 1
        ResponseEntity<?> adminResp1 = (ResponseEntity<?>) adminBuilderController.save(
                buildSampleRequest(null, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, adminAuth, new RedirectAttributesModelMap());
        Map<?, ?> adminBody1 = (Map<?, ?>) adminResp1.getBody();
        String qNum1 = String.valueOf(adminBody1.get("quotationNumber"));
        Long qId1 = ((Number) adminBody1.get("quotationId")).longValue();
        assertEquals(expected1, qNum1);

        // 2. Employee creates quotation -> receives baseline + 2 (shared sequence!)
        ResponseEntity<?> empResp2 = (ResponseEntity<?>) employeeQuotationController.saveBuilderQuotation(
                buildSampleRequest(null, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, empAuth, new RedirectAttributesModelMap());
        Map<?, ?> empBody2 = (Map<?, ?>) empResp2.getBody();
        String qNum2 = String.valueOf(empBody2.get("quotationNumber"));
        Long qId2 = ((Number) empBody2.get("quotationId")).longValue();
        assertEquals(expected2, qNum2);

        // 3. Admin creates another quotation -> receives baseline + 3
        ResponseEntity<?> adminResp3 = (ResponseEntity<?>) adminBuilderController.save(
                buildSampleRequest(null, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, adminAuth, new RedirectAttributesModelMap());
        Map<?, ?> adminBody3 = (Map<?, ?>) adminResp3.getBody();
        String qNum3 = String.valueOf(adminBody3.get("quotationNumber"));
        Long qId3 = ((Number) adminBody3.get("quotationId")).longValue();
        assertEquals(expected3, qNum3);

        // 3b. Manual input in legacy /admin/quotations/save cannot forge or override global auto-generated number
        quotationController.saveQuotation(
                "MANUAL-HACK-999",
                cust.getId(),
                admin.getId(),
                branch.getId(),
                div.getId(),
                LocalDate.now().toString(),
                PricingMode.PREMIUM,
                "Requirements",
                "Notes",
                new RedirectAttributesModelMap()
        );
        Quotation q4 = quotationRepository.findByQuotationNumber(expected4).orElse(null);
        assertNotNull(q4, "Legacy admin save must assign next global sequence number " + expected4 + " regardless of manual input");
        assertTrue(quotationRepository.findByQuotationNumber("MANUAL-HACK-999").isEmpty());

        // 4. Edit & resume existing quotation -> number remains unchanged across auto-save, save, load, and PDF
        ResponseEntity<?> autoEditResp = adminBuilderController.autoSave(
                buildSampleRequest(qId1, cust, branch.getId(), cat.getId(), div.getId(), mat), adminAuth);
        assertEquals(qNum1, ((Map<?, ?>) autoEditResp.getBody()).get("quotationNumber"));

        ResponseEntity<?> editResp = (ResponseEntity<?>) adminBuilderController.save(
                buildSampleRequest(qId1, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, adminAuth, new RedirectAttributesModelMap());
        assertEquals(qNum1, ((Map<?, ?>) editResp.getBody()).get("quotationNumber"));

        ResponseEntity<?> empEditResp = (ResponseEntity<?>) employeeQuotationController.saveBuilderQuotation(
                buildSampleRequest(qId2, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, empAuth, new RedirectAttributesModelMap());
        assertEquals(qNum2, ((Map<?, ?>) empEditResp.getBody()).get("quotationNumber"));

        Model resumeAdminModel = new ConcurrentModel();
        adminBuilderController.builder(qId1, branch.getId(), resumeAdminModel);
        assertEquals(qNum1, resumeAdminModel.getAttribute("nextQuotationNumber"));

        Model resumeEmpModel = new ConcurrentModel();
        employeeQuotationController.builder(qId2, branch.getId(), empAuth, resumeEmpModel);
        assertEquals(qNum2, resumeEmpModel.getAttribute("nextQuotationNumber"));

        byte[] pdfBytes = quotationPdfController.downloadQuotationPdf(qId1, null).getBody();
        assertNotNull(pdfBytes);
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String page2 = new PdfTextExtractor(reader).getTextFromPage(2);
            assertTrue(page2.contains(qNum1), "Generated PDF must display unchanged quotation number " + qNum1);
        }

        // 6. Delete quotation 4 and create another -> deleted number is NEVER reused; next gets expected5
        quotationService.delete(q4.getId());
        quotationRepository.flush();
        assertTrue(quotationRepository.findByQuotationNumber(expected4).isEmpty());

        ResponseEntity<?> afterDeleteResp = (ResponseEntity<?>) employeeQuotationController.saveBuilderQuotation(
                buildSampleRequest(null, cust, branch.getId(), cat.getId(), div.getId(), mat), jsonReq, empAuth, new RedirectAttributesModelMap());
        String qNumAfterDelete = String.valueOf(((Map<?, ?>) afterDeleteResp.getBody()).get("quotationNumber"));
        assertEquals(expected5, qNumAfterDelete, "Deleted quotation number " + expected4 + " must never be reused");
    }

    @Test
    @Transactional
    @DisplayName("Existing high quotation number (e.g., 13530) continues sequentially from 13531")
    public void testContinuesFromHighestExistingQuotationNumber() {
        long ts = System.nanoTime();
        Branch branch = new Branch();
        branch.setName("HighSeqBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Emp HighSeq");
        emp.setEmail("emp.high." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Quotation existingHigh = new Quotation();
        existingHigh.setQuotationNumber("13530");
        existingHigh.setBranch(branch);
        existingHigh.setEmployee(emp);
        existingHigh.setQuotationDate(LocalDate.now());
        existingHigh.setPricingMode(PricingMode.PREMIUM);
        existingHigh.setStatus(QuotationStatus.WORKING);
        quotationRepository.saveAndFlush(existingHigh);

        String next = quotationNumberGeneratorService.generateNextQuotationNumber();
        assertEquals("QT-13531", next);
    }

    @Test
    @DisplayName("5: Simultaneous Admin and Employee quotation creation yields distinct sequential numbers without duplicates")
    public void testConcurrentAdminAndEmployeeCreationNeverProducesDuplicates() throws Exception {
        long ts = System.nanoTime();
        Long previousSeqVal = sequenceRepository.findById(QuotationNumberSequence.GLOBAL_SEQUENCE_ID)
                .map(QuotationNumberSequence::getLastValue)
                .orElse(null);

        Branch branch = new Branch();
        branch.setName("ConcBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.saveAndFlush(branch);

        User admin = new User();
        admin.setName("Conc Admin");
        admin.setEmail("conc.admin." + ts + "@test.com");
        admin.setPassword("secret");
        admin.setRole(Role.SUPER_ADMIN);
        admin.setBranch(branch);
        admin.setActive(true);
        admin = userRepository.saveAndFlush(admin);

        User emp = new User();
        emp.setName("Conc Emp");
        emp.setEmail("conc.emp." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.saveAndFlush(emp);

        Customer c1 = new Customer();
        c1.setName("Conc Cust One");
        c1.setPhone("9876540001");
        c1.setBranch(branch);
        c1.setActive(true);
        c1 = customerRepository.saveAndFlush(c1);

        Customer c2 = new Customer();
        c2.setName("Conc Cust Two");
        c2.setPhone("9876540002");
        c2.setBranch(branch);
        c2.setActive(true);
        c2 = customerRepository.saveAndFlush(c2);

        WorkCategory cat = new WorkCategory();
        cat.setName("CONC CAT " + ts);
        cat.setActive(true);
        cat.setDisplayOrder(1);
        cat = workCategoryRepository.saveAndFlush(cat);

        Division div1 = new Division();
        div1.setName("CONC DIV 1");
        div1.setWorkCategory(cat);
        div1.setActive(true);
        div1.setDisplayOrder(1);
        div1 = divisionRepository.saveAndFlush(div1);

        Division div2 = new Division();
        div2.setName("CONC DIV 2");
        div2.setWorkCategory(cat);
        div2.setActive(true);
        div2.setDisplayOrder(2);
        div2 = divisionRepository.saveAndFlush(div2);

        Item item1 = new Item();
        item1.setName("CONC ITEM 1");
        item1.setDivision(div1);
        item1.setActive(true);
        item1.setDisplayOrder(1);
        item1 = itemRepository.saveAndFlush(item1);

        Item item2 = new Item();
        item2.setName("CONC ITEM 2");
        item2.setDivision(div2);
        item2.setActive(true);
        item2.setDisplayOrder(1);
        item2 = itemRepository.saveAndFlush(item2);

        Material mat1 = new Material();
        mat1.setName("CONC MAT 1");
        mat1.setDivision(div1);
        mat1.setPricingGrade(PricingMode.PREMIUM);
        mat1.setMeasurementType(MeasurementType.FILES);
        mat1.setUnit("Files");
        mat1.setRate(new BigDecimal("500.00"));
        mat1.setActive(true);
        mat1 = materialRepository.saveAndFlush(mat1);

        Material mat2 = new Material();
        mat2.setName("CONC MAT 2");
        mat2.setDivision(div2);
        mat2.setPricingGrade(PricingMode.PREMIUM);
        mat2.setMeasurementType(MeasurementType.FILES);
        mat2.setUnit("Files");
        mat2.setRate(new BigDecimal("500.00"));
        mat2.setActive(true);
        mat2 = materialRepository.saveAndFlush(mat2);

        List<Long> createdQuotationIds = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            final Branch bFinal = branch;
            final User adminFinal = admin;
            final User empFinal = emp;
            final Customer c1Final = c1;
            final Customer c2Final = c2;
            final WorkCategory catFinal = cat;
            final Division d1Final = div1;
            final Division d2Final = div2;
            final Item i1Final = item1;
            final Item i2Final = item2;
            final Material m1Final = mat1;
            final Material m2Final = mat2;

            Future<String> adminFuture = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                AdminQuotationBuilderService.BuilderRequest req = buildSampleRequest(
                        null, c1Final, bFinal.getId(), catFinal.getId(), d1Final.getId(), i1Final.getId(), m1Final);
                Quotation q = builderService.save(req, adminFinal.getEmail());
                createdQuotationIds.add(q.getId());
                return q.getQuotationNumber();
            });

            Future<String> empFuture = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                AdminQuotationBuilderService.BuilderRequest req = buildSampleRequest(
                        null, c2Final, bFinal.getId(), catFinal.getId(), d2Final.getId(), i2Final.getId(), m2Final);
                Quotation q = builderService.save(req, empFinal.getEmail());
                createdQuotationIds.add(q.getId());
                return q.getQuotationNumber();
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            String numA = adminFuture.get(15, TimeUnit.SECONDS);
            String numB = empFuture.get(15, TimeUnit.SECONDS);

            assertNotNull(numA);
            assertNotNull(numB);
            assertNotEquals(numA, numB, "Simultaneous Admin and Employee creation must produce distinct quotation numbers");
            assertTrue(numA.startsWith("QT-") && numB.startsWith("QT-"));
        } finally {
            pool.shutdownNow();
            for (Long qId : createdQuotationIds) {
                try {
                    quotationService.delete(qId);
                } catch (Exception ignored) {}
            }
            try { customerRepository.deleteById(c1.getId()); } catch (Exception ignored) {}
            try { customerRepository.deleteById(c2.getId()); } catch (Exception ignored) {}
            try { materialRepository.deleteById(mat1.getId()); } catch (Exception ignored) {}
            try { materialRepository.deleteById(mat2.getId()); } catch (Exception ignored) {}
            try { itemRepository.deleteById(item1.getId()); } catch (Exception ignored) {}
            try { itemRepository.deleteById(item2.getId()); } catch (Exception ignored) {}
            try { divisionRepository.deleteById(div1.getId()); } catch (Exception ignored) {}
            try { divisionRepository.deleteById(div2.getId()); } catch (Exception ignored) {}
            try { workCategoryRepository.deleteById(cat.getId()); } catch (Exception ignored) {}
            try { userRepository.deleteById(admin.getId()); } catch (Exception ignored) {}
            try { userRepository.deleteById(emp.getId()); } catch (Exception ignored) {}
            try { branchRepository.deleteById(branch.getId()); } catch (Exception ignored) {}
            if (previousSeqVal != null) {
                sequenceRepository.findById(QuotationNumberSequence.GLOBAL_SEQUENCE_ID).ifPresent(seq -> {
                    seq.setLastValue(previousSeqVal);
                    sequenceRepository.saveAndFlush(seq);
                });
            }
        }
    }

    @Test
    @DisplayName("UI templates enforce read-only auto-generated quotation numbers instead of hardcoded editable fields")
    public void testTemplatesEnforceAutoGeneratedReadOnlyQuotationNumber() throws Exception {
        String adminBuilder = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        String empBuilder = Files.readString(Path.of("src/main/resources/templates/employee/quotation-builder.html"));
        String adminForm = Files.readString(Path.of("src/main/resources/templates/admin/quotation-form.html"));

        assertTrue(adminBuilder.contains("th:text=\"${nextQuotationNumber"));
        assertTrue(empBuilder.contains("th:text=\"${nextQuotationNumber"));
        int qNumIdx = adminForm.indexOf("id=\"quotationNumber\"");
        assertTrue(qNumIdx >= 0);
        String qNumSnippet = adminForm.substring(qNumIdx, adminForm.indexOf("</small>", qNumIdx));
        assertTrue(qNumSnippet.contains("readonly"));
        assertFalse(qNumSnippet.contains("th:readonly"));
    }

    private AdminQuotationBuilderService.BuilderRequest buildSampleRequest(
            Long quotationId,
            Customer cust,
            Long branchId,
            Long categoryId,
            Long divisionId,
            Material mat) {
        return buildSampleRequest(quotationId, cust, branchId, categoryId, divisionId, null, mat);
    }

    private AdminQuotationBuilderService.BuilderRequest buildSampleRequest(
            Long quotationId,
            Customer cust,
            Long branchId,
            Long categoryId,
            Long divisionId,
            Long itemId,
            Material mat) {
        AdminQuotationBuilderService.ItemRequest item = new AdminQuotationBuilderService.ItemRequest(
                categoryId,
                divisionId,
                itemId,
                mat.getId(),
                mat.getName(),
                null,
                null,
                null,
                null,
                Collections.emptyList(),
                MeasurementType.FILES,
                BigDecimal.ONE,
                null,
                new BigDecimal("500.00"),
                null,
                PricingMode.PREMIUM,
                mat.getId(),
                PricingMode.PREMIUM,
                mat.getName(),
                null,
                0
        );
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId,
                null,
                new AdminQuotationBuilderService.CustomerRequest(
                        cust.getId(),
                        cust.getName(),
                        cust.getPhone(),
                        cust.getEmail(),
                        cust.getAddress()
                ),
                branchId,
                LocalDate.now(),
                LocalDate.now().plusDays(365),
                PricingMode.PREMIUM,
                null,
                null,
                List.of(new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(item))),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true,
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                true
        );
    }
}
