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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class QuotationBuilderRoomTotalConsistencyTest {

    @Autowired
    private AdminQuotationBuilderService builderService;

    @Autowired
    private AdminQuotationBuilderController adminBuilderController;

    @Autowired
    private EmployeeQuotationController employeeQuotationController;

    @Autowired
    private QuotationRoomRepository quotationRoomRepository;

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

    private Branch branch;
    private User adminUser;
    private User empUser;
    private Authentication empAuth;
    private Customer customer;
    private WorkCategory category;
    private Division divCabinet;
    private Division divPanel;
    private Division divWallpaper;

    private Material matPlywoodPrem;
    private Material matPlywoodMid;
    private Material matPlywoodEcon;
    private Material matPanelPrem;
    private Material matRollPrem;
    private Material matQtyPrem;

    @BeforeEach
    void setUp() {
        long ts = System.currentTimeMillis();

        branch = new Branch();
        branch.setName("RoomTotalBranch-" + ts);
        branch.setBranchAddress("Nagercoil");
        branch.setActive(true);
        branch = branchRepository.save(branch);

        adminUser = new User();
        adminUser.setName("RoomAdmin " + ts);
        adminUser.setEmail("room_admin_" + ts + "@test.com");
        adminUser.setPassword("secret");
        adminUser.setRole(Role.SUPER_ADMIN);
        adminUser.setActive(true);
        adminUser = userRepository.save(adminUser);

        empUser = new User();
        empUser.setName("RoomEmp " + ts);
        empUser.setEmail("room_emp_" + ts + "@test.com");
        empUser.setPassword("secret");
        empUser.setRole(Role.EMPLOYEE);
        empUser.setBranch(branch);
        empUser.setActive(true);
        empUser = userRepository.save(empUser);
        empAuth = new UsernamePasswordAuthenticationToken(
                empUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

        customer = new Customer();
        customer.setName("Room Total Customer");
        customer.setPhone("9111222333");
        customer.setEmail("room_cust_" + ts + "@test.com");
        customer.setAddress("Nagercoil");
        customer.setBranch(branch);
        customer.setActive(true);
        customer = customerRepository.save(customer);

        category = new WorkCategory();
        category.setName("Modular Kitchen " + ts);
        category.setActive(true);
        category.setDisplayOrder(1);
        category = workCategoryRepository.save(category);

        divCabinet = saveDivision("Wall Cabinet " + ts, 1);
        divPanel = saveDivision("Fluted Panel " + ts, 2);
        divWallpaper = saveDivision("Wallpapers " + ts, 3);

        matPlywoodPrem = saveMaterial("BWR PLYWOOD", divCabinet, PricingMode.PREMIUM,
                MeasurementType.SQFT, "Sq.ft", "L × W", new BigDecimal("220.00"), null, 1);
        matPlywoodMid = saveMaterial("BWR PLYWOOD", divCabinet, PricingMode.MIDDLE,
                MeasurementType.SQFT, "Sq.ft", "L × W", new BigDecimal("180.00"), null, 1);
        matPlywoodEcon = saveMaterial("BWR PLYWOOD", divCabinet, PricingMode.ECONOMY,
                MeasurementType.SQFT, "Sq.ft", "L × W", new BigDecimal("140.00"), null, 1);

        matPanelPrem = saveMaterial("PREMIUM DECORATIVE PANEL", divPanel, PricingMode.PREMIUM,
                MeasurementType.SQFT, "Sq.ft", "(L + W) × H", new BigDecimal("240.00"), null, 1);

        matRollPrem = saveMaterial("MARQUEE WALLPAPER", divWallpaper, PricingMode.PREMIUM,
                MeasurementType.ROLL, "Roll", "L × W", new BigDecimal("1500.00"), new BigDecimal("40.00"), 1);

        matQtyPrem = saveMaterial("PLAIN BASKET", divCabinet, PricingMode.PREMIUM,
                MeasurementType.QUANTITY, "Quantity", null, new BigDecimal("500.00"), null, 2);
    }

    @Test
    @DisplayName("Both Admin and Employee builders use unified calculateBuilderLineSummary & calculateRoomSummaryTotal in renderRoomPills and renderQuoteSummary")
    void testTemplatesUseSharedRoomAndLineCalculationLogic() throws Exception {
        String adminHtml = Files.readString(Path.of("src/main/resources/templates/admin/quotation-builder.html"));
        String empHtml = Files.readString(Path.of("src/main/resources/templates/employee/quotation-builder.html"));

        for (String html : List.of(adminHtml, empHtml)) {
            assertTrue(html.contains("function calculateBuilderLineSummary(item, size)"),
                    "Builder must define shared calculateBuilderLineSummary helper");
            assertTrue(html.contains("function calculateRoomSummaryTotal(room)"),
                    "Builder must define calculateRoomSummaryTotal helper");
            assertTrue(html.contains("const roomTotal = calculateRoomSummaryTotal(r);"),
                    "renderRoomPills must use calculateRoomSummaryTotal(r)");
            assertTrue(html.contains("const lineInfo = calculateBuilderLineSummary(item, size);"),
                    "renderQuoteSummary must use calculateBuilderLineSummary(item, size)");
            assertFalse(html.contains("return s + (meas * Number(item.rate || 0));"),
                    "Buggy raw meas * rate reduction must not exist in renderRoomPills");
            // Ensure renderQuoteSummary refreshes pills (including on discount toggles and empty state)
            int renderPillsCalls = countOccurrences(html, "renderRoomPills();");
            assertTrue(renderPillsCalls >= 4, "renderRoomPills must be called inside renderQuoteSummary as well as room actions");
        }
    }

    @Test
    @DisplayName("Single-room ROLL + SQFT items, multi-room totals, discounts, grade switches, and save/reload remain mathematically consistent")
    @SuppressWarnings("unchecked")
    void testBackendRoomTotalsAndGrandTotalConsistency() {
        // 1. Single room matching screenshot scenario:
        //    BWR PLYWOOD (34 x 45 -> 10.63 * 220 = 2338.60)
        //    PREMIUM DECORATIVE PANEL ((23 + 23) * 23 / 144 -> 7.35 * 240 = 1764.00)
        //    MARQUEE WALLPAPER (78 x 78 -> 42.25 sqft / 40 cov -> 2 Rolls * 1500 = 3000.00)
        //    Expected Room 1 & Grand Total = 7102.60
        AdminQuotationBuilderService.ItemRequest plywoodReq = sqftReq(divCabinet, matPlywoodPrem, "220.00", "34", "45", "0", null, 0);
        AdminQuotationBuilderService.ItemRequest panelReq = sqftReq(divPanel, matPanelPrem, "240.00", "23", "23", "23", null, 1);
        AdminQuotationBuilderService.ItemRequest rollReq = rollReq(divWallpaper, matRollPrem, "1500.00", "40.00", "78", "78", "0", null, 2);

        Quotation singleRoomQuote = builderService.save(
                buildReq(null, PricingMode.PREMIUM, List.of(
                        new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(plywoodReq, panelReq, rollReq))
                )),
                empUser.getEmail()
        );

        List<QuotationRoom> singleRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(singleRoomQuote.getId());
        assertEquals(1, singleRooms.size());
        assertEquals(0, new BigDecimal("7102.60").compareTo(singleRooms.get(0).getOfferPrice()),
                "Room 1 total with ROLL + SQFT items must equal 7102.60 (not 67475.83)");
        assertEquals(0, new BigDecimal("7102.60").compareTo(singleRoomQuote.getSubtotal()),
                "Single-room quotation subtotal must equal Room 1 total");

        // 2. Multiple rooms + QUANTITY item + item discount (-10% on decorative panel -> 1764 * 0.90 = 1587.60)
        //    Room 1 = 2338.60 + 1587.60 + 3000.00 = 6926.20
        //    Room 2 = Qty 3 * 500.00 = 1500.00
        //    Combined Subtotal = 8426.20
        AdminQuotationBuilderService.ItemRequest discountedPanelReq =
                sqftReq(divPanel, matPanelPrem, "240.00", "23", "23", "23", new BigDecimal("1587.60"), 1);
        AdminQuotationBuilderService.ItemRequest qtyReq = qtyReq(divCabinet, matQtyPrem, "500.00", "3", 0);

        Quotation multiRoomQuote = builderService.save(
                buildReq(singleRoomQuote.getId(), PricingMode.PREMIUM, List.of(
                        new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(plywoodReq, discountedPanelReq, rollReq)),
                        new AdminQuotationBuilderService.RoomRequest("1st Floor", "Room 2", null, List.of(qtyReq))
                )),
                empUser.getEmail()
        );

        List<QuotationRoom> multiRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(multiRoomQuote.getId());
        assertEquals(2, multiRooms.size());
        assertEquals(0, new BigDecimal("6926.20").compareTo(multiRooms.get(0).getOfferPrice()));
        assertEquals(0, new BigDecimal("1500.00").compareTo(multiRooms.get(1).getOfferPrice()));
        assertEquals(0, new BigDecimal("8426.20").compareTo(multiRoomQuote.getSubtotal()),
                "Combined quotation subtotal must equal sum of all configured rooms");

        // 3. Reload saved quotation in both Employee and Admin builder endpoints
        for (ResponseEntity<?> loadResp : List.of(
                employeeQuotationController.builderLoadQuotation(multiRoomQuote.getId(), null, empAuth),
                adminBuilderController.loadQuotation(multiRoomQuote.getId(), null))) {
            assertEquals(200, loadResp.getStatusCode().value());
            Map<String, Object> body = (Map<String, Object>) loadResp.getBody();
            assertNotNull(body);
            assertEquals(0, new BigDecimal("8426.20").compareTo(new BigDecimal(String.valueOf(body.get("subtotal")))));
            List<Map<String, Object>> loadedRooms = (List<Map<String, Object>>) body.get("rooms");
            assertEquals(2, loadedRooms.size());
        }

        // 4. Switch grade (PREMIUM -> MIDDLE -> ECONOMY) and verify room items & amounts recalculate cleanly
        AdminQuotationBuilderService.RoomRequest gradeSwitchRoom =
                new AdminQuotationBuilderService.RoomRequest("Ground Floor", "Room 1", null, List.of(plywoodReq));
        for (Map.Entry<PricingMode, BigDecimal> expected : Map.of(
                PricingMode.PREMIUM, new BigDecimal("2338.60"),
                PricingMode.MIDDLE, new BigDecimal("1913.40"),
                PricingMode.ECONOMY, new BigDecimal("1488.20")
        ).entrySet()) {
            ResponseEntity<?> switchResp = adminBuilderController.switchGrade(
                    new AdminQuotationBuilderService.SwitchGradeRequest(branch.getId(), expected.getKey(), List.of(gradeSwitchRoom)));
            assertEquals(200, switchResp.getStatusCode().value());
            AdminQuotationBuilderService.SwitchGradeResponse respBody =
                    (AdminQuotationBuilderService.SwitchGradeResponse) switchResp.getBody();
            assertNotNull(respBody);
            assertEquals(0, expected.getValue().compareTo(respBody.rooms().get(0).items().get(0).lineAmount()),
                    expected.getKey() + " grade switch must recalculate room item amount accurately");
        }

        assertNotNull(matPlywoodMid);
        assertNotNull(matPlywoodEcon);
        assertNotNull(adminUser);
    }

    private Division saveDivision(String name, int order) {
        Division d = new Division();
        d.setName(name);
        d.setWorkCategory(category);
        d.setActive(true);
        d.setDisplayOrder(order);
        return divisionRepository.save(d);
    }

    private Material saveMaterial(
            String name,
            Division division,
            PricingMode grade,
            MeasurementType type,
            String unit,
            String formula,
            BigDecimal rate,
            BigDecimal coveragePerRoll,
            int order) {
        Material m = new Material();
        m.setName(name);
        m.setDivision(division);
        m.setPricingGrade(grade);
        m.setMeasurementType(type);
        m.setUnit(unit);
        m.setFormula(formula);
        m.setRate(rate);
        m.setCoveragePerRoll(coveragePerRoll);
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
        p.setFormula(formula);
        p.setUnit(type.name());
        p = pricingRepository.save(p);

        DistrictPricing dp = new DistrictPricing();
        dp.setBranch(branch);
        dp.setPricing(p);
        dp.setRate(rate);
        dp.setActive(true);
        districtPricingRepository.save(dp);

        return m;
    }

    private AdminQuotationBuilderService.ItemRequest sqftReq(
            Division div, Material mat, String rate, String l, String w, String h, BigDecimal offerPrice, int pos) {
        return new AdminQuotationBuilderService.ItemRequest(
                category.getId(), div.getId(), null, mat.getId(), mat.getName(),
                null, null, null, null,
                List.of(new AdminQuotationBuilderService.SizeRequest(new BigDecimal(l), new BigDecimal(w), new BigDecimal(h), offerPrice)),
                MeasurementType.SQFT, BigDecimal.ONE, null, new BigDecimal(rate), null,
                PricingMode.PREMIUM, mat.getId(), PricingMode.PREMIUM, mat.getName(), null, pos
        );
    }

    private AdminQuotationBuilderService.ItemRequest rollReq(
            Division div, Material mat, String rate, String cov, String l, String w, String h, BigDecimal offerPrice, int pos) {
        return new AdminQuotationBuilderService.ItemRequest(
                category.getId(), div.getId(), null, mat.getId(), mat.getName(),
                null, null, null, null,
                List.of(new AdminQuotationBuilderService.SizeRequest(new BigDecimal(l), new BigDecimal(w), new BigDecimal(h), offerPrice)),
                MeasurementType.ROLL, BigDecimal.ONE, null, new BigDecimal(rate), new BigDecimal(cov),
                PricingMode.PREMIUM, mat.getId(), PricingMode.PREMIUM, mat.getName(), null, pos
        );
    }

    private AdminQuotationBuilderService.ItemRequest qtyReq(
            Division div, Material mat, String rate, String qty, int pos) {
        return new AdminQuotationBuilderService.ItemRequest(
                category.getId(), div.getId(), null, mat.getId(), mat.getName(),
                null, null, null, null,
                List.of(),
                MeasurementType.QUANTITY, new BigDecimal(qty), null, new BigDecimal(rate), null,
                PricingMode.PREMIUM, mat.getId(), PricingMode.PREMIUM, mat.getName(), null, pos
        );
    }

    private AdminQuotationBuilderService.BuilderRequest buildReq(
            Long quotationId, PricingMode mode, List<AdminQuotationBuilderService.RoomRequest> rooms) {
        return new AdminQuotationBuilderService.BuilderRequest(
                quotationId,
                new AdminQuotationBuilderService.CustomerRequest(
                        customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress()),
                branch.getId(),
                LocalDate.now(),
                mode,
                null,
                null,
                rooms
        );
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
