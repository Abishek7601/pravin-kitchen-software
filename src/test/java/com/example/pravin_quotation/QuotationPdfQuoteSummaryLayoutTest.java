package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationPdfController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationPdfQuoteSummaryLayoutTest {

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

    @Test
    @DisplayName("Admin and Employee PDFs render # ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE layout with floor/category groupings, formula sizes, Rooms Subtotal, and Grand Total")
    public void testAdminAndEmployeeQuoteSummaryTableLayoutMatchesScreenshot() throws Exception {
        long ts = System.nanoTime();

        Branch branch = new Branch();
        branch.setName("PdfLayoutBranch-" + ts);
        branch.setBranchAddress("Azhagiamandapam, Kanyakumari Dist - 629167");
        branch.setWhatsapp("9488081763");
        branch.setEmail("pravinkitchens@gmail.com");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Employee PDF");
        emp.setEmail("emp.pdf." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer customer = new Customer();
        customer.setName("Abishek S R");
        customer.setPhone("9876543210");
        customer.setAddress("Marthandam");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        WorkCategory catKitchen = saveCategory("MODULAR KITCHEN", 1);
        WorkCategory catBedroom = saveCategory("BEDROOM", 2);
        WorkCategory catFoyer = saveCategory("FOYER", 3);

        Division divBaseCabinet = saveDivision("BASE CABINET", catKitchen, 1);
        Division divHinged = saveDivision("HINGED WARDROBE", catBedroom, 1);
        Division divSliding = saveDivision("SLIDING WARDROBE", catBedroom, 2);
        Division divShoeRack = saveDivision("SHOE RACK", catFoyer, 1);

        Material matBox = saveMaterial("ENGINEERING WOOD BOX TYPE (PREMIUM)", divBaseCabinet, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("1000.00"));
        Material matDoor = saveMaterial("ENGINEERING WOOD DOOR TYPE (PREMIUM)", divBaseCabinet, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("800.00"));
        Material matParticle = saveMaterial("PRE-LAMINATED PARTICLE BOARD (PREMIUM)", divHinged, "L × W", MeasurementType.SQFT, new BigDecimal("80.00"));
        Material matMdf = saveMaterial("MDF BOARD (PREMIUM)", divSliding, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("70.00"));
        Material matFoyer = saveMaterial("MARINE PLY LAMINATION DOOR TYPE (PREMIUM)", divShoeRack, "L × H", MeasurementType.SQFT, new BigDecimal("1800.00"));

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-LAYOUT-" + ts);
        q.setCustomer(customer);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setValidUntil(LocalDate.now().plusDays(365));
        q.setPricingMode(PricingMode.PREMIUM);
        q.setSelectedGrade(PricingMode.PREMIUM);
        q.setStatus(QuotationStatus.WORKING);
        q.setShowSize(true);
        q.setShowSqft(true);
        // Room 1: 13690 (None) + 6916 (-5% of 7280) = 20606; Room 2: 1124.80 + 1487.50 + 9000 (-10% of 10000) = 11612.30
        q.setSubtotal(new BigDecimal("32218.30"));
        q.setTotalAmount(new BigDecimal("32218.30"));
        q.setGrandTotal(new BigDecimal("32218.30"));
        q = quotationRepository.save(q);

        // Floor 1: Ground Floor
        QuotationRoom groundRoom = new QuotationRoom();
        groundRoom.setQuotation(q);
        groundRoom.setFloor("Ground Floor");
        groundRoom.setRoom("Room 1");
        groundRoom.setActive(true);
        groundRoom = quotationRoomRepository.save(groundRoom);

        saveItem(groundRoom, catKitchen, divBaseCabinet, matBox, "(L + W) × H",
                "24", "34", "34", "13.69", "1000.00", "13690.00", "13690.00", "Bye");
        saveItem(groundRoom, catKitchen, divBaseCabinet, matDoor, "(L + W) × H",
                "34", "23", "23", "9.10", "800.00", "7280.00", "6916.00", "20mm Thickness");

        // Floor 2: 9th Floor
        QuotationRoom ninthRoom = new QuotationRoom();
        ninthRoom.setQuotation(q);
        ninthRoom.setFloor("9th Floor");
        ninthRoom.setRoom("Room 2");
        ninthRoom.setActive(true);
        ninthRoom = quotationRoomRepository.save(ninthRoom);

        saveItem(ninthRoom, catBedroom, divHinged, matParticle, "L × W",
                "45", "45", "0", "14.06", "80.00", "1124.80", "1124.80", "");
        saveItem(ninthRoom, catBedroom, divSliding, matMdf, "(L + W) × H",
                "56", "34", "34", "21.25", "70.00", "1487.50", "1487.50", "");
        saveItem(ninthRoom, catFoyer, divShoeRack, matFoyer, "L × H",
                "34", "0", "23", "5.43", "1800.00", "10000.00", "9000.00", "Marine Ply 710 Grade, 16mm Thickness");

        // Generate Admin PDF & Employee PDF through actual controller endpoints
        ResponseEntity<byte[]> adminResp = quotationPdfController.downloadQuotationPdf(q.getId(), null);
        byte[] adminPdf = adminResp.getBody();
        assertNotNull(adminPdf);

        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        ResponseEntity<byte[]> empResp = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth);
        byte[] empPdf = empResp.getBody();
        assertNotNull(empPdf);

        // Write sample 5-item PDFs to artifact scratch folder for verification
        Path scratchDir = Path.of("C:/Users/klass/.gemini/antigravity/brain/7ede9cf4-5043-4814-b009-91d49692bee9/scratch");
        Files.createDirectories(scratchDir);
        Files.write(scratchDir.resolve("sample_5item_admin.pdf"), adminPdf);
        Files.write(scratchDir.resolve("sample_5item_employee.pdf"), empPdf);

        for (byte[] pdfBytes : List.of(adminPdf, empPdf)) {
            PdfReader reader = new PdfReader(pdfBytes);
            int numPages = reader.getNumberOfPages();
            assertTrue(numPages >= 8, "PDF must contain at least 8 pages, got: " + numPages);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder summaryAll = new StringBuilder();
            for (int p = 2; p <= numPages - 6; p++) {
                summaryAll.append(extractor.getTextFromPage(p)).append(" ");
            }
            String page2 = extractor.getTextFromPage(2);
            String normalized = summaryAll.toString().replaceAll("\\s+", " ").trim();

            // 1. Columns in order: # ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE
            assertTrue(page2.replaceAll("\\s+", " ").contains("# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"),
                    "Header must display '# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE' in order, got: " + page2);
            assertFalse(normalized.contains("WORK TYPE"), "Old header WORK TYPE must not appear");
            assertFalse(normalized.contains("MATERIALS"), "Old header MATERIALS must not appear");

            // 2. Floor headings in saved order
            int groundIdx = normalized.indexOf("GROUND FLOOR");
            int ninthIdx = normalized.indexOf("9TH FLOOR");
            assertTrue(groundIdx >= 0 && ninthIdx > groundIdx, "Floors must appear in saved order (GROUND FLOOR before 9TH FLOOR)");

            // 3. Category headings
            assertTrue(normalized.contains("MODULAR KITCHEN"));
            assertTrue(normalized.contains("BEDROOM"));
            assertTrue(normalized.contains("FOYER"));

            // 4. Material rows & Work Type names without grade labels (Work Type heading once above; S.No. for EVERY material row: 1..5)
            assertEquals(1, countOccurrences(normalized, "BASE CABINET"), "Contiguous Work Type BASE CABINET must appear only once");
            assertTrue(normalized.contains("BASE CABINET 1 ENGINEERING WOOD BOX TYPE"));
            assertTrue(normalized.contains("2 ENGINEERING WOOD DOOR TYPE"));
            assertTrue(normalized.contains("HINGED WARDROBE 3 PRE-LAMINATED PARTICLE BOARD"));
            assertTrue(normalized.contains("SLIDING WARDROBE 4 MDF BOARD"));
            assertTrue(normalized.contains("SHOE RACK 5 MARINE PLY LAMINATION DOOR TYPE"));
            assertFalse(normalized.contains("1 BASE CABINET"), "S.No. must align with Material row, not Work Type heading");
            assertFalse(normalized.contains(" 6 MARINE PLY LAMINATION"), "5 material rows must number 1..5");
            assertTrue(normalized.contains("HINGED WARDROBE"));
            assertTrue(normalized.contains("SLIDING WARDROBE"));
            assertTrue(normalized.contains("SHOE RACK"));
            assertTrue(normalized.contains("ENGINEERING WOOD BOX TYPE"));
            assertTrue(normalized.contains("ENGINEERING WOOD DOOR TYPE"));
            assertTrue(normalized.contains("PRE-LAMINATED PARTICLE BOARD"));
            assertTrue(normalized.contains("MDF BOARD"));
            assertTrue(normalized.contains("MARINE PLY LAMINATION DOOR TYPE"));
            assertFalse(normalized.contains("(PREMIUM)"));
            assertFalse(normalized.contains("(MIDDLE)"));
            assertFalse(normalized.contains("(ECONOMY)"));

            // 5. Formula-based dimensions (no unused 0 or 0.00 values)
            assertTrue(normalized.contains("(L: 24 + W: 34) × H: 34"));
            assertTrue(normalized.contains("(L: 34 + W: 23) × H: 23"));
            assertTrue(normalized.contains("L: 45 × W: 45"));
            assertTrue(normalized.contains("L: 34 × H: 23"));
            assertFalse(normalized.contains("H: 0"));
            assertFalse(normalized.contains("W: 0"));
            assertFalse(normalized.contains("0.00 in."));

            // 6. No Rooms Subtotal rows + Original Amount vs Offer Price + All 3 Discount Options per row + GRAND TOTAL
            assertFalse(normalized.contains("Rooms Subtotal"), "Rooms Subtotal must be completely removed from PDF");
            assertTrue(normalized.contains("Subtotal"), "Main financial Subtotal must remain in financial summary");
            assertTrue(normalized.contains("GRAND TOTAL"));
            assertFalse(normalized.contains("Rooms + Accessories"), "Old label suffix '(Rooms + Accessories)' must be removed");
            assertTrue(normalized.contains("BASE CABINET 1 ENGINEERING WOOD BOX TYPE"), "Work Type heading must precede S.No. aligned with first Material");
            assertTrue(normalized.contains("2 ENGINEERING WOOD DOOR TYPE"), "Second material under BASE CABINET must have S.No. 2");
            assertTrue(normalized.contains("HINGED WARDROBE 3 PRE-LAMINATED PARTICLE BOARD"));
            assertTrue(normalized.contains("SLIDING WARDROBE 4 MDF BOARD"));
            assertTrue(normalized.contains("SHOE RACK 5 MARINE PLY LAMINATION DOOR TYPE"));
            assertTrue(normalized.contains("6,916.00"), "5% Offer Price 6,916.00 missing");
            assertTrue(normalized.contains("10,000.00"), "Original Amount 10,000.00 missing");
            assertTrue(normalized.contains("9,000.00"), "Offer Price 9,000.00 missing");
            assertEquals(0, countOccurrences(normalized, "-5%"), "Discount -5% labels must be removed from PDF");
            assertEquals(0, countOccurrences(normalized, "-10%"), "Discount -10% labels must be removed from PDF");
            assertEquals(0, countOccurrences(normalized, "None"), "Discount None labels must be removed from PDF");
            assertTrue(normalized.contains("GRAND TOTAL"));
            assertTrue(normalized.contains("32,218.30"));

            reader.close();
        }
    }

    @Test
    @DisplayName("PDF Quote Summary handles repeated categories across floors, Qty items, and showSize/showSqft toggles consistently for Admin and Employee")
    public void testRepeatedCategoriesAndToggleCombinations() throws Exception {
        long ts = System.nanoTime();
        Branch branch = new Branch();
        branch.setName("ToggleBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Emp Toggle");
        emp.setEmail("emp.tog." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer customer = new Customer();
        customer.setName("John David");
        customer.setPhone("9876543211");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        WorkCategory catBedroom = saveCategory("BEDROOM", 1);
        WorkCategory catCeiling = saveCategory("FALSE CEILING", 2);
        Division divWardrobe = saveDivision("WARDROBE", catBedroom, 1);
        Division divCeiling = saveDivision("GYPSUM CEILING", catCeiling, 1);
        Material matWardrobe = saveMaterial("MDF BOARD (ECONOMY)", divWardrobe, "L × W", MeasurementType.SQFT, new BigDecimal("500.00"));
        Material matAccessory = saveMaterial("PLAIN BASKET (ECONOMY)", divCeiling, null, MeasurementType.QUANTITY, new BigDecimal("1000.00"));

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-TOG-" + ts);
        q.setCustomer(customer);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setPricingMode(PricingMode.ECONOMY);
        q.setSelectedGrade(PricingMode.ECONOMY);
        q.setStatus(QuotationStatus.WORKING);
        q.setShowSize(false);
        q.setShowSqft(false);
        q.setSubtotal(new BigDecimal("4000.00"));
        q.setTotalAmount(new BigDecimal("4000.00"));
        q.setGrandTotal(new BigDecimal("4000.00"));
        q = quotationRepository.save(q);

        QuotationRoom r1 = new QuotationRoom();
        r1.setQuotation(q);
        r1.setFloor("Ground Floor");
        r1.setRoom("Room 1");
        r1.setActive(true);
        r1 = quotationRoomRepository.save(r1);
        saveItem(r1, catBedroom, divWardrobe, matWardrobe, "L × W",
                "24", "34", "0", "5.67", "500.00", "2000.00", "2000.00", "Wardrobe spec");

        QuotationRoom r2 = new QuotationRoom();
        r2.setQuotation(q);
        r2.setFloor("1st Floor");
        r2.setRoom("Room 2");
        r2.setActive(true);
        r2 = quotationRoomRepository.save(r2);
        saveItem(r2, catBedroom, divWardrobe, matWardrobe, "L × W",
                "30", "30", "0", "6.25", "500.00", "1000.00", "1000.00", "Second bedroom");

        QuotationItem qtyItem = new QuotationItem();
        qtyItem.setQuotationRoom(r2);
        qtyItem.setWorkCategory(catCeiling);
        qtyItem.setDivision(divCeiling);
        qtyItem.setMaterial(matAccessory);
        qtyItem.setMeasurementType(MeasurementType.QUANTITY);
        qtyItem.setQuantity(new BigDecimal("2"));
        qtyItem.setRate(new BigDecimal("500.00"));
        qtyItem.setAmount(new BigDecimal("1000.00"));
        qtyItem.setOfferPrice(new BigDecimal("1000.00"));
        qtyItem.setActive(true);
        quotationItemRepository.save(qtyItem);

        byte[] adminPdf = quotationPdfController.downloadQuotationPdf(q.getId(), null).getBody();
        assertNotNull(adminPdf);
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        byte[] empPdf = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth).getBody();
        assertNotNull(empPdf);

        for (byte[] pdf : List.of(adminPdf, empPdf)) {
            PdfReader reader = new PdfReader(pdf);
            String page2 = new PdfTextExtractor(reader).getTextFromPage(2).replaceAll("\\s+", " ").trim();
            assertTrue(page2.contains("# ROOM MATERIAL AMOUNT OFFER PRICE"), "Toggled off SIZE and SQ.FT must keep 5 headers in order: " + page2);
            assertFalse(page2.contains(" SQ.FT "), "SQ.FT header must be hidden when showSqft=false");
            assertTrue(page2.contains("GROUND FLOOR"));
            assertTrue(page2.contains("1ST FLOOR"));
            assertTrue(page2.contains("BEDROOM 1"));
            assertTrue(page2.contains("BEDROOM 2"));
            assertTrue(page2.contains("FALSE CEILING") && !page2.contains("FALSE CEILING 1"));
            assertFalse(page2.contains("(ECONOMY)"));
            reader.close();
        }
    }

    @Test
    @DisplayName("Exact 4-item screenshot scenario fits Page 2 cleanly (8 pages total) for both Admin and Employee PDFs")
    public void testExactFourItemScreenshotLayoutFitsOnEightPages() throws Exception {
        long ts = System.nanoTime();
        Branch branch = new Branch();
        branch.setName("Exact4ItemBranch-" + ts);
        branch.setBranchAddress("Azhagiamandapam, Kanyakumari Dist - 629167");
        branch.setWhatsapp("9488081763");
        branch.setEmail("pravinkitchens@gmail.com");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Employee Screenshot");
        emp.setEmail("emp.exact." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer customer = new Customer();
        customer.setName("Abishek S R");
        customer.setPhone("9876543210");
        customer.setAddress("Marthandam");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        WorkCategory catKitchen = saveCategory("MODULAR KITCHEN", 1);
        WorkCategory catBedroom = saveCategory("BEDROOM", 2);
        Division divBaseCabinet = saveDivision("BASE CABINET", catKitchen, 1);
        Division divHinged = saveDivision("HINGED WARDROBE", catBedroom, 1);
        Division divSliding = saveDivision("SLIDING WARDROBE", catBedroom, 2);

        Material matBox = saveMaterial("ENGINEERING WOOD BOX TYPE (PREMIUM)", divBaseCabinet, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("1000.00"));
        Material matDoor = saveMaterial("ENGINEERING WOOD DOOR TYPE (PREMIUM)", divBaseCabinet, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("800.00"));
        Material matParticle = saveMaterial("PRE-LAMINATED PARTICLE BOARD (PREMIUM)", divHinged, "L × W", MeasurementType.SQFT, new BigDecimal("80.00"));
        Material matMdf = saveMaterial("MDF BOARD (PREMIUM)", divSliding, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("70.00"));

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-EXACT4-" + ts);
        q.setCustomer(customer);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setValidUntil(LocalDate.now().plusDays(365));
        q.setPricingMode(PricingMode.PREMIUM);
        q.setSelectedGrade(PricingMode.PREMIUM);
        q.setStatus(QuotationStatus.WORKING);
        q.setShowSize(true);
        q.setShowSqft(true);
        q.setSubtotal(new BigDecimal("23582.30"));
        q.setTotalAmount(new BigDecimal("23582.30"));
        q.setGrandTotal(new BigDecimal("23582.30"));
        q = quotationRepository.save(q);

        QuotationRoom r1 = new QuotationRoom();
        r1.setQuotation(q);
        r1.setFloor("Ground Floor");
        r1.setRoom("Room 1");
        r1.setActive(true);
        r1 = quotationRoomRepository.save(r1);
        saveItem(r1, catKitchen, divBaseCabinet, matBox, "(L + W) × H",
                "24", "34", "34", "13.69", "1000.00", "13690.00", "13690.00", "Bye");
        saveItem(r1, catKitchen, divBaseCabinet, matDoor, "(L + W) × H",
                "34", "23", "23", "9.10", "800.00", "7280.00", "7280.00", "20mm Thickness");

        QuotationRoom r2 = new QuotationRoom();
        r2.setQuotation(q);
        r2.setFloor("9th Floor");
        r2.setRoom("Room 2");
        r2.setActive(true);
        r2 = quotationRoomRepository.save(r2);
        saveItem(r2, catBedroom, divHinged, matParticle, "L × W",
                "45", "45", "0", "14.06", "80.00", "1124.80", "1124.80", "");
        saveItem(r2, catBedroom, divSliding, matMdf, "(L + W) × H",
                "56", "34", "34", "21.25", "70.00", "1487.50", "1487.50", "");

        byte[] adminPdf = quotationPdfController.downloadQuotationPdf(q.getId(), null).getBody();
        assertNotNull(adminPdf);
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        byte[] empPdf = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth).getBody();
        assertNotNull(empPdf);

        Path scratchDir = Path.of("C:/Users/klass/.gemini/antigravity/brain/7ede9cf4-5043-4814-b009-91d49692bee9/scratch");
        Files.createDirectories(scratchDir);
        Files.write(scratchDir.resolve("sample_admin_quote.pdf"), adminPdf);
        Files.write(scratchDir.resolve("sample_employee_quote.pdf"), empPdf);

        for (byte[] pdf : List.of(adminPdf, empPdf)) {
            PdfReader reader = new PdfReader(pdf);
            assertEquals(8, reader.getNumberOfPages(), "4-item quote must fit cleanly in 8 pages");
            String page2 = new PdfTextExtractor(reader).getTextFromPage(2).replaceAll("\\s+", " ").trim();
            assertTrue(page2.contains("# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"));
            assertTrue(page2.contains("GROUND FLOOR"));
            assertTrue(page2.contains("MODULAR KITCHEN"));
            assertFalse(page2.contains("Rooms Subtotal"), "Rooms Subtotal must be completely removed");
            assertTrue(page2.contains("Subtotal"), "Main financial Subtotal must remain");
            assertTrue(page2.contains("9TH FLOOR"));
            assertTrue(page2.contains("BEDROOM"));
            assertTrue(page2.contains("GRAND TOTAL"));
            assertFalse(page2.contains("Rooms + Accessories"), "Old label suffix '(Rooms + Accessories)' must be removed");
            assertTrue(page2.contains("🍳 MODULAR KITCHEN"));
            assertTrue(page2.contains("🛏 BEDROOM"));
            assertTrue(page2.contains("23,582.30"));
            assertEquals(1, countOccurrences(page2, "BASE CABINET"), "Contiguous Work Type BASE CABINET must appear once");
            assertTrue(page2.contains("BASE CABINET 1 ENGINEERING WOOD BOX TYPE"), "S.No. 1 must align with first Material row");
            assertTrue(page2.contains("2 ENGINEERING WOOD DOOR TYPE"), "S.No. 2 must align with second Material row under BASE CABINET");
            assertTrue(page2.contains("HINGED WARDROBE 3 PRE-LAMINATED PARTICLE BOARD"), "S.No. 3 must align with Material row");
            assertTrue(page2.contains("SLIDING WARDROBE 4 MDF BOARD"), "S.No. 4 must align with Material row");
            assertFalse(page2.contains("1 BASE CABINET"), "S.No. must not be on the same row as Work Type heading");
            assertFalse(page2.contains("3 HINGED"), "S.No. must not be on the same row as Work Type heading");
            assertFalse(page2.contains("4 SLIDING"), "S.No. must not be on the same row as Work Type heading");
            assertFalse(page2.contains("5 MDF"), "Only 4 material rows should be numbered 1..4");
            assertEquals(0, countOccurrences(page2, "-5%"), "Discount -5% labels must be removed from PDF");
            assertEquals(0, countOccurrences(page2, "-10%"), "Discount -10% labels must be removed from PDF");
            assertEquals(0, countOccurrences(page2, "None"), "Discount None labels must be removed from PDF");
            assertTrue(page2.contains("Payment Terms:"));
            reader.close();
        }
    }

    @Test
    @DisplayName("Multi-page quotation repeats Quote Summary headers and floor/category context cleanly across pages for Admin and Employee PDFs")
    public void testMultipageQuoteContinuationHeadersAndRoomSubtotalsForAdminAndEmployee() throws Exception {
        long ts = System.nanoTime();
        Branch branch = new Branch();
        branch.setName("MultiPageBranch-" + ts);
        branch.setBranchAddress("Azhagiamandapam, Kanyakumari Dist - 629167");
        branch.setWhatsapp("9488081763");
        branch.setEmail("pravinkitchens@gmail.com");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Employee Multipage");
        emp.setEmail("emp.multi." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer customer = new Customer();
        customer.setName("Kavitha Nair");
        customer.setPhone("9876543212");
        customer.setAddress("Nagercoil");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        WorkCategory catKitchen = saveCategory("MODULAR KITCHEN", 1);
        WorkCategory catBedroom = saveCategory("BEDROOM", 2);
        WorkCategory catFoyer = saveCategory("FOYER", 3);
        WorkCategory catCeiling = saveCategory("FALSE CEILING", 4);
        WorkCategory catWallPanel = saveCategory("WALL PANEL", 5);
        WorkCategory catWallpaper = saveCategory("WALLPAPER", 6);
        WorkCategory catAccessories = saveCategory("ACCESSORIES", 7);

        Division divBase = saveDivision("BASE CABINET", catKitchen, 1);
        Division divWall = saveDivision("WALL CABINET", catKitchen, 2);
        Division divWardrobe = saveDivision("SLIDING WARDROBE", catBedroom, 1);
        Division divShoe = saveDivision("SHOE RACK", catFoyer, 1);
        Division divGypsum = saveDivision("GYPSUM CEILING", catCeiling, 1);
        Division divFluted = saveDivision("FLUTED PANEL", catWallPanel, 1);
        Division divPaper = saveDivision("WALLPAPERS", catWallpaper, 1);
        Division divBasket = saveDivision("TALL PANTRY", catAccessories, 1);

        Material matBox = saveMaterial("MARINE PLY LAMINATION BOX TYPE (PREMIUM)", divBase, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("1000.00"));
        Material matWall = saveMaterial("MARINE PLY LAMINATION DOOR TYPE (PREMIUM)", divWall, "L × H", MeasurementType.SQFT, new BigDecimal("900.00"));
        Material matMdf = saveMaterial("MDF BOARD (PREMIUM)", divWardrobe, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("700.00"));
        Material matShoe = saveMaterial("ENGINEERING WOOD BOX TYPE (PREMIUM)", divShoe, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("850.00"));
        Material matGypsum = saveMaterial("STANDARD GYPSUM BOARD (PREMIUM)", divGypsum, "L × W", MeasurementType.SQFT, new BigDecimal("120.00"));
        Material matFluted = saveMaterial("PREMIUM DECORATIVE PANEL (PREMIUM)", divFluted, "(L + W) × H", MeasurementType.SQFT, new BigDecimal("450.00"));
        Material matPaper = saveMaterial("DESIGNER WALLPAPER (PREMIUM)", divPaper, "L × W", MeasurementType.SQFT, new BigDecimal("250.00"));
        Material matBasket = saveMaterial("SS TALL UNIT (PREMIUM)", divBasket, "L × H", MeasurementType.SQFT, new BigDecimal("1500.00"));

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-MULTI-" + ts);
        q.setCustomer(customer);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setValidUntil(LocalDate.now().plusDays(365));
        q.setPricingMode(PricingMode.PREMIUM);
        q.setSelectedGrade(PricingMode.PREMIUM);
        q.setStatus(QuotationStatus.WORKING);
        q.setShowSize(true);
        q.setShowSqft(true);
        q.setSubtotal(new BigDecimal("57000.00"));
        q.setTotalAmount(new BigDecimal("57000.00"));
        q.setGrandTotal(new BigDecimal("57000.00"));
        q = quotationRepository.save(q);

        // Floor 1 Room 1: 6 items across 2 categories
        QuotationRoom r1 = new QuotationRoom();
        r1.setQuotation(q);
        r1.setFloor("Ground Floor");
        r1.setRoom("Room 1");
        r1.setActive(true);
        r1 = quotationRoomRepository.save(r1);
        for (int i = 1; i <= 4; i++) {
            saveItem(r1, catKitchen, divBase, matBox, "(L + W) × H",
                    "24", "34", "30", "12.00", "1000.00", "3000.00", "3000.00",
                    "Marine Ply 710 Grade, 16mm Thickness, Finish: Fabric/Off White #" + i);
        }
        for (int i = 1; i <= 2; i++) {
            saveItem(r1, catFoyer, divShoe, matShoe, "(L + W) × H",
                    "30", "20", "30", "10.00", "850.00", "3000.00", "3000.00",
                    "Custom Laminate Finish, Hinges: Hettich #" + i);
        }

        // Floor 2 Room 2: 6 items in BEDROOM + FALSE CEILING
        QuotationRoom r2 = new QuotationRoom();
        r2.setQuotation(q);
        r2.setFloor("1st Floor");
        r2.setRoom("Room 2");
        r2.setActive(true);
        r2 = quotationRoomRepository.save(r2);
        for (int i = 1; i <= 4; i++) {
            saveItem(r2, catBedroom, divWardrobe, matMdf, "(L + W) × H",
                    "48", "24", "84", "28.00", "700.00", "3000.00", "3000.00",
                    "Wardrobe module configuration with internal loft and soft close #" + i);
        }
        for (int i = 1; i <= 2; i++) {
            saveItem(r2, catCeiling, divGypsum, matGypsum, "L × W",
                    "120", "100", "0", "83.33", "120.00", "3000.00", "3000.00",
                    "Saint Gobain Gypsum Board with GI Framing #" + i);
        }

        // Floor 3 Room 3: 4 items in MODULAR KITCHEN & BEDROOM (repeated categories across floors!)
        QuotationRoom r3 = new QuotationRoom();
        r3.setQuotation(q);
        r3.setFloor("2nd Floor");
        r3.setRoom("Room 3");
        r3.setActive(true);
        r3 = quotationRoomRepository.save(r3);
        for (int i = 1; i <= 2; i++) {
            saveItem(r3, catKitchen, divWall, matWall, "L × H",
                    "36", "0", "30", "7.50", "900.00", "3000.00", "3000.00",
                    "Upper Wall Cabinet with Frost Glass #" + i);
        }
        for (int i = 1; i <= 2; i++) {
            saveItem(r3, catBedroom, divWardrobe, matMdf, "(L + W) × H",
                    "40", "22", "80", "22.00", "700.00", "3000.00", "3000.00",
                    "Guest Bedroom Wardrobe #" + i);
        }
        saveItem(r3, catWallPanel, divFluted, matFluted, "(L + W) × H",
                "30", "12", "96", "28.00", "450.00", "3000.00", "3000.00",
                "Charcoal Fluted Wall Panel");
        saveItem(r3, catWallpaper, divPaper, matPaper, "L × W",
                "60", "48", "0", "20.00", "250.00", "3000.00", "3000.00",
                "Textured Vinyl Wallpaper");
        saveItem(r3, catAccessories, divBasket, matBasket, "L × H",
                "24", "0", "72", "12.00", "1500.00", "3000.00", "3000.00",
                "Soft Close Tall Unit");

        byte[] adminPdf = quotationPdfController.downloadQuotationPdf(q.getId(), null).getBody();
        assertNotNull(adminPdf);
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        byte[] empPdf = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth).getBody();
        assertNotNull(empPdf);

        Path scratchDir = Path.of("C:/Users/klass/.gemini/antigravity/brain/7ede9cf4-5043-4814-b009-91d49692bee9/scratch");
        Files.createDirectories(scratchDir);
        Files.write(scratchDir.resolve("sample_multipage_admin.pdf"), adminPdf);
        Files.write(scratchDir.resolve("sample_multipage_employee.pdf"), empPdf);

        for (byte[] pdf : List.of(adminPdf, empPdf)) {
            PdfReader reader = new PdfReader(pdf);
            int numPages = reader.getNumberOfPages();
            assertTrue(numPages >= 9, "16-item quote must span multiple Quote Summary pages (>= 9 pages total), got: " + numPages);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            String page2 = extractor.getTextFromPage(2).replaceAll("\\s+", " ").trim();
            String page3 = extractor.getTextFromPage(3).replaceAll("\\s+", " ").trim();
            String page4 = extractor.getTextFromPage(4).replaceAll("\\s+", " ").trim();
            assertTrue(page2.contains("# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"), "Page 2 must start with full table headers");
            assertFalse(page3.contains("# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"), "Continuation Page 3 must NOT repeat table column headers: " + page3);
            assertFalse(page4.contains("# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"), "Continuation Page 4 must NOT repeat table column headers: " + page4);
            assertFalse(page3.contains("1ST FLOOR"), "Continuation Page 3 must NOT repeat 1ST FLOOR heading: " + page3);
            assertFalse(page4.contains("2ND FLOOR"), "Continuation Page 4 must NOT repeat 2ND FLOOR heading: " + page4);

            StringBuilder allSummary = new StringBuilder();
            for (int p = 2; p <= numPages - 6; p++) {
                String pageTxt = extractor.getTextFromPage(p).replaceAll("\\s+", " ").trim();
                assertFalse(pageTxt.contains("Rooms Subtotal"), "Rooms Subtotal must not appear on page " + p);
                allSummary.append(pageTxt).append(" ");
            }
            String fullSummary = allSummary.toString();
            assertEquals(1, countOccurrences(fullSummary, "# ROOM MATERIAL SIZE SQ.FT AMOUNT OFFER PRICE"),
                    "Table column headers must appear only once across all pages");
            assertEquals(1, countOccurrences(fullSummary, "GROUND FLOOR"), "GROUND FLOOR heading must appear once");
            assertEquals(1, countOccurrences(fullSummary, "1ST FLOOR"), "1ST FLOOR heading must appear once");
            assertEquals(1, countOccurrences(fullSummary, "2ND FLOOR"), "2ND FLOOR heading must appear once");
            assertTrue(fullSummary.contains("🍳 MODULAR KITCHEN 1"));
            assertTrue(fullSummary.contains("🍳 MODULAR KITCHEN 2"));
            assertTrue(fullSummary.contains("🛏 BEDROOM 1"));
            assertTrue(fullSummary.contains("🛏 BEDROOM 2"));
            assertTrue(fullSummary.contains("🏠 FOYER") && !fullSummary.contains("FOYER 1 "));
            assertTrue(fullSummary.contains("💡 FALSE CEILING") && !fullSummary.contains("FALSE CEILING 1 "));
            assertTrue(fullSummary.contains("🧱 WALL PANEL"));
            assertTrue(fullSummary.contains("🪟 WALLPAPER"));
            assertTrue(fullSummary.contains("💎 ACCESSORIES"));
            assertTrue(fullSummary.contains("GRAND TOTAL"));
            assertFalse(fullSummary.contains("Rooms + Accessories"), "Old label suffix '(Rooms + Accessories)' must be removed");
            assertTrue(fullSummary.contains("57,000.00"));
            assertEquals(1, countOccurrences(fullSummary, "BASE CABINET"));
            assertEquals(1, countOccurrences(fullSummary, "SHOE RACK"));
            assertEquals(1, countOccurrences(fullSummary, "GYPSUM CEILING"));
            assertEquals(1, countOccurrences(fullSummary, "WALL CABINET"));
            assertEquals(2, countOccurrences(fullSummary, "SLIDING WARDROBE"));
            assertTrue(fullSummary.contains("MODULAR KITCHEN 1 BASE CABINET 1 "));
            assertTrue(fullSummary.contains("2 MARINE PLY LAMINATION BOX TYPE"));
            assertTrue(fullSummary.contains("3 MARINE PLY LAMINATION BOX TYPE"));
            assertTrue(fullSummary.contains("4 MARINE PLY LAMINATION BOX TYPE"));
            assertTrue(fullSummary.contains("SHOE RACK 5 "));
            assertTrue(fullSummary.contains("6 ENGINEERING WOOD BOX TYPE"));
            assertTrue(fullSummary.contains("SLIDING WARDROBE 7 "));
            assertTrue(fullSummary.contains("GYPSUM CEILING 11 "));
            assertTrue(fullSummary.contains("WALL CABINET 13 "));
            assertTrue(fullSummary.contains("SLIDING WARDROBE 15 "));
            assertTrue(fullSummary.contains("FLUTED PANEL 17 "));
            assertTrue(fullSummary.contains("WALLPAPERS 18 "));
            assertTrue(fullSummary.contains("TALL PANTRY 19 SS TALL UNIT"));
            assertFalse(fullSummary.contains("1 BASE CABINET 2"), "S.No. must align with Material row, not Work Type heading");
            assertFalse(fullSummary.contains("20 TALL PANTRY"), "19 materials across 9 Work Type groups must number 1..19");
            assertFalse(extractor.getTextFromPage(numPages - 6).trim().startsWith("Customer Signature"),
                    "Signature block must not be stranded on an otherwise blank page");
            reader.close();
        }
    }

    private int countOccurrences(String text, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(needle, idx)) != -1) {
            count++;
            idx += needle.length();
        }
        return count;
    }

    private WorkCategory saveCategory(String name, int order) {
        WorkCategory wc = new WorkCategory();
        wc.setName(name);
        wc.setActive(true);
        wc.setDisplayOrder(order);
        return workCategoryRepository.save(wc);
    }

    private Division saveDivision(String name, WorkCategory wc, int order) {
        Division d = new Division();
        d.setName(name);
        d.setWorkCategory(wc);
        d.setActive(true);
        d.setDisplayOrder(order);
        return divisionRepository.save(d);
    }

    private Material saveMaterial(String name, Division div, String formula, MeasurementType type, BigDecimal rate) {
        Material m = new Material();
        m.setName(name);
        m.setDivision(div);
        m.setPricingGrade(PricingMode.PREMIUM);
        m.setFormula(formula);
        m.setMeasurementType(type);
        m.setUnit("Sq.ft");
        m.setRate(rate);
        m.setActive(true);
        return materialRepository.save(m);
    }

    private void saveItem(
            QuotationRoom room,
            WorkCategory cat,
            Division div,
            Material mat,
            String formula,
            String l, String w, String h,
            String sqft, String rate, String amount, String offer,
            String spec) {
        QuotationItem item = new QuotationItem();
        item.setQuotationRoom(room);
        item.setWorkCategory(cat);
        item.setDivision(div);
        item.setMaterial(mat);
        item.setMeasurementType(MeasurementType.SQFT);
        item.setFormula(formula);
        item.setLengthValue(new BigDecimal(l));
        item.setWidthValue(new BigDecimal(w));
        item.setHeightValue(new BigDecimal(h));
        item.setCalculatedSqft(new BigDecimal(sqft));
        item.setRate(new BigDecimal(rate));
        item.setAmount(new BigDecimal(amount));
        item.setOfferPrice(new BigDecimal(offer));
        item.setSpecification(spec);
        item.setActive(true);
        quotationItemRepository.save(item);
    }
}
