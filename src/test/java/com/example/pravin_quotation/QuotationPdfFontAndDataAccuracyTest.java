package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationPdfController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.QuotationPdfService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationPdfFontAndDataAccuracyTest {

    @Autowired
    private QuotationPdfService quotationPdfService;

    @Autowired
    private QuotationPdfController quotationPdfController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRepository quotationRepository;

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
    private DivisionRepository divisionRepository;

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private MaterialOptionRepository materialOptionRepository;

    @Autowired
    private PricingRepository pricingRepository;

    @Autowired
    private DistrictPricingRepository districtPricingRepository;

    @Test
    @DisplayName("Admin and Employee PDFs embed Unicode Rupee font, strip category emojis, and render accurate data")
    void testAdminAndEmployeePdfUnicodeFontsAndEmojiHeadingCleanup() throws Exception {
        long ts = System.currentTimeMillis();

        Branch branch = new Branch();
        branch.setName("Test Branch " + ts);
        branch.setBranchAddress("Main Road, Kanyakumari");
        branch.setWhatsapp("9629667221");
        branch.setEmail("branch_" + ts + "@test.com");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        Customer customer = new Customer();
        customer.setName("Abishek Kumar");
        customer.setPhone("98765" + (ts % 100000));
        customer.setAddress("Arumanai");
        customer.setBranch(branch);
        customer = customerRepository.save(customer);

        User emp = new User();
        emp.setName("Emp PDF " + ts);
        emp.setEmail("emp_pdf_" + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        WorkCategory ceilingCat = workCategoryRepository.findByNameIgnoreCase("⭐ FALSE CEILING").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("⭐ FALSE CEILING " + ts);
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });

        WorkCategory bedroomCat = workCategoryRepository.findByNameIgnoreCase("🛏️ BEDROOM").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("🛏️ BEDROOM " + ts);
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });

        Division ceilingDiv = new Division();
        ceilingDiv.setName("BEDROOM FALSE CEILING " + ts);
        ceilingDiv.setWorkCategory(ceilingCat);
        ceilingDiv.setActive(true);
        ceilingDiv = divisionRepository.save(ceilingDiv);

        Division bayDiv = new Division();
        bayDiv.setName("BAY WINDOW " + ts);
        bayDiv.setWorkCategory(bedroomCat);
        bayDiv.setActive(true);
        bayDiv = divisionRepository.save(bayDiv);

        Material mat = new Material();
        mat.setName("GYPSUM BOARD");
        mat.setDivision(ceilingDiv);
        mat.setFormula("L × W");
        mat.setUnit("Sq.ft");
        mat.setMeasurementType(MeasurementType.SQFT);
        mat.setPricingGrade(PricingMode.MIDDLE);
        mat.setActive(true);
        mat = materialRepository.save(mat);

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-ACC-" + ts);
        q.setCustomer(customer);
        q.setBranch(branch);
        q.setEmployee(emp);
        q.setPricingMode(PricingMode.MIDDLE);
        q.setQuotationDate(LocalDate.of(2026, 12, 14));
        q.setStatus(QuotationStatus.PENDING);
        q.setSubtotal(new BigDecimal("15000.00"));
        q.setGstPercentage(new BigDecimal("10.00"));
        q.setGstAmount(new BigDecimal("1500.00"));
        q.setTotalAmount(new BigDecimal("15000.00"));
        q.setGrandTotal(new BigDecimal("16500.00"));
        q = quotationRepository.save(q);

        QuotationRoom r1 = new QuotationRoom();
        r1.setQuotation(q);
        r1.setFloor("Ground Floor");
        r1.setRoom("Room 1");
        r1.setActive(true);
        r1 = quotationRoomRepository.save(r1);

        QuotationItem i1 = new QuotationItem();
        i1.setQuotationRoom(r1);
        i1.setWorkCategory(ceilingCat);
        i1.setDivision(ceilingDiv);
        i1.setMaterial(mat);
        i1.setSpecification("SAINT GOBIN GYPSUM BOARD.\n16MM THICKNESS.");
        i1.setFormula("L × W");
        i1.setLengthValue(new BigDecimal("50"));
        i1.setWidthValue(new BigDecimal("10"));
        i1.setCalculatedSqft(new BigDecimal("50.00"));
        i1.setRate(new BigDecimal("100.00"));
        i1.setAmount(new BigDecimal("5000.00"));
        i1.setOfferPrice(new BigDecimal("5000.00"));
        i1.setPricingMode(PricingMode.MIDDLE);
        i1.setMeasurementType(MeasurementType.SQFT);
        i1.setActive(true);
        quotationItemRepository.save(i1);

        QuotationRoom r2 = new QuotationRoom();
        r2.setQuotation(q);
        r2.setFloor("4th Floor");
        r2.setRoom("Room 7");
        r2.setActive(true);
        r2 = quotationRoomRepository.save(r2);

        QuotationItem i2 = new QuotationItem();
        i2.setQuotationRoom(r2);
        i2.setWorkCategory(bedroomCat);
        i2.setDivision(bayDiv);
        i2.setMaterial(mat);
        i2.setSpecification("MARINE PLY 710 GRADE");
        i2.setFormula("(L + W) × H");
        i2.setLengthValue(new BigDecimal("40"));
        i2.setWidthValue(new BigDecimal("20"));
        i2.setHeightValue(new BigDecimal("10"));
        i2.setCalculatedSqft(new BigDecimal("100.00"));
        i2.setRate(new BigDecimal("100.00"));
        i2.setAmount(new BigDecimal("12000.00"));
        i2.setOfferPrice(new BigDecimal("10000.00"));
        i2.setPricingMode(PricingMode.MIDDLE);
        i2.setMeasurementType(MeasurementType.SQFT);
        i2.setActive(true);
        quotationItemRepository.save(i2);

        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        ResponseEntity<byte[]> adminResp = quotationPdfController.downloadQuotationPdf(q.getId(), null);
        ResponseEntity<byte[]> empResp = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth);

        assertEquals(200, adminResp.getStatusCode().value());
        assertEquals(200, empResp.getStatusCode().value());

        byte[] adminBytes = adminResp.getBody();
        byte[] empBytes = empResp.getBody();
        assertNotNull(adminBytes);
        assertNotNull(empBytes);

        // Verify embedded DejaVuSansCondensed fonts are present and no Rs. fallback occurred
        String rawPdf = new String(adminBytes, StandardCharsets.ISO_8859_1);
        assertTrue(rawPdf.contains("DejaVuSansCondensed"), "PDF must embed DejaVuSansCondensed font");

        String adminPage2 = extractPageText(adminBytes, 2);
        String empPage2 = extractPageText(empBytes, 2);

        assertEquals(adminPage2, empPage2, "Admin and Employee PDFs must render identical Page 2 text");
        assertTrue(adminPage2.contains("₹"), "PDF must render Unicode Rupee symbol ₹");
        assertFalse(adminPage2.contains("Rs."), "PDF must not fall back to Rs. when Unicode font is loaded");

        // Emojis and room numbers stripped cleanly and headings formatted in Title Case
        assertTrue(adminPage2.contains("False Ceiling"), "Category heading must strip star emoji and format cleanly");
        assertTrue(adminPage2.contains("Bedroom"), "Bedroom heading must strip emoji and format cleanly");
        assertFalse(adminPage2.contains("Room 7"), "PDF must not include room label in category heading");
        assertFalse(adminPage2.contains("⭐"), "PDF must not contain raw star emoji");

        // Accurate amounts & totals
        assertTrue(adminPage2.contains("17,000.00"), "Price total must be 17,000.00 (5,000 + 12,000)");
        assertTrue(adminPage2.contains("15,000.00"), "Offer Price total / Subtotal must be 15,000.00");
        assertTrue(adminPage2.contains("1,500.00"), "GST 10% must be 1,500.00");
        assertTrue(adminPage2.contains("16,500.00"), "Grand Total must be 16,500.00");
    }

    @Test
    @DisplayName("Child quotation preserves original Price vs Offer Price and grade-switched PDF recalculates GST")
    void testChildQuotationPriceVsOfferAndGradeSwitchGstRecalculation() throws Exception {
        long ts = System.currentTimeMillis();

        Branch branch = new Branch();
        branch.setName("Switch Branch " + ts);
        branch.setBranchAddress("Main St");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        Customer customer = new Customer();
        customer.setName("Test Cust " + ts);
        customer.setPhone("91234" + (ts % 100000));
        customer.setAddress("Nagercoil");
        customer.setBranch(branch);
        customer = customerRepository.save(customer);

        WorkCategory cat = workCategoryRepository.findByNameIgnoreCase("🍳 MODULAR KITCHEN").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("🍳 MODULAR KITCHEN " + ts);
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });

        Division div = new Division();
        div.setName("BASE CABINET " + ts);
        div.setWorkCategory(cat);
        div.setActive(true);
        div = divisionRepository.save(div);

        User emp = new User();
        emp.setName("Switch Emp " + ts);
        emp.setEmail("sw_emp_" + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Material premMat = new Material();
        premMat.setName("PREMIUM PLY");
        premMat.setDivision(div);
        premMat.setPricingGrade(PricingMode.PREMIUM);
        premMat.setFormula("L × W");
        premMat.setUnit("Sq.ft");
        premMat.setMeasurementType(MeasurementType.SQFT);
        premMat.setActive(true);
        premMat = materialRepository.save(premMat);

        MaterialOption premOpt = new MaterialOption();
        premOpt.setName("Gloss");
        premOpt.setMaterial(premMat);
        premOpt.setActive(true);
        premOpt = materialOptionRepository.save(premOpt);

        Pricing premPricing = new Pricing();
        premPricing.setMaterialOption(premOpt);
        premPricing.setPricingMode(PricingMode.PREMIUM);
        premPricing.setRate(new BigDecimal("1000.00"));
        premPricing.setFormula("L × W");
        premPricing.setUnit("Sq.ft");
        premPricing.setActive(true);
        premPricing = pricingRepository.save(premPricing);

        DistrictPricing dpPrem = new DistrictPricing();
        dpPrem.setBranch(branch);
        dpPrem.setPricing(premPricing);
        dpPrem.setRate(new BigDecimal("1000.00"));
        dpPrem.setActive(true);
        districtPricingRepository.save(dpPrem);

        Material midMat = new Material();
        midMat.setName("MIDDLE PLY");
        midMat.setDivision(div);
        midMat.setPricingGrade(PricingMode.MIDDLE);
        midMat.setFormula("L × W");
        midMat.setUnit("Sq.ft");
        midMat.setMeasurementType(MeasurementType.SQFT);
        midMat.setActive(true);
        midMat = materialRepository.save(midMat);

        MaterialOption midOpt = new MaterialOption();
        midOpt.setName("Matte");
        midOpt.setMaterial(midMat);
        midOpt.setActive(true);
        midOpt = materialOptionRepository.save(midOpt);

        Pricing midPricing = new Pricing();
        midPricing.setMaterialOption(midOpt);
        midPricing.setPricingMode(PricingMode.MIDDLE);
        midPricing.setRate(new BigDecimal("500.00"));
        midPricing.setFormula("L × W");
        midPricing.setUnit("Sq.ft");
        midPricing.setActive(true);
        midPricing = pricingRepository.save(midPricing);

        DistrictPricing dpMid = new DistrictPricing();
        dpMid.setBranch(branch);
        dpMid.setPricing(midPricing);
        dpMid.setRate(new BigDecimal("500.00"));
        dpMid.setActive(true);
        districtPricingRepository.save(dpMid);

        // 1. Parent + child quotation test (original Price 10,000 vs Offer Price 8,000)
        Quotation parent = new Quotation();
        parent.setQuotationNumber("QT-CH-" + ts);
        parent.setCustomer(customer);
        parent.setBranch(branch);
        parent.setEmployee(emp);
        parent.setPricingMode(PricingMode.PREMIUM);
        parent.setQuotationDate(LocalDate.of(2026, 12, 14));
        parent.setStatus(QuotationStatus.PENDING);
        parent.setSubtotal(new BigDecimal("8000.00"));
        parent.setTotalAmount(new BigDecimal("8000.00"));
        parent.setGstPercentage(new BigDecimal("18.00"));
        parent.setGstAmount(new BigDecimal("1440.00"));
        parent.setGrandTotal(new BigDecimal("9440.00"));
        parent.setChildQuotations(new ArrayList<>());
        parent = quotationRepository.save(parent);

        Quotation childMid = new Quotation();
        childMid.setQuotationNumber("QT-CH-M-" + ts);
        childMid.setParent(parent);
        childMid.setCustomer(customer);
        childMid.setBranch(branch);
        childMid.setEmployee(emp);
        childMid.setPricingMode(PricingMode.MIDDLE);
        childMid.setQuotationDate(LocalDate.of(2026, 12, 14));
        childMid.setStatus(QuotationStatus.PENDING);
        childMid.setSubtotal(new BigDecimal("8000.00"));
        childMid.setTotalAmount(new BigDecimal("8000.00"));
        childMid.setGstPercentage(new BigDecimal("10.00"));
        childMid.setGstAmount(new BigDecimal("800.00"));
        childMid.setGrandTotal(new BigDecimal("8800.00"));
        childMid = quotationRepository.save(childMid);
        parent.getChildQuotations().add(childMid);

        QuotationRoom childRoom = new QuotationRoom();
        childRoom.setQuotation(childMid);
        childRoom.setFloor("Ground Floor");
        childRoom.setRoom("1");
        childRoom.setActive(true);
        childRoom = quotationRoomRepository.save(childRoom);

        QuotationItem childItem = new QuotationItem();
        childItem.setQuotationRoom(childRoom);
        childItem.setWorkCategory(cat);
        childItem.setDivision(div);
        childItem.setMaterial(midMat);
        childItem.setMaterialOption(midOpt);
        childItem.setFormula("L × W");
        childItem.setLengthValue(new BigDecimal("144"));
        childItem.setWidthValue(new BigDecimal("20"));
        childItem.setCalculatedSqft(new BigDecimal("20.00"));
        childItem.setRate(new BigDecimal("500.00"));
        childItem.setAmount(new BigDecimal("10000.00"));
        childItem.setOfferPrice(new BigDecimal("8000.00"));
        childItem.setPricingMode(PricingMode.MIDDLE);
        childItem.setMeasurementType(MeasurementType.SQFT);
        childItem.setActive(true);
        quotationItemRepository.save(childItem);

        byte[] childPdf = quotationPdfService.generateQuotationPdf(parent.getId(), PricingMode.MIDDLE);
        String childPage2 = extractPageText(childPdf, 2);
        assertTrue(childPage2.contains("10,000.00"), "Child PDF must retain original PRICE 10,000.00");
        assertTrue(childPage2.contains("8,000.00"), "Child PDF must display OFFER PRICE 8,000.00");

        // 2. Grade-switched single quotation (PREMIUM -> MIDDLE without child quotations): GST must recalculate
        Quotation singlePrem = new Quotation();
        singlePrem.setQuotationNumber("QT-SW-" + ts);
        singlePrem.setCustomer(customer);
        singlePrem.setBranch(branch);
        singlePrem.setEmployee(emp);
        singlePrem.setPricingMode(PricingMode.PREMIUM);
        singlePrem.setQuotationDate(LocalDate.of(2026, 12, 14));
        singlePrem.setStatus(QuotationStatus.PENDING);
        singlePrem.setSubtotal(new BigDecimal("10000.00"));
        singlePrem.setTotalAmount(new BigDecimal("10000.00"));
        singlePrem.setGstPercentage(new BigDecimal("10.00"));
        singlePrem.setGstAmount(new BigDecimal("1000.00"));
        singlePrem.setGrandTotal(new BigDecimal("11000.00"));
        singlePrem = quotationRepository.save(singlePrem);

        QuotationRoom swRoom = new QuotationRoom();
        swRoom.setQuotation(singlePrem);
        swRoom.setFloor("Ground Floor");
        swRoom.setRoom("1");
        swRoom.setActive(true);
        swRoom = quotationRoomRepository.save(swRoom);

        QuotationItem swItem = new QuotationItem();
        swItem.setQuotationRoom(swRoom);
        swItem.setWorkCategory(cat);
        swItem.setDivision(div);
        swItem.setMaterial(premMat);
        swItem.setMaterialOption(premOpt);
        swItem.setFormula("L × W");
        swItem.setLengthValue(new BigDecimal("144"));
        swItem.setWidthValue(new BigDecimal("10"));
        swItem.setCalculatedSqft(new BigDecimal("10.00"));
        swItem.setRate(new BigDecimal("1000.00"));
        swItem.setAmount(new BigDecimal("10000.00"));
        swItem.setOfferPrice(new BigDecimal("10000.00"));
        swItem.setPricingMode(PricingMode.PREMIUM);
        swItem.setMeasurementType(MeasurementType.SQFT);
        swItem.setActive(true);
        quotationItemRepository.save(swItem);

        // Switch to MIDDLE: 10.00 sqft * 500 = 5,000.00 -> 10% GST = 500.00 -> Grand Total = 5,500.00
        byte[] switchedPdf = quotationPdfService.generateQuotationPdf(singlePrem.getId(), PricingMode.MIDDLE);
        String switchedPage2 = extractPageText(switchedPdf, 2);
        assertTrue(switchedPage2.contains("5,000.00"), "Switched PDF Subtotal must be 5,000.00");
        assertTrue(switchedPage2.contains("500.00"), "Switched PDF GST (10% of 5,000) must recalculate to 500.00");
        assertTrue(switchedPage2.contains("5,500.00"), "Switched PDF Grand Total must be 5,500.00");
        assertFalse(switchedPage2.contains("1,000.00"), "Switched PDF must not retain old PREMIUM GST 1,000.00");
    }

    private String extractPageText(byte[] pdfBytes, int pageNum) throws Exception {
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            return extractor.getTextFromPage(pageNum);
        } finally {
            reader.close();
        }
    }
}
