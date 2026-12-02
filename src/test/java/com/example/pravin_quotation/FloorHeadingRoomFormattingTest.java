package com.example.pravin_quotation;

import com.example.pravin_quotation.controller.AdminQuotationBuilderController;
import com.example.pravin_quotation.controller.EmployeeQuotationController;
import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
public class FloorHeadingRoomFormattingTest {

    @Autowired
    private AdminQuotationBuilderController adminQuotationBuilderController;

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
    @DisplayName("Admin and Employee quotation builders display floor-only headings and sequential category numbering")
    void testBuilderTemplatesFloorOnlyHeadingsAndCategoryNumbering() throws Exception {
        for (String path : List.of(
                "src/main/resources/templates/admin/quotation-builder.html",
                "src/main/resources/templates/employee/quotation-builder.html"
        )) {
            String content = Files.readString(Path.of(path));
            assertTrue(content.contains("const formatFloorHeading = floor =>"),
                    path + " must define formatFloorHeading helper");
            assertTrue(content.contains("const floorLabel = formatFloorHeading(room.floor);"),
                    path + " must use formatFloorHeading in renderQuoteSummary");
            assertTrue(content.contains("const categoryTotalCounts = {};"),
                    path + " must count total category occurrences across quotation");
            assertTrue(content.contains("const categorySequenceTracker = {};"),
                    path + " must track sequential category numbers across floors and rooms");
            assertTrue(content.contains("${esc(displayCatLabel)}"),
                    path + " must render numbered/unnumbered category label");
            assertTrue(content.contains("${esc(r.floor)} - ${esc(formatRoomLabel(r.room))}"),
                    path + " must keep room labels properly formatted in room pills");

            assertFalse(content.contains("formatFloorRoomHeading"),
                    path + " must not include room numbers in floor headings");
            assertFalse(content.contains("(ROOM ${room.room || '1'})"),
                    path + " must not append room numbers to floor headings");
            assertFalse(content.contains("${esc(r.floor)} - Room ${esc(r.room)}"),
                    path + " must not blindly prepend Room to r.room in pills");
        }
    }

    @Test
    @DisplayName("Multi-floor multi-room quotation renders floor-only headings and sequential category numbers for Admin and Employee")
    @SuppressWarnings("unchecked")
    void testMultiFloorMultiRoomHeadingsAndCategoryNumberingAndDbIntegrity() {
        long ts = System.currentTimeMillis();

        Branch branch = new Branch();
        branch.setName("Branch-QuoteSummary-" + ts);
        branch.setActive(true);
        branch = branchRepository.save(branch);

        Customer customer = new Customer();
        customer.setName("Summary Format Customer");
        customer.setPhone("98765" + (ts % 100000));
        customer.setBranch(branch);
        customer = customerRepository.save(customer);

        User emp = new User();
        emp.setName("Emp SummaryTest " + ts);
        emp.setEmail("emp_sum_" + ts + "@test.com");
        emp.setPassword("secret");
        emp.setRole(Role.EMPLOYEE);
        emp.setBranch(branch);
        emp.setActive(true);
        emp = userRepository.save(emp);

        WorkCategory bedroomCat = workCategoryRepository.findByNameIgnoreCase("BEDROOM").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("BEDROOM");
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });
        WorkCategory kitchenCat = workCategoryRepository.findByNameIgnoreCase("MODULAR KITCHEN").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("MODULAR KITCHEN");
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });
        WorkCategory ceilingCat = workCategoryRepository.findByNameIgnoreCase("FALSE CEILING").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("FALSE CEILING");
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });
        WorkCategory foyerCat = workCategoryRepository.findByNameIgnoreCase("FOYER").orElseGet(() -> {
            WorkCategory wc = new WorkCategory();
            wc.setName("FOYER");
            wc.setActive(true);
            return workCategoryRepository.save(wc);
        });

        Division divWardrobe = new Division();
        divWardrobe.setName("Sliding Wardrobe");
        divWardrobe.setWorkCategory(bedroomCat);
        divWardrobe.setActive(true);
        divWardrobe = divisionRepository.save(divWardrobe);

        Division divStudy = new Division();
        divStudy.setName("Study Table");
        divStudy.setWorkCategory(bedroomCat);
        divStudy.setActive(true);
        divStudy = divisionRepository.save(divStudy);

        Division divKitchen = new Division();
        divKitchen.setName("Wall Cabinet");
        divKitchen.setWorkCategory(kitchenCat);
        divKitchen.setActive(true);
        divKitchen = divisionRepository.save(divKitchen);

        Division divCeiling = new Division();
        divCeiling.setName("Gypsum Ceiling");
        divCeiling.setWorkCategory(ceilingCat);
        divCeiling.setActive(true);
        divCeiling = divisionRepository.save(divCeiling);

        Division divFoyer = new Division();
        divFoyer.setName("Shoe Rack");
        divFoyer.setWorkCategory(foyerCat);
        divFoyer.setActive(true);
        divFoyer = divisionRepository.save(divFoyer);

        Material material = materialRepository.findAll().stream().findFirst().orElseGet(() -> {
            Material m = new Material();
            m.setName("BWP Plywood");
            m.setActive(true);
            return materialRepository.save(m);
        });

        Quotation q = new Quotation();
        q.setQuotationNumber("QT-SUM-FMT-" + ts);
        q.setCustomer(customer);
        q.setBranch(branch);
        q.setEmployee(emp);
        q.setPricingMode(PricingMode.PREMIUM);
        q.setQuotationDate(LocalDate.now());
        q.setStatus(QuotationStatus.PENDING);
        q.setLastActiveFloor("6th Floor");
        q.setLastActiveRoom("Room 15");
        q = quotationRepository.save(q);

        // Room 1: 14th Floor (Room 1) -> Modular Kitchen (first), Foyer (single)
        QuotationRoom r1 = saveRoom(q, "14th Floor", "Room 1");
        saveItem(r1, kitchenCat, divKitchen, material);
        saveItem(r1, foyerCat, divFoyer, material);

        // Room 2: Ground Floor (Room 1) -> Bedroom (2 work types & 3 items -> counts once as BEDROOM 1), False Ceiling (single)
        QuotationRoom r2 = saveRoom(q, "Ground Floor", "1");
        saveItem(r2, bedroomCat, divWardrobe, material);
        saveItem(r2, bedroomCat, divWardrobe, material);
        saveItem(r2, bedroomCat, divStudy, material);
        saveItem(r2, ceilingCat, divCeiling, material);

        // Room 3: 6th Floor (Room 15) -> Bedroom (second -> BEDROOM 2), Modular Kitchen (second -> MODULAR KITCHEN 2)
        QuotationRoom r3 = saveRoom(q, "6th Floor", "Room 15");
        saveItem(r3, bedroomCat, divWardrobe, material);
        saveItem(r3, kitchenCat, divKitchen, material);

        // Verify Admin builder load endpoint
        ResponseEntity<?> adminResp = adminQuotationBuilderController.loadQuotation(q.getId(), null);
        assertEquals(200, adminResp.getStatusCode().value());
        Map<String, Object> adminBody = (Map<String, Object>) adminResp.getBody();
        assertNotNull(adminBody);
        List<Map<String, Object>> adminRooms = (List<Map<String, Object>>) adminBody.get("rooms");
        assertEquals(3, adminRooms.size());

        // Verify Employee builder load endpoint
        Authentication empAuth = new UsernamePasswordAuthenticationToken(
                emp.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        ResponseEntity<?> empResp = employeeQuotationController.builderLoadQuotation(q.getId(), null, empAuth);
        assertEquals(200, empResp.getStatusCode().value());
        Map<String, Object> empBody = (Map<String, Object>) empResp.getBody();
        assertNotNull(empBody);
        List<Map<String, Object>> empRooms = (List<Map<String, Object>>) empBody.get("rooms");
        assertEquals(3, empRooms.size());

        // Verify floor-only headings and category numbering for both Admin and Employee payloads
        for (List<Map<String, Object>> roomsPayload : List.of(adminRooms, empRooms)) {
            List<String> renderedFloorHeadings = new ArrayList<>();
            List<String> renderedCategoryHeadings = new ArrayList<>();
            renderSummaryHeadings(roomsPayload, renderedFloorHeadings, renderedCategoryHeadings);

            assertEquals(List.of("14TH FLOOR", "GROUND FLOOR", "6TH FLOOR"), renderedFloorHeadings);
            for (String fh : renderedFloorHeadings) {
                assertFalse(fh.contains("ROOM"), "Floor heading must not contain ROOM: " + fh);
            }

            assertEquals(
                    List.of("MODULAR KITCHEN 1", "FOYER", "BEDROOM 1", "FALSE CEILING", "BEDROOM 2", "MODULAR KITCHEN 2"),
                    renderedCategoryHeadings
            );
        }

        // Verify DB records remain untouched (room numbers and category names preserved)
        List<QuotationRoom> dbRooms = quotationRoomRepository.findByQuotationIdAndActiveTrueOrderByIdAsc(q.getId());
        assertEquals(3, dbRooms.size());
        assertEquals("14th Floor", dbRooms.get(0).getFloor());
        assertEquals("Room 1", dbRooms.get(0).getRoom());
        assertEquals("Ground Floor", dbRooms.get(1).getFloor());
        assertEquals("1", dbRooms.get(1).getRoom());
        assertEquals("6th Floor", dbRooms.get(2).getFloor());
        assertEquals("Room 15", dbRooms.get(2).getRoom());
    }

    private QuotationRoom saveRoom(Quotation q, String floor, String roomName) {
        QuotationRoom room = new QuotationRoom();
        room.setQuotation(q);
        room.setFloor(floor);
        room.setRoom(roomName);
        room.setActive(true);
        return quotationRoomRepository.save(room);
    }

    private void saveItem(QuotationRoom room, WorkCategory cat, Division div, Material material) {
        QuotationItem item = new QuotationItem();
        item.setQuotationRoom(room);
        item.setWorkCategory(cat);
        item.setDivision(div);
        item.setMaterial(material);
        item.setPricingMode(PricingMode.PREMIUM);
        item.setAmount(new BigDecimal("1000.00"));
        item.setActive(true);
        quotationItemRepository.save(item);
    }

    @SuppressWarnings("unchecked")
    private static void renderSummaryHeadings(
            List<Map<String, Object>> rooms,
            List<String> floorHeadingsOut,
            List<String> categoryHeadingsOut
    ) {
        Map<String, Integer> categoryTotalCounts = new HashMap<>();
        for (Map<String, Object> room : rooms) {
            List<Map<String, Object>> items = (List<Map<String, Object>>) room.get("items");
            Set<String> seenInRoom = new HashSet<>();
            for (Map<String, Object> item : items) {
                String rawCat = String.valueOf(item.getOrDefault("categoryName", "GENERAL")).trim();
                String normCat = (rawCat.isEmpty() ? "GENERAL" : rawCat).toUpperCase(Locale.ROOT);
                if (seenInRoom.add(normCat)) {
                    categoryTotalCounts.merge(normCat, 1, Integer::sum);
                }
            }
        }

        Map<String, Integer> sequenceTracker = new HashMap<>();
        for (Map<String, Object> room : rooms) {
            String floorRaw = room.get("floor") != null ? String.valueOf(room.get("floor")).trim() : "";
            floorHeadingsOut.add((floorRaw.isEmpty() ? "Ground Floor" : floorRaw).toUpperCase(Locale.ROOT));

            List<Map<String, Object>> items = (List<Map<String, Object>>) room.get("items");
            Map<String, List<Map<String, Object>>> itemsByCategory = new LinkedHashMap<>();
            for (Map<String, Object> item : items) {
                String rawCat = String.valueOf(item.getOrDefault("categoryName", "GENERAL")).trim();
                String normCat = (rawCat.isEmpty() ? "GENERAL" : rawCat).toUpperCase(Locale.ROOT);
                itemsByCategory.computeIfAbsent(normCat, k -> new ArrayList<>()).add(item);
            }

            for (String normCat : itemsByCategory.keySet()) {
                if (categoryTotalCounts.getOrDefault(normCat, 0) > 1) {
                    int seq = sequenceTracker.merge(normCat, 1, Integer::sum);
                    categoryHeadingsOut.add(normCat + " " + seq);
                } else {
                    categoryHeadingsOut.add(normCat);
                }
            }
        }
    }
}
