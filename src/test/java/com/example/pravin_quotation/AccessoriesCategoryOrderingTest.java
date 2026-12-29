package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.controller.QuotationController;
import com.example.pravin_quotation.controller.QuotationPdfController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.service.QuotationViewGradeService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ConcurrentModel;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class AccessoriesCategoryOrderingTest {

    @Autowired
    private QuotationController quotationController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationPdfController quotationPdfController;

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private QuotationViewGradeService quotationViewGradeService;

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
    @DisplayName("Accessories added first, middle, or last always appears last on Admin & Employee Details, Grade View, Builder Load, and PDFs")
    public void testAccessoriesAlwaysAppearsLastAcrossDetailsAndPdfs() throws Exception {
        long ts = System.nanoTime();

        Branch branch = new Branch();
        branch.setName("AccOrderBranch-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        User emp = new User();
        emp.setName("Emp AccOrder");
        emp.setEmail("emp.acc." + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        Customer cust = new Customer();
        cust.setName("Suresh Menon");
        cust.setPhone("9876512345");
        cust.setBranch(branch);
        cust.setActive(true);
        cust = customerRepository.save(cust);

        // Intentionally give Accessories displayOrder=0 (same/lower than others) to prove backend rule overrides creation/display order
        WorkCategory catAccessories = saveCategory("💎 ACCESSORIES", "💎", 0);
        WorkCategory catKitchen = saveCategory("🍳 MODULAR KITCHEN", "🍳", 1);
        WorkCategory catBedroom = saveCategory("🛏️ BEDROOM", "🛏️", 2);

        Division divBasket = saveDivision("TALL PANTRY " + ts, catAccessories, 1);
        Division divBase = saveDivision("BASE CABINET " + ts, catKitchen, 1);
        Division divWardrobe = saveDivision("SLIDING WARDROBE " + ts, catBedroom, 1);

        Material matAcc = saveMaterial("SS TALL UNIT (PREMIUM)", divBasket, new BigDecimal("1500.00"));
        Material matKit = saveMaterial("MARINE PLY BOX TYPE (PREMIUM)", divBase, new BigDecimal("1000.00"));
        Material matBed = saveMaterial("MDF BOARD (PREMIUM)", divWardrobe, new BigDecimal("700.00"));

        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), "N/A", List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        // Case A: Accessories added FIRST inside same room: [Accessories, Modular Kitchen, Bedroom]
        Quotation qFirst = createQuoteWithItemsOrder("QT-ACC-1-" + ts, cust, emp, branch,
                List.of(catAccessories, catKitchen, catBedroom),
                List.of(divBasket, divBase, divWardrobe),
                List.of(matAcc, matKit, matBed));
        verifyOrderingEverywhere(qFirst, empAuth, "First-added Accessories", true);

        // Case B: Accessories added IN THE MIDDLE: [Modular Kitchen, Accessories, Bedroom]
        Quotation qMiddle = createQuoteWithItemsOrder("QT-ACC-2-" + ts, cust, emp, branch,
                List.of(catKitchen, catAccessories, catBedroom),
                List.of(divBase, divBasket, divWardrobe),
                List.of(matKit, matAcc, matBed));
        verifyOrderingEverywhere(qMiddle, empAuth, "Middle-added Accessories", false);

        // Case C: Accessories added LAST: [Modular Kitchen, Bedroom, Accessories]
        Quotation qLast = createQuoteWithItemsOrder("QT-ACC-3-" + ts, cust, emp, branch,
                List.of(catKitchen, catBedroom, catAccessories),
                List.of(divBase, divWardrobe, divBasket),
                List.of(matKit, matBed, matAcc));
        verifyOrderingEverywhere(qLast, empAuth, "Last-added Accessories", false);

        // Case D: Accessories added as an earlier SEPARATE room (Room 1 = Accessories, Room 2 = Modular Kitchen & Bedroom)
        Quotation qMultiRoom = new Quotation();
        qMultiRoom.setQuotationNumber("QT-ACC-4-" + ts);
        qMultiRoom.setCustomer(cust);
        qMultiRoom.setEmployee(emp);
        qMultiRoom.setBranch(branch);
        qMultiRoom.setQuotationDate(LocalDate.now());
        qMultiRoom.setPricingMode(PricingMode.PREMIUM);
        qMultiRoom.setSelectedGrade(PricingMode.PREMIUM);
        qMultiRoom.setStatus(QuotationStatus.WORKING);
        qMultiRoom.setSubtotal(new BigDecimal("18000.00"));
        qMultiRoom.setTotalAmount(new BigDecimal("18000.00"));
        qMultiRoom.setGrandTotal(new BigDecimal("18000.00"));
        qMultiRoom = quotationRepository.save(qMultiRoom);

        QuotationRoom roomAccFirst = new QuotationRoom();
        roomAccFirst.setQuotation(qMultiRoom);
        roomAccFirst.setFloor("Ground Floor");
        roomAccFirst.setRoom("Room 1");
        roomAccFirst.setActive(true);
        roomAccFirst = quotationRoomRepository.save(roomAccFirst);
        saveQuoteItem(roomAccFirst, catAccessories, divBasket, matAcc, "5000.00");

        QuotationRoom roomMain = new QuotationRoom();
        roomMain.setQuotation(qMultiRoom);
        roomMain.setFloor("1st Floor");
        roomMain.setRoom("Room 2");
        roomMain.setActive(true);
        roomMain = quotationRoomRepository.save(roomMain);
        saveQuoteItem(roomMain, catKitchen, divBase, matKit, "7000.00");
        saveQuoteItem(roomMain, catBedroom, divWardrobe, matBed, "6000.00");

        verifyOrderingEverywhere(qMultiRoom, empAuth, "Separate Accessories-first Room", false);
    }

    @SuppressWarnings("unchecked")
    private void verifyOrderingEverywhere(Quotation q, Authentication empAuth, String label, boolean writeSamplePdf) throws Exception {
        // 1. Admin Quotation Details
        ConcurrentModel adminModel = new ConcurrentModel();
        quotationController.viewQuotation(q.getId(), null, adminModel);
        List<QuotationRoom> adminRooms = (List<QuotationRoom>) adminModel.getAttribute("quotationRooms");
        Map<Long, List<QuotationItem>> adminItemsByRoom = (Map<Long, List<QuotationItem>>) adminModel.getAttribute("itemsByRoom");
        assertCategoryOrder(flattenCategories(adminRooms, adminItemsByRoom), label + " Admin Details");

        // 2. Employee Quotation Details
        ConcurrentModel empModel = new ConcurrentModel();
        employeeQuotationController.viewQuotation(q.getId(), null, empAuth, empModel);
        List<QuotationRoom> empRooms = (List<QuotationRoom>) empModel.getAttribute("rooms");
        Map<Long, List<QuotationItem>> empItemsByRoom = (Map<Long, List<QuotationItem>>) empModel.getAttribute("roomItems");
        assertCategoryOrder(flattenCategories(empRooms, empItemsByRoom), label + " Employee Details");

        // 3. Dynamic Grade View Service (used for switching grades on Details pages)
        QuotationViewGradeService.GradeViewResponse gradeResp = quotationViewGradeService.getGradeViewData(q.getId(), PricingMode.PREMIUM);
        assertTrue(gradeResp.success());
        List<String> gradeCats = new java.util.ArrayList<>();
        for (QuotationViewGradeService.GradeViewRoomDto rDto : gradeResp.rooms()) {
            for (QuotationViewGradeService.GradeViewItemDto iDto : rDto.items()) {
                gradeCats.add(iDto.categoryName());
            }
        }
        assertCategoryOrder(gradeCats, label + " GradeViewService");

        // 4. Admin Builder Load
        Map<String, Object> loadBody = (Map<String, Object>) adminBuilderController.loadQuotation(q.getId(), null).getBody();
        assertNotNull(loadBody);
        List<Map<String, Object>> loadedRooms = (List<Map<String, Object>>) loadBody.get("rooms");
        List<String> loadedCats = new java.util.ArrayList<>();
        for (Map<String, Object> rMap : loadedRooms) {
            List<Map<String, Object>> items = (List<Map<String, Object>>) rMap.get("items");
            for (Map<String, Object> iMap : items) {
                loadedCats.add(String.valueOf(iMap.get("categoryName")));
            }
        }
        assertCategoryOrder(loadedCats, label + " Builder Load");

        // 5. Admin PDF & Employee PDF
        byte[] adminPdf = quotationPdfController.downloadQuotationPdf(q.getId(), null).getBody();
        byte[] empPdf = employeeQuotationController.downloadQuotationPdf(q.getId(), null, empAuth).getBody();
        assertNotNull(adminPdf);
        assertNotNull(empPdf);

        if (writeSamplePdf) {
            Path scratchDir = Path.of("C:/Users/klass/.gemini/antigravity/brain/7ede9cf4-5043-4814-b009-91d49692bee9/scratch");
            Files.createDirectories(scratchDir);
            Files.write(scratchDir.resolve("sample_accessories_last_admin.pdf"), adminPdf);
            Files.write(scratchDir.resolve("sample_accessories_last_employee.pdf"), empPdf);
        }

        for (byte[] pdf : List.of(adminPdf, empPdf)) {
            try (PdfReader reader = new PdfReader(pdf)) {
                String page2 = new PdfTextExtractor(reader).getTextFromPage(2).replaceAll("\\s+", " ");
                int idxKitchen = page2.indexOf("MODULAR KITCHEN");
                int idxBedroom = page2.indexOf("BEDROOM");
                int idxAcc = page2.indexOf("ACCESSORIES");
                assertTrue(idxKitchen >= 0 && idxBedroom > idxKitchen && idxAcc > idxBedroom,
                        label + " PDF must order MODULAR KITCHEN -> BEDROOM -> ACCESSORIES, got: " + page2);
            }
        }
    }

    private List<String> flattenCategories(List<QuotationRoom> rooms, Map<Long, List<QuotationItem>> itemsByRoom) {
        List<String> cats = new java.util.ArrayList<>();
        for (QuotationRoom r : rooms) {
            for (QuotationItem it : itemsByRoom.get(r.getId())) {
                cats.add(it.getWorkCategory().getName());
            }
        }
        return cats;
    }

    private void assertCategoryOrder(List<String> catNames, String context) {
        assertEquals(3, catNames.size(), context + " expected 3 items");
        assertTrue(catNames.get(0).toUpperCase().contains("MODULAR KITCHEN"), context + " item 0: " + catNames);
        assertTrue(catNames.get(1).toUpperCase().contains("BEDROOM"), context + " item 1: " + catNames);
        assertTrue(catNames.get(2).toUpperCase().contains("ACCESSORIES"), context + " item 2: " + catNames);
    }

    private Quotation createQuoteWithItemsOrder(
            String qNum,
            Customer cust,
            User emp,
            Branch branch,
            List<WorkCategory> cats,
            List<Division> divs,
            List<Material> mats) {
        Quotation q = new Quotation();
        q.setQuotationNumber(qNum);
        q.setCustomer(cust);
        q.setEmployee(emp);
        q.setBranch(branch);
        q.setQuotationDate(LocalDate.now());
        q.setPricingMode(PricingMode.PREMIUM);
        q.setSelectedGrade(PricingMode.PREMIUM);
        q.setStatus(QuotationStatus.WORKING);
        q.setSubtotal(new BigDecimal("18000.00"));
        q.setTotalAmount(new BigDecimal("18000.00"));
        q.setGrandTotal(new BigDecimal("18000.00"));
        q = quotationRepository.save(q);

        QuotationRoom room = new QuotationRoom();
        room.setQuotation(q);
        room.setFloor("Ground Floor");
        room.setRoom("Room 1");
        room.setActive(true);
        room = quotationRoomRepository.save(room);

        for (int i = 0; i < cats.size(); i++) {
            saveQuoteItem(room, cats.get(i), divs.get(i), mats.get(i), "6000.00");
        }
        return q;
    }

    private void saveQuoteItem(QuotationRoom room, WorkCategory cat, Division div, Material mat, String amt) {
        QuotationItem item = new QuotationItem();
        item.setQuotationRoom(room);
        item.setWorkCategory(cat);
        item.setDivision(div);
        item.setMaterial(mat);
        item.setMeasurementType(MeasurementType.SQFT);
        item.setFormula("L × W");
        item.setLengthValue(new BigDecimal("24"));
        item.setWidthValue(new BigDecimal("36"));
        item.setHeightValue(BigDecimal.ZERO);
        item.setCalculatedSqft(new BigDecimal("6.00"));
        item.setRate(new BigDecimal("1000.00"));
        item.setAmount(new BigDecimal(amt));
        item.setOfferPrice(new BigDecimal(amt));
        item.setActive(true);
        quotationItemRepository.save(item);
    }

    private WorkCategory saveCategory(String name, String icon, int order) {
        String targetClean = name == null ? "" : name.replaceAll("[^A-Za-z0-9 ]+", "").trim().toUpperCase();
        for (WorkCategory existing : workCategoryRepository.findAll()) {
            String exClean = existing.getName() == null ? ""
                    : existing.getName().replaceAll("[^A-Za-z0-9 ]+", "").trim().toUpperCase();
            if (exClean.equals(targetClean)) {
                return existing;
            }
        }
        WorkCategory wc = new WorkCategory();
        wc.setName(name);
        wc.setIcon(icon);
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

    private Material saveMaterial(String name, Division div, BigDecimal rate) {
        Material m = new Material();
        m.setName(name);
        m.setDivision(div);
        m.setPricingGrade(PricingMode.PREMIUM);
        m.setFormula("L × W");
        m.setMeasurementType(MeasurementType.SQFT);
        m.setUnit("Sq.ft");
        m.setRate(rate);
        m.setActive(true);
        return materialRepository.save(m);
    }
}

