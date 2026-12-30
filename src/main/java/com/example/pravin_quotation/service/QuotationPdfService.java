package com.example.pravin_quotation.service;

import com.example.pravin_quotation.model.*;
import com.example.pravin_quotation.repository.*;
import com.example.pravin_quotation.util.CalculationFormula;
import com.example.pravin_quotation.util.MaterialNameFormatter;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfImportedPage;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class QuotationPdfService {

    private static final Logger log = LoggerFactory.getLogger(QuotationPdfService.class);

    private final QuotationRepository quotationRepository;
    private final QuotationRoomRepository quotationRoomRepository;
    private final QuotationItemRepository quotationItemRepository;
    private final NumberToWordsService numberToWordsService;
    private final BranchRepository branchRepository;
    private final PricingRepository pricingRepository;
    private final QuotationCalculationService quotationCalculationService;
    private QuotationViewGradeService quotationViewGradeService;

    /*
     * Design Colors matching the Reference Document (1.pdf)
     */
    private static final Color COLOR_NAVY = new Color(2, 69, 65);          // #024541 Dark Teal brand primary
    private static final Color COLOR_HEADER_BG = new Color(2, 69, 65);      // #024541 Dark Teal table header background
    private static final Color COLOR_GOLD = new Color(168, 123, 46);        // #A87B2E Warm Gold accent lines & section borders
    private static final Color COLOR_HEADER_TEXT = new Color(245, 207, 83); // #F5CF53 Yellow/Gold header font
    private static final Color COLOR_LIGHT_BG = new Color(248, 250, 250);   // #F8FAFA Summary row fill & terms box
    private static final Color COLOR_FLOOR_BG = new Color(253, 251, 247);      // #FDFBF7 Floor heading & Grand Total bg
    private static final Color COLOR_FLOOR_BORDER = new Color(134, 152, 146);  // #869892 Crisp floor divider shade
    private static final Color COLOR_CAT_BG = Color.WHITE;                     // #FFFFFF Category heading bg
    private static final Color COLOR_ROW_BORDER = new Color(134, 152, 146);    // #869892 Crisp subtle dark green-grey row/col borders
    private static final Color COLOR_OUTER_BORDER = new Color(102, 122, 116);  // #667A74 Darker subtle green-grey outer & header/subtotal borders
    private static final Color COLOR_WORKTYPE_BORDER = new Color(71, 85, 105); // #475569 Crisp dark grey Work Type section start/end border
    private static final Color COLOR_GOLD_ACCENT = new Color(170, 122, 54);    // #AA7A36 Warm gold/brown accent & borders
    private static final Color COLOR_GRAND_LABEL = new Color(146, 64, 14);     // #92400E Grand Total label brown
    private static final Color COLOR_SLATE_DARK = new Color(30, 41, 59);       // #1E293B Primary dark slate text
    private static final Color COLOR_SLATE_MID = new Color(51, 65, 85);        // #334155 Dimension/Sqft slate text
    private static final Color COLOR_SLATE_MUTED = new Color(100, 116, 139);   // #64748B Serial # muted slate
    private static final Color COLOR_SUBTOTAL_LABEL = new Color(71, 85, 105);  // #475569 Subtotal label slate
    private static final Color COLOR_ROW_ALT = new Color(245, 247, 247);    // #F5F7F7 Alternate table row fill
    private static final Color COLOR_BORDER = new Color(134, 152, 146);     // Subtle dark green-grey grid & summary borders
    private static final Color COLOR_TEXT_DARK = new Color(25, 25, 25);      // #191919 Crisp main text
    private static final Color COLOR_TEXT_MUTED = new Color(70, 70, 70);     // #464646 Clear charcoal specifications & subtitles

    // Regex pattern to format specifications in Title Case for PDF:
    // Matches digits followed by unit (e.g. 16MM -> 16mm) or words starting with letter (first char upper, rest lower)
    private static final Pattern SPEC_TITLE_CASE_PATTERN = Pattern.compile("(\\d+)(\\p{L}+)|(\\p{L})(\\p{L}*)");

    /*
     * Fonts for Rupee symbol, category emojis, and typography
     */
    private BaseFont baseRegularWin;
    private BaseFont baseBoldWin;
    private BaseFont baseRegularUni;
    private BaseFont baseBoldUni;
    private Font rupeeRegularFont;
    private Font rupeeFont;
    private Font rupeeBoldFont;
    private Font rupeeOfferFont;
    private Font rupeeGoldBoldFont;
    private Font categoryEmojiFont;
    private boolean hasUnicodeRupee = false;

    @org.springframework.beans.factory.annotation.Autowired
    public QuotationPdfService(
            QuotationRepository quotationRepository,
            QuotationRoomRepository quotationRoomRepository,
            QuotationItemRepository quotationItemRepository,
            NumberToWordsService numberToWordsService,
            BranchRepository branchRepository,
            PricingRepository pricingRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false) QuotationCalculationService quotationCalculationService,
            @org.springframework.beans.factory.annotation.Autowired(required = false) QuotationViewGradeService quotationViewGradeService
    ) {
        this.quotationRepository = quotationRepository;
        this.quotationRoomRepository = quotationRoomRepository;
        this.quotationItemRepository = quotationItemRepository;
        this.numberToWordsService = numberToWordsService;
        this.branchRepository = branchRepository;
        this.pricingRepository = pricingRepository;
        this.quotationCalculationService = quotationCalculationService;
        this.quotationViewGradeService = quotationViewGradeService;

        initPdfFonts();
    }

    private void initPdfFonts() {
        String[] regularCandidates = {
                "fonts/DejaVuSansCondensed.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSansCondensed.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "C:/Windows/Fonts/arial.ttf"
        };
        String[] boldCandidates = {
                "fonts/DejaVuSansCondensed-Bold.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSansCondensed-Bold.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                "C:/Windows/Fonts/arialbd.ttf"
        };

        baseRegularWin = tryLoadFont(regularCandidates, BaseFont.WINANSI);
        baseRegularUni = tryLoadFont(regularCandidates, BaseFont.IDENTITY_H);
        baseBoldWin = tryLoadFont(boldCandidates, BaseFont.WINANSI);
        baseBoldUni = tryLoadFont(boldCandidates, BaseFont.IDENTITY_H);

        if (baseBoldWin == null) baseBoldWin = baseRegularWin;
        if (baseBoldUni == null) baseBoldUni = baseRegularUni;

        BaseFont rupeeBaseFont = tryLoadFont(
                new String[]{
                        "C:/Windows/Fonts/arial.ttf",
                        "fonts/DejaVuSansCondensed.ttf",
                        "/usr/share/fonts/truetype/dejavu/DejaVuSansCondensed.ttf",
                        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
                },
                BaseFont.IDENTITY_H
        );
        if (rupeeBaseFont != null && rupeeBaseFont.charExists(0x20B9)) {
            rupeeRegularFont = new Font(rupeeBaseFont, 9.0f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeFont = new Font(rupeeBaseFont, 9.2f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeBoldFont = new Font(rupeeBaseFont, 9.4f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeOfferFont = new Font(rupeeBaseFont, 9.2f, Font.BOLD, COLOR_GOLD_ACCENT);
            rupeeGoldBoldFont = new Font(rupeeBaseFont, 10.5f, Font.BOLD, COLOR_HEADER_TEXT);
            hasUnicodeRupee = true;
        } else {
            rupeeRegularFont = new Font(Font.HELVETICA, 9.0f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeFont = new Font(Font.HELVETICA, 9.2f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeBoldFont = new Font(Font.HELVETICA, 9.4f, Font.BOLD, COLOR_SLATE_DARK);
            rupeeOfferFont = new Font(Font.HELVETICA, 9.2f, Font.BOLD, COLOR_GOLD_ACCENT);
            rupeeGoldBoldFont = new Font(Font.HELVETICA, 10.5f, Font.BOLD, COLOR_HEADER_TEXT);
            hasUnicodeRupee = false;
        }

        BaseFont emojiBaseFont = tryLoadFont(
                new String[]{"C:/Windows/Fonts/seguiemj.ttf"},
                BaseFont.IDENTITY_H
        );
        categoryEmojiFont = emojiBaseFont != null
                ? new Font(emojiBaseFont, 9.6f, Font.NORMAL, COLOR_GOLD_ACCENT)
                : null;
    }

    private BaseFont tryLoadFont(String[] candidates, String encoding) {
        for (String candidate : candidates) {
            try {
                return BaseFont.createFont(candidate, encoding, BaseFont.EMBEDDED);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private Font pdfFont(float size, boolean bold, Color color, String sampleText) {
        String text = sampleText == null ? "" : sampleText;
        BaseFont win = bold ? baseBoldWin : baseRegularWin;
        BaseFont uni = bold ? baseBoldUni : baseRegularUni;
        // Bold TTF fonts already have bold glyph outlines; applying Font.BOLD adds a heavy faux-bold stroke.
        if (win != null && canEncodeWinAnsi(win, text)) {
            int style = (bold && win == baseRegularWin) ? Font.BOLD : Font.NORMAL;
            return new Font(win, size, style, color);
        }
        if (uni != null) {
            int style = (bold && uni == baseRegularUni) ? Font.BOLD : Font.NORMAL;
            return new Font(uni, size, style, color);
        }
        return new Font(Font.HELVETICA, size, bold ? Font.BOLD : Font.NORMAL, color);
    }

    private boolean canEncodeWinAnsi(BaseFont winFont, String text) {
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n' || cp == '\r' || cp == '\t') continue;
            if (!winFont.charExists(cp)) {
                return false;
            }
        }
        return true;
    }

    public QuotationPdfService(
            QuotationRepository quotationRepository,
            QuotationRoomRepository quotationRoomRepository,
            QuotationItemRepository quotationItemRepository,
            NumberToWordsService numberToWordsService,
            BranchRepository branchRepository,
            PricingRepository pricingRepository,
            QuotationCalculationService quotationCalculationService
    ) {
        this(quotationRepository, quotationRoomRepository, quotationItemRepository,
             numberToWordsService, branchRepository, pricingRepository, quotationCalculationService, null);
    }

    public QuotationPdfService(
            QuotationRepository quotationRepository,
            QuotationRoomRepository quotationRoomRepository,
            QuotationItemRepository quotationItemRepository,
            NumberToWordsService numberToWordsService,
            BranchRepository branchRepository,
            PricingRepository pricingRepository
    ) {
        this(quotationRepository, quotationRoomRepository, quotationItemRepository,
             numberToWordsService, branchRepository, pricingRepository, null, null);
    }

    public void setQuotationViewGradeService(QuotationViewGradeService quotationViewGradeService) {
        this.quotationViewGradeService = quotationViewGradeService;
    }

    // ============================================================
    // GENERATE 7-PAGE REFERENCE-BASED QUOTATION PDF
    // ============================================================

    public byte[] generateQuotationPdf(Long quotationId) {
        return generateQuotationPdf(quotationId, null);
    }

    public byte[] generateQuotationPdf(Long quotationId, PricingMode targetGrade) {
        try {
            Quotation quotation = quotationRepository.findById(quotationId)
                    .orElseThrow(() -> new RuntimeException("Quotation not found with ID: " + quotationId));

            // Determine effective grade
            PricingMode effectiveGrade = targetGrade;
            if (effectiveGrade == null) {
                if (quotation.getSelectedGrade() != null) {
                    effectiveGrade = quotation.getSelectedGrade();
                } else if (quotation.getParent() != null && quotation.getParent().getSelectedGrade() != null) {
                    effectiveGrade = quotation.getParent().getSelectedGrade();
                } else if (quotation.getPricingMode() != null) {
                    effectiveGrade = quotation.getPricingMode();
                } else {
                    effectiveGrade = PricingMode.PREMIUM;
                }
            }

            // Check if there is a child quotation for this grade
            Quotation parent = quotation.getParent() != null ? quotation.getParent() : quotation;
            Quotation childQuote = parent.getChildForGrade(effectiveGrade);
            if (childQuote != null && childQuote.getId() != null) {
                quotation = childQuote;
            }

            // Fetch branch dynamically from Branch Management data
            Branch branch = quotation.getBranch();
            if (branch == null && parent.getBranch() != null) {
                branch = parent.getBranch();
            }
            if (branch != null && branch.getId() != null) {
                branch = branchRepository.findById(branch.getId()).orElse(branch);
            }

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 25, 25, 46, 20);
            PdfWriter writer = PdfWriter.getInstance(document, outputStream);
            document.setMargins(25, 25, 46, 20);
            document.open();

            // ----------------------------------------------------
            // PAGE 1: COVER PAGE
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_1.jpg",
                    new String[]{
                            "PRAVIN KITCHENS & INTERIORS",
                            "20 Years of Quality Interiors",
                            "PREMIUM INTERIOR ESTIMATE & GUIDELINES",
                            "Turnkey Modular Interiors & Custom Carpentry",
                            "100% Factory Made",
                            "10 Years Warranty",
                            "Transparent Pricing",
                            "Termite & Borer Proof",
                            "On-Time Delivery",
                            "www.pravinkitchen.com",
                            "Email: pravinkitchens@gmail.com",
                            "Mobile: +91 9787769970"
                    },
                    1
            );
            document.newPage();

            // ----------------------------------------------------
            // PAGE 2: DYNAMIC MARKETING QUOTATION
            // ----------------------------------------------------
            renderDynamicMarketingQuotationPage(document, writer, quotation, branch, effectiveGrade);
            document.newPage();

            // ----------------------------------------------------
            // PAGE 3: PAYMENT TERMS & WHY CHOOSE US
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_3.jpg",
                    new String[]{
                            "Payment Terms",
                            "10% Token: Commencement of 3D design on receipt of token",
                            "50% Advance: Drawing will be sent for production on receipt of advance",
                            "35% Part Payment: After the completion of frame work",
                            "5% Final Payment: The last day of work completion in site",
                            "Why Choose Us",
                            "Reason and Your Benefits",
                            "Factory Finish",
                            "10 Years Warranty",
                            "Pravin Kitchens & Interiors"
                    },
                    3
            );
            document.newPage();

            // ----------------------------------------------------
            // PAGE 4: ESTIMATE INCLUDES/EXCLUDES, QUALITY POLICY & WARRANTY
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_4.jpg",
                    new String[]{
                            "Estimate Includes",
                            "Estimate Excludes",
                            "Item Which Can Be Included Only at the Time of Designing",
                            "Quality Policy",
                            "Warranty",
                            "Pravin Kitchens & Interiors"
                    },
                    4
            );
            document.newPage();

            // ----------------------------------------------------
            // PAGE 5: CARE INSTRUCTIONS
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_5.jpg",
                    new String[]{
                            "Care Instructions",
                            "Cleaning of laminated plywood, BWP and hardwood finish board cabinets",
                            "Cleaning of accessories and appliances",
                            "Things that may damage metal parts",
                            "Water leakage",
                            "Homes locked for several weeks",
                            "Note"
                    },
                    5
            );
            document.newPage();

            // ----------------------------------------------------
            // PAGE 6: UNEXPECTED DELAYS & HANDOVER
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_6.jpg",
                    new String[]{
                            "Unexpected Delays",
                            "Final Cleaning",
                            "Handover & Final Inspection",
                            "Handover of the site",
                            "Final inspection",
                            "Contents"
                    },
                    6
            );
            document.newPage();

            // ----------------------------------------------------
            // PAGE 7: INSTRUCTIONS & GUIDELINES
            // ----------------------------------------------------
            renderTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_7.jpg",
                    new String[]{
                            "Instructions & Guidelines",
                            "3D Designs",
                            "Copyright",
                            "Site Readiness",
                            "Additional Works / Requirements",
                            "Electrical / Plumbing and Other Requirements",
                            "Pravin Kitchens & Interiors"
                    },
                    7
            );

            // ----------------------------------------------------
            // PAGE 8: WARRANTY EXCLUSIONS & WARRANTY CONDITIONS
            // ----------------------------------------------------
            document.newPage();
            renderPdfTemplatePage(
                    writer,
                    document,
                    "/pdf-templates/page_8.pdf",
                    new String[]{
                            "Warranty Exclusions",
                            "The warranty does not cover damages arising from the following circumstances",
                            "Damage to panels, cabinets, or furniture caused by water leakage or moisture infiltration",
                            "Damage resulting from improper use, misuse, abuse, or negligence",
                            "Damage caused by poor-quality building construction or structural defects",
                            "Damage resulting from accidents, fire, flooding, wall dampness, pests",
                            "Damage caused by lightning, natural disasters, or other unforeseen natural calamities",
                            "Damage to handles, doors, hinges, or other components caused by excessive force, hanging on them, stepping on them",
                            "Damage caused by using inappropriate cleaning agents or incorrect cleaning methods",
                            "Any product that has been repaired, modified, or serviced by an unauthorized third-party technician",
                            "Warranty conditions",
                            "The customer is entitled to a warranty claim only against manufacturing defects",
                            "Company will not replacing or repairing the entire unit as our coverage is limited only to the area of the product original damaged",
                            "Warranty will be void if the completed certificate amount is not settled by client or any service amount is pending from the previous services",
                            "To receive warranty service, the client has to submit their final completed certificate",
                            "Terms and conditions",
                            "Pravin Kitchens & Interiors"
                    }
            );

            document.close();
            return outputStream.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("PDF generation failed: " + e.getMessage(), e);
        }
    }

    // ============================================================
    // PAGE 2 DYNAMIC MARKETING QUOTATION IMPLEMENTATION
    // ============================================================

    private void renderDynamicMarketingQuotationPage(
            Document document,
            PdfWriter writer,
            Quotation quotation,
            Branch branch
    ) throws Exception {
        renderDynamicMarketingQuotationPage(document, writer, quotation, branch, null);
    }

    private void renderDynamicMarketingQuotationPage(
            Document document,
            PdfWriter writer,
            Quotation quotation,
            Branch branch,
            PricingMode effectiveGrade
    ) throws Exception {

        // For all subsequent continuation pages (pages 3, 4, etc.), apply a noticeably increased top margin (72pt = 1.0 inch)
        // Note: The first quotation page has already opened with its existing 46pt top margin.
        // Calling setMargins here configures nextMarginTop so every continuation page (both manual and automatic
        // page breaks) starts noticeably further down with generous top white space.
        document.setMargins(25, 25, 72f, 20);

        // ========================================================
        // 1. TOP HEADER TABLE (BRAND & ADDRESS ON LEFT, QUOTE INFO ON RIGHT)
        // ========================================================
        PdfPTable topHeaderTable = new PdfPTable(2);
        topHeaderTable.setWidthPercentage(100);
        topHeaderTable.setWidths(new float[]{48f, 52f});
        topHeaderTable.setSpacingAfter(4f);

        // --- LEFT COLUMN: BRAND NAME + ADDRESS ---
        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.NO_BORDER);
        leftCell.setPadding(0);
        leftCell.setPaddingRight(14f); // Spacing between company info and quotation info

        Paragraph companyName = new Paragraph("PRAVIN KITCHENS & INTERIORS", pdfFont(18.5f, true, COLOR_NAVY, "PRAVIN KITCHENS & INTERIORS"));
        companyName.setLeading(22f);
        companyName.setSpacingAfter(5f);
        leftCell.addElement(companyName);

        StringBuilder addrSb = new StringBuilder();
        String branchAddress = (branch != null && branch.getBranchAddress() != null && !branch.getBranchAddress().isBlank())
                ? sanitizeForPdf(branch.getBranchAddress())
                : null;

        if (branchAddress != null && !branchAddress.isBlank()) {
            addrSb.append(branchAddress).append("\n");
        } else if (branch != null && branch.getName() != null && !branch.getName().isBlank()) {
            addrSb.append("Branch: ").append(sanitizeForPdf(branch.getName())).append("\n");
        } else {
            addrSb.append("Azhagiamandapam, Kanyakumari Dist - 629167\n");
        }

        if (branch != null && branch.getWhatsapp() != null && !branch.getWhatsapp().isBlank()) {
            addrSb.append("Mobile: ").append(sanitizeForPdf(branch.getWhatsapp())).append("\n");
        } else {
            addrSb.append("Mobile: +91 9787769970\n");
        }

        if (branch != null && branch.getEmail() != null && !branch.getEmail().isBlank()) {
            addrSb.append("Email: ").append(sanitizeForPdf(branch.getEmail())).append(" | Web: www.pravinkitchen.com");
        } else {
            addrSb.append("Email: pravinkitchens@gmail.com | Web: www.pravinkitchen.com");
        }

        String addrText = addrSb.toString();
        Paragraph addressPar = new Paragraph(addrText, pdfFont(9.2f, false, COLOR_TEXT_MUTED, addrText));
        addressPar.setLeading(13.5f);

        leftCell.addElement(addressPar);
        topHeaderTable.addCell(leftCell);

        // --- RIGHT COLUMN: QUOTATION METADATA ---
        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.NO_BORDER);
        rightCell.setPadding(0);
        rightCell.setPaddingLeft(6f);
        rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);

        PricingMode gradeForPage = effectiveGrade;
        if (gradeForPage == null) {
            if (quotation.getSelectedGrade() != null) {
                gradeForPage = quotation.getSelectedGrade();
            } else if (quotation.getParent() != null && quotation.getParent().getSelectedGrade() != null) {
                gradeForPage = quotation.getParent().getSelectedGrade();
            } else if (quotation.getPricingMode() != null) {
                gradeForPage = quotation.getPricingMode();
            } else {
                gradeForPage = PricingMode.PREMIUM;
            }
        }

        String qType = formatSingleGrade(gradeForPage);

        PdfPTable metaTable = new PdfPTable(2);
        metaTable.setWidthPercentage(100);
        metaTable.setWidths(new float[]{40f, 60f});
        metaTable.setSpacingBefore(0f);

        addMetaRow(metaTable, "Quotation No:", safe(quotation.getQuotationNumber()));
        addMetaRow(metaTable, "Quotation Type:", qType);

        String dateStr = quotation.getQuotationDate() != null
                ? quotation.getQuotationDate().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
                : "-";
        addMetaRow(metaTable, "Quotation Date:", dateStr);

        LocalDate validUntil = quotation.getValidUntil();
        if (validUntil == null && quotation.getQuotationDate() != null) {
            validUntil = quotation.getQuotationDate().plusDays(365);
        }
        String validUntilStr = validUntil != null
                ? validUntil.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
                : "-";
        addMetaRow(metaTable, "Valid Until:", validUntilStr);

        String custName = quotation.getCustomer() != null ? safe(quotation.getCustomer().getName()) : "—";
        addMetaRow(metaTable, "Customer Name:", custName.isBlank() ? "—" : custName);

        String custAddr = "—";
        if (quotation.getCustomer() != null) {
            if (quotation.getCustomer().getAddress() != null && !quotation.getCustomer().getAddress().isBlank()) {
                custAddr = quotation.getCustomer().getAddress().trim();
            }
        }
        addMetaRow(metaTable, "Customer Address:", custAddr);

        String divisionVal = "—";
        if (quotation.getBranch() != null && quotation.getBranch().getName() != null && !quotation.getBranch().getName().isBlank()) {
            divisionVal = quotation.getBranch().getName().trim();
        } else if (quotation.getCustomer() != null && quotation.getCustomer().getBranch() != null && quotation.getCustomer().getBranch().getName() != null && !quotation.getCustomer().getBranch().getName().isBlank()) {
            divisionVal = quotation.getCustomer().getBranch().getName().trim();
        } else if (quotation.getDivision() != null && quotation.getDivision().getName() != null && !quotation.getDivision().getName().isBlank()) {
            divisionVal = quotation.getDivision().getName().trim();
        } else if (branch != null && branch.getName() != null && !branch.getName().isBlank()) {
            divisionVal = branch.getName().trim();
        }
        addMetaRow(metaTable, "Division:", divisionVal);

        rightCell.addElement(metaTable);
        topHeaderTable.addCell(rightCell);

        document.add(topHeaderTable);

        // Full-width Accent Line
        LineSeparator headerDivider = new LineSeparator(1.5f, 100, COLOR_GOLD, Element.ALIGN_CENTER, -2);
        document.add(headerDivider);

        // ========================================================
        // 2. SECTION TITLE: QUOTE SUMMARY
        // ========================================================
        Paragraph summaryTitle = new Paragraph("Quote Summary", new Font(Font.HELVETICA, 13.5f, Font.BOLD, COLOR_NAVY));
        summaryTitle.setSpacingBefore(3f);
        summaryTitle.setSpacingAfter(4f);
        document.add(summaryTitle);

        // ========================================================
        // 3. QUOTE SUMMARY TABLE (5 to 7 COLUMNS BASED ON TOGGLES)
        //    Columns: #, ROOM, MATERIAL, [SIZE], [SQ.FT], AMOUNT, OFFER PRICE
        // ========================================================
        boolean showSize = quotation.getShowSize() == null || quotation.getShowSize();
        boolean showSqft = quotation.getShowSqft() == null || quotation.getShowSqft();
        int numColumns = 5 + (showSize ? 1 : 0) + (showSqft ? 1 : 0);
        float[] columnWidths;
        if (showSize && showSqft) {
            // 7 columns: #, ROOM, MATERIAL, SIZE, SQ.FT, AMOUNT, OFFER PRICE
            columnWidths = new float[]{3.8f, 14.0f, 30.2f, 18.3f, 7.2f, 12.5f, 14.0f};
        } else if (showSize && !showSqft) {
            // 6 columns: #, ROOM, MATERIAL, SIZE, AMOUNT, OFFER PRICE
            columnWidths = new float[]{4.0f, 15.0f, 32.0f, 20.5f, 13.5f, 15.0f};
        } else if (!showSize && showSqft) {
            // 6 columns: #, ROOM, MATERIAL, SQ.FT, AMOUNT, OFFER PRICE
            columnWidths = new float[]{4.5f, 17.5f, 38.5f, 9.0f, 14.5f, 16.0f};
        } else {
            // 5 columns: #, ROOM, MATERIAL, AMOUNT, OFFER PRICE
            columnWidths = new float[]{5.0f, 19.5f, 43.0f, 15.5f, 17.0f};
        }

        boolean isGradeSwitched = (effectiveGrade != null && quotation.getPricingMode() != null && effectiveGrade != quotation.getPricingMode());

        // --- COLLECT ROOMS & GROUP ITEMS BY FLOOR -> ROOM -> CATEGORY ---
        List<PdfRoomGroup> roomGroups = new ArrayList<>();
        boolean usedGradeService = false;
        QuotationViewGradeService.GradeViewResponse gradeData = null;

        if (isGradeSwitched && quotationViewGradeService != null) {
            try {
                gradeData = quotationViewGradeService.getGradeViewData(quotation.getId(), gradeForPage);
                if (gradeData != null && gradeData.success() && gradeData.rooms() != null && !gradeData.rooms().isEmpty()) {
                    usedGradeService = true;
                    for (QuotationViewGradeService.GradeViewRoomDto roomDto : gradeData.rooms()) {
                        if (roomDto.items() == null || roomDto.items().isEmpty()) continue;
                        String floorName = roomDto.floor() != null && !roomDto.floor().isBlank() ? roomDto.floor().trim() : "GROUND FLOOR";
                        String roomLabel = roomDto.room() != null && !roomDto.room().isBlank() ? roomDto.room().trim() : "Room";
                        PdfRoomGroup roomGroup = new PdfRoomGroup(floorName, roomLabel);

                        for (QuotationViewGradeService.GradeViewItemDto itemDto : roomDto.items()) {
                            String rawCat = itemDto.categoryName() != null && !itemDto.categoryName().isBlank() ? itemDto.categoryName().trim() : "GENERAL";
                            String catName = WorkCategoryService.stripLeadingCategoryEmoji(rawCat);
                            String catEmoji = (itemDto.categoryIcon() != null && !itemDto.categoryIcon().isBlank())
                                    ? itemDto.categoryIcon().trim()
                                    : WorkCategoryService.resolveCategoryEmoji(rawCat, null);
                            roomGroup.setCategoryEmoji(catName, catEmoji);
                            String workType = safe(itemDto.workTypeName());
                            if (workType.isBlank() || workType.equals("-")) {
                                workType = "-";
                            }

                            String cleanMatName = sanitizeForPdf(MaterialNameFormatter.stripGradeLabel(safe(itemDto.materialName())));
                            String cleanOptionName = sanitizeForPdf(MaterialNameFormatter.stripGradeLabel(safe(itemDto.materialOptionName())));
                            if (cleanMatName.equals("-")) cleanMatName = "";
                            if (cleanOptionName.equals("-")) cleanOptionName = "";
                            String materialText = !cleanMatName.isBlank() ? cleanMatName : cleanOptionName;
                            if (!cleanOptionName.isBlank() && !cleanMatName.isBlank() && !cleanOptionName.equalsIgnoreCase(cleanMatName)) {
                                materialText = cleanMatName + " - " + cleanOptionName;
                            }
                            if (materialText.isBlank()) {
                                materialText = "-";
                            }

                            String spec = sanitizeForPdfPreserveNewlines(safe(itemDto.specification()));
                            String rawMatNameDto = itemDto.materialName() != null ? sanitizeForPdf(itemDto.materialName()) : "";
                            int parenIdx = rawMatNameDto.indexOf('(');
                            if (parenIdx > 0) {
                                rawMatNameDto = rawMatNameDto.substring(0, parenIdx).trim();
                            }
                            if (!rawMatNameDto.isBlank() && spec.toUpperCase().startsWith(rawMatNameDto.toUpperCase())) {
                                spec = spec.substring(rawMatNameDto.length()).trim();
                                if (spec.startsWith("-") || spec.startsWith(":")) {
                                    spec = spec.substring(1).trim();
                                }
                            }
                            if (!itemDto.materialAvailable() && itemDto.availabilityMessage() != null && !itemDto.availabilityMessage().isBlank()) {
                                spec = spec.isBlank() ? itemDto.availabilityMessage() : (spec + "\n" + itemDto.availabilityMessage());
                            }

                            String sizeStr = safe(itemDto.pdfDimensions() != null ? itemDto.pdfDimensions() : itemDto.dimensions())
                                    .replace("<br>", "\n").replace("<br/>", "\n");
                            String sqftStr = safe(itemDto.sqft());
                            String unitStr = safe(itemDto.unit());
                            String amtSource = (itemDto.originalAmount() != null && !itemDto.originalAmount().isBlank())
                                    ? itemDto.originalAmount() : itemDto.amount();
                            String amtStr = safe(amtSource).replace("₹", "").replace(",", "").trim();
                            BigDecimal itemAmt = BigDecimal.ZERO;
                            try {
                                if (!amtStr.isBlank()) itemAmt = new BigDecimal(amtStr);
                            } catch (Exception ignored) {}

                            BigDecimal offerAmt = itemAmt;
                            if (itemDto.offerPrice() != null && !itemDto.offerPrice().isBlank()) {
                                String offStr = safe(itemDto.offerPrice()).replace("₹", "").replace(",", "").trim();
                                try {
                                    if (!offStr.isBlank()) offerAmt = new BigDecimal(offStr);
                                } catch (Exception ignored) {}
                            }

                            PdfItemData itemData = new PdfItemData(
                                    workType,
                                    materialText,
                                    spec,
                                    itemDto.imageUrl(),
                                    sizeStr,
                                    sqftStr,
                                    unitStr,
                                    itemAmt,
                                    offerAmt
                            );
                            roomGroup.addItem(catName, itemData);
                        }
                        if (!roomGroup.categories.isEmpty()) {
                            roomGroups.add(roomGroup);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Error getting grade view data for PDF: {}", e.getMessage());
                usedGradeService = false;
                roomGroups.clear();
            }
        }

        List<QuotationRoom> rooms = WorkCategoryService.sortRoomsWithAccessoriesOnlyLast(
                quotationRoomRepository.findByQuotationId(quotation.getId()),
                r -> quotationItemRepository.findByQuotationRoomId(r.getId())
        );
        if (!usedGradeService) {
            for (QuotationRoom room : rooms) {
                if (!Boolean.TRUE.equals(room.getActive())) {
                    continue;
                }
                String floorName = room.getFloor() != null && !room.getFloor().isBlank() ? room.getFloor().trim() : "GROUND FLOOR";
                String roomLabel = room.getRoom() != null && !room.getRoom().isBlank() ? room.getRoom().trim() : "Room";
                PdfRoomGroup roomGroup = new PdfRoomGroup(floorName, roomLabel);
                List<QuotationItem> items = WorkCategoryService.sortItemsWithAccessoriesLast(
                        quotationItemRepository.findByQuotationRoomId(room.getId())
                );

                for (QuotationItem item : items) {
                    if (!Boolean.TRUE.equals(item.getActive())) {
                        continue;
                    }

                    // Work Category
                    String rawCatName = item.getWorkCategory() != null ? safe(item.getWorkCategory().getName()) : "GENERAL";
                    String catName = WorkCategoryService.stripLeadingCategoryEmoji(rawCatName);
                    String catEmoji = WorkCategoryService.resolveCategoryEmoji(
                            rawCatName,
                            item.getWorkCategory() != null ? item.getWorkCategory().getIcon() : null);
                    roomGroup.setCategoryEmoji(catName, catEmoji);

                    // Work Type (shown in ROOM column)
                    String workType = QuotationViewGradeService.resolveWorkTypeName(item, catName);

                    // Material & Option (strip grade suffixes cleanly)
                    String rawMatName = item.getMaterial() != null ? safe(item.getMaterial().getName()).trim() : "";
                    String optionName = item.getMaterialOption() != null ? safe(item.getMaterialOption().getName()).trim() : "";

                    String cleanMatName = MaterialNameFormatter.stripGradeLabel(rawMatName);
                    String cleanOptionName = MaterialNameFormatter.stripGradeLabel(optionName);

                    String baseName = !cleanMatName.isBlank() ? cleanMatName : cleanOptionName;
                    String optionSuffix = (!cleanOptionName.isBlank() && !cleanOptionName.equalsIgnoreCase(cleanMatName) && !cleanMatName.isBlank())
                            ? " - " + cleanOptionName : "";
                    String materialText = baseName;
                    if (!materialText.isBlank()) {
                        materialText = materialText + optionSuffix;
                    } else {
                        materialText = "-";
                    }

                    // Specifications
                    String specification = sanitizeForPdfPreserveNewlines(safe(item.getSpecification()));
                    if (specification.isBlank() && item.getMaterialSpecification() != null) {
                        specification = sanitizeForPdfPreserveNewlines(safe(item.getMaterialSpecification().getName()));
                    }
                    if (!rawMatName.isBlank() && specification.toUpperCase().startsWith(rawMatName.toUpperCase())) {
                        specification = specification.substring(rawMatName.length()).trim();
                        if (specification.startsWith("-") || specification.startsWith(":")) {
                            specification = specification.substring(1).trim();
                        }
                    }

                    // Sq.Ft
                    BigDecimal sqft = item.getCalculatedSqft() != null ? item.getCalculatedSqft() : BigDecimal.ZERO;

                    // Size & Sq.Ft
                    boolean isRoll = item.getMeasurementType() == MeasurementType.ROLL || (item.getMaterial() != null && item.getMaterial().getMeasurementType() == MeasurementType.ROLL);
                    boolean isSqft = !isRoll && (item.getMeasurementType() == null || item.getMeasurementType().isSqft());
                    String sizeStr;
                    String sqftStr;
                    if (isRoll || isSqft) {
                        String itemFormula = resolveItemFormula(item);
                        if (quotationViewGradeService != null) {
                            sizeStr = safe(quotationViewGradeService.buildPdfDimensionsString(item, itemFormula))
                                    .replace("<br>", "\n").replace("<br/>", "\n");
                        } else {
                            sizeStr = QuotationViewGradeService.formatFormulaDimension(
                                    itemFormula, item.getLengthValue(), item.getWidthValue(), item.getHeightValue());
                        }
                        sqftStr = format(sqft);
                    } else {
                        BigDecimal qty = (item.getQuantity() != null && item.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                                ? item.getQuantity()
                                : BigDecimal.ONE;
                        sizeStr = "Qty: " + qty.stripTrailingZeros().toPlainString();
                        sqftStr = "-";
                    }

                    // Unit
                    PricingMode effectiveMode = item.getEffectivePricingMode() != null ? item.getEffectivePricingMode() : gradeForPage;
                    String unitStr = resolveUnit(item, effectiveMode);

                    // Amounts
                    BigDecimal rate = item.getRate() != null ? item.getRate() : BigDecimal.ZERO;
                    BigDecimal amount = item.getAmount() != null
                            ? item.getAmount()
                            : (isRoll
                                    ? rate.multiply(item.getQuantity() != null ? item.getQuantity() : BigDecimal.ONE)
                                    : (isSqft ? rate.multiply(sqft) : rate.multiply(item.getQuantity() != null ? item.getQuantity() : BigDecimal.ONE)));

                    if (isRoll) {
                        BigDecimal rolls = item.getQuantity() != null ? item.getQuantity() : BigDecimal.ONE;
                        BigDecimal cov = item.getCoveragePerRoll() != null ? item.getCoveragePerRoll()
                                : (item.getMaterial() != null && item.getMaterial().getCoveragePerRoll() != null ? item.getMaterial().getCoveragePerRoll() : null);
                        String covText = cov != null ? cov.stripTrailingZeros().toPlainString() : "-";
                        String rollDetails = rolls.stripTrailingZeros().toPlainString() + " Roll(s) (Coverage: " + covText + " Sq.ft/Roll @ " + (hasUnicodeRupee ? "₹\u00A0" : "Rs.\u00A0") + com.example.pravin_quotation.util.IndianCurrencyFormatter.formatBigDecimal(rate) + "/Roll)";
                        if (specification == null || specification.isBlank()) {
                            specification = rollDetails;
                        } else {
                            specification = specification + "\n" + rollDetails;
                        }
                    }
                    BigDecimal offerPrice = item.getOfferPrice();
                    if (offerPrice == null || offerPrice.compareTo(BigDecimal.ZERO) <= 0) {
                        offerPrice = amount;
                    }

                    String itemImageUrl = item.getImageUrl();
                    if ((itemImageUrl == null || itemImageUrl.isBlank()) && item.getMaterial() != null) {
                        itemImageUrl = item.getMaterial().getImageUrl();
                    }

                    PdfItemData itemData = new PdfItemData(
                            workType,
                            materialText,
                            specification,
                            itemImageUrl,
                            sizeStr,
                            sqftStr,
                            unitStr,
                            amount,
                            offerPrice
                    );
                    roomGroup.addItem(catName, itemData);
                }
                if (!roomGroup.categories.isEmpty()) {
                    roomGroups.add(roomGroup);
                }
            }
        }

        // Ensure Accessories category always appears last inside every room group, and Accessories-only room groups appear last
        for (PdfRoomGroup rg : roomGroups) {
            rg.orderCategoriesWithAccessoriesLast();
        }
        roomGroups = sortRoomGroupsWithAccessoriesLast(roomGroups);

        // --- GROUP ROOMS BY FLOOR PRESERVING SAVED FLOOR ORDER ---
        java.util.Map<String, List<PdfRoomGroup>> roomsByFloor = new java.util.LinkedHashMap<>();
        for (PdfRoomGroup rg : roomGroups) {
            String floorKey = rg.floorName.trim().toUpperCase(Locale.ROOT);
            roomsByFloor.computeIfAbsent(floorKey, k -> new ArrayList<>()).add(rg);
        }

        // --- COLLECT CATEGORY OCCURRENCE COUNTS & EMOJIS ACROSS THE ENTIRE QUOTATION ---
        java.util.Map<String, Integer> categoryTotalCounts = new java.util.HashMap<>();
        java.util.Map<String, String> categoryEmojiMap = new java.util.HashMap<>();
        for (PdfRoomGroup rg : roomGroups) {
            for (String catKey : rg.categories.keySet()) {
                String normalizedKey = catKey.trim().toUpperCase(Locale.ROOT);
                categoryTotalCounts.merge(normalizedKey, 1, Integer::sum);
                String em = rg.categoryEmojis.get(catKey);
                if (em != null && !em.isBlank()) {
                    categoryEmojiMap.putIfAbsent(normalizedKey, em);
                }
            }
        }
        java.util.Map<String, Integer> categorySequenceTracker = new java.util.HashMap<>();

        // --- RENDER TABLE ROWS: FLOOR -> CATEGORY -> WORK TYPE HEADING -> MATERIAL ROWS ---
        int serialNumber = 1;
        BigDecimal totalOriginalPrice = BigDecimal.ZERO;
        BigDecimal subtotalOfferPrice = BigDecimal.ZERO;
        boolean isFirstTable = true;

        if (roomsByFloor.isEmpty()) {
            PdfPTable emptyTable = createSectionTable(numColumns, columnWidths);
            addTableHeaders(emptyTable, showSize, showSqft);
            document.add(emptyTable);
            isFirstTable = false;
        }

        int lastRenderedPage = -1;
        int floorIdx = 0;
        for (java.util.Map.Entry<String, List<PdfRoomGroup>> floorEntry : roomsByFloor.entrySet()) {
            List<PdfRoomGroup> floorRooms = floorEntry.getValue();
            String floorDisplayName = floorRooms.get(0).floorName;
            boolean isFloorStart = true;
            boolean isFirstFloor = (floorIdx == 0);
            floorIdx++;

            for (PdfRoomGroup rg : floorRooms) {
                for (java.util.Map.Entry<String, List<PdfItemData>> catEntry : rg.categories.entrySet()) {
                    String catName = catEntry.getKey();
                    String normalizedCatKey = catName.trim().toUpperCase(Locale.ROOT);
                    String displayCatEmoji = categoryEmojiMap.getOrDefault(
                            normalizedCatKey,
                            WorkCategoryService.resolveCategoryEmoji(catName, null));
                    String displayCatName = catName;
                    if (categoryTotalCounts.getOrDefault(normalizedCatKey, 1) > 1) {
                        int seqNum = categorySequenceTracker.merge(normalizedCatKey, 1, Integer::sum);
                        displayCatName = catName.trim() + " " + seqNum;
                    }
                    boolean isCategoryStart = true;
                    int lastCategoryHeadingPage = -1;
                    List<PdfItemData> catItems = catEntry.getValue();
                    String prevWorkType = null;

                    for (int itemPos = 0; itemPos < catItems.size(); itemPos++) {
                        PdfItemData it = catItems.get(itemPos);
                        totalOriginalPrice = totalOriginalPrice.add(it.price);
                        subtotalOfferPrice = subtotalOfferPrice.add(it.offerPrice);

                        String fullWorkType = (it.workType != null && !it.workType.isBlank())
                                ? it.workType.trim().toUpperCase(Locale.ROOT)
                                : "-";
                        boolean isFirstInWorkTypeGroup = (prevWorkType == null || !fullWorkType.equalsIgnoreCase(prevWorkType));
                        String serialStr = String.valueOf(serialNumber++);
                        prevWorkType = fullWorkType;

                        boolean sameWorkTypeFollows = false;
                        if (itemPos + 1 < catItems.size()) {
                            PdfItemData nextIt = catItems.get(itemPos + 1);
                            String nextWorkType = (nextIt.workType != null && !nextIt.workType.isBlank())
                                    ? nextIt.workType.trim().toUpperCase(Locale.ROOT)
                                    : "-";
                            sameWorkTypeFollows = fullWorkType.equalsIgnoreCase(nextWorkType);
                        }
                        Color rowBottomColor = sameWorkTypeFollows
                                ? Color.WHITE
                                : COLOR_WORKTYPE_BORDER;
                        float rowBottomWidth = sameWorkTypeFollows
                                ? 0f
                                : 0.85f;

                        PdfPTable rowTable = createSectionTable(numColumns, columnWidths);
                        boolean addedHeadersInThisRow = false;
                        if (isFirstTable) {
                            addTableHeaders(rowTable, showSize, showSqft);
                            addedHeadersInThisRow = true;
                            isFirstTable = false;
                        }

                        boolean addedFloorHeadingInThisRow = false;
                        if (isFloorStart) {
                            addFloorHeadingRow(rowTable, floorDisplayName);
                            addedFloorHeadingInThisRow = true;
                            isFloorStart = false;
                        }

                        boolean addedCategoryHeadingInThisRow = false;
                        if (isCategoryStart) {
                            addCategoryHeadingRow(rowTable, displayCatEmoji, displayCatName);
                            addedCategoryHeadingInThisRow = true;
                            isCategoryStart = false;
                        }

                        // Work Type heading appears on its own row above its material rows; S.No. aligns with first material
                        if (isFirstInWorkTypeGroup) {
                            addWorkTypeHeadingRow(rowTable, fullWorkType, showSize, showSqft);
                        }

                        // # (first col), ROOM (blank - heading row above), MATERIAL, [SIZE], [SQ.FT], AMOUNT, OFFER PRICE (last col)
                        addSummaryBodyCell(rowTable, serialStr, Element.ALIGN_CENTER, true, 9.0f, true, COLOR_SLATE_MUTED, true, false, rowBottomColor, rowBottomWidth);
                        addSummaryBodyCell(rowTable, "", Element.ALIGN_LEFT, false, 8.8f, true, COLOR_SLATE_DARK, false, false, rowBottomColor, rowBottomWidth);
                        addMaterialCell(rowTable, it.materialText, formatSpecificationForPdf(it.specification), it.imageUrl, false, rowBottomColor, rowBottomWidth);
                        if (showSize) {
                            addSummaryBodyCell(rowTable, it.sizeStr, Element.ALIGN_LEFT, false, 8.4f, false, COLOR_SLATE_MID, false, false, rowBottomColor, rowBottomWidth);
                        }
                        if (showSqft) {
                            addSummaryBodyCell(rowTable, it.sqftStr, Element.ALIGN_CENTER, true, 8.8f, false, COLOR_SLATE_MID, false, false, rowBottomColor, rowBottomWidth);
                        }
                        addSummaryRupeeCell(rowTable, rupees(it.price), rupeeRegularFont, false, false, rowBottomColor, rowBottomWidth);
                        addSummaryOfferPriceCell(rowTable, rupees(it.offerPrice), it.discountLabel, false, true, rowBottomColor, rowBottomWidth);

                        rowTable.setKeepTogether(true);
                        rowTable.setTotalWidth(document.right() - document.left());
                        rowTable.calculateHeights(true);
                        float rowHeight = rowTable.getTotalHeight();
                        float extraReserve = 12f;
                        float floorGap = (!isFirstFloor && addedFloorHeadingInThisRow) ? 8.0f : 0f;

                        float availableSpace = writer.getVerticalPosition(false) - document.bottom();
                        float fullPageHeight = document.top() - document.bottom();

                        if (availableSpace < rowHeight + floorGap + extraReserve && availableSpace < fullPageHeight - 50f) {
                            document.newPage();
                        }

                        int currentPage = writer.getPageNumber();
                        boolean isContinuationPageTop = (lastRenderedPage != -1 && currentPage > lastRenderedPage);
                        if (floorGap > 0f && !isContinuationPageTop) {
                            rowTable.setSpacingBefore(floorGap);
                        }
                        boolean needContCat = (!addedCategoryHeadingInThisRow && currentPage > lastCategoryHeadingPage);
                        if (needContCat) {
                            PdfPTable contTable = createSectionTable(numColumns, columnWidths);
                            addCategoryHeadingRow(contTable, displayCatEmoji, displayCatName, isContinuationPageTop);
                            lastCategoryHeadingPage = currentPage;
                            document.add(contTable);
                        } else if (isContinuationPageTop && !addedHeadersInThisRow && !addedFloorHeadingInThisRow && rowTable.getRow(0) != null) {
                            for (PdfPCell c : rowTable.getRow(0).getCells()) {
                                if (c != null) {
                                    c.setBorderWidthTop(0.85f);
                                    c.setBorderColorTop(COLOR_OUTER_BORDER);
                                }
                            }
                        }

                        document.add(rowTable);
                        lastRenderedPage = writer.getPageNumber();
                        if (addedCategoryHeadingInThisRow) {
                            lastCategoryHeadingPage = currentPage;
                        }
                    }
                }
            }
        }

        // --- PDF FINANCIAL VALUES (SINGLE SOURCE OF TRUTH) ---
        BigDecimal subtotal = subtotalOfferPrice;
        if (subtotal.compareTo(BigDecimal.ZERO) <= 0 && quotation.getSubtotal() != null && quotation.getSubtotal().compareTo(BigDecimal.ZERO) > 0) {
            subtotal = quotation.getSubtotal();
        }

        BigDecimal totalOriginal = totalOriginalPrice.compareTo(BigDecimal.ZERO) > 0 ? totalOriginalPrice : subtotal;

        BigDecimal accessories = zeroIfNull(quotation.getAccessoriesAmount());
        BigDecimal travel = zeroIfNull(quotation.getTravelCharge());
        BigDecimal otherCharges = zeroIfNull(quotation.getOtherCharges());
        BigDecimal discount = zeroIfNull(quotation.getDiscountAmount());
        BigDecimal gstAmount = zeroIfNull(quotation.getGstAmount());
        BigDecimal totalAmount = quotation.getTotalAmount();
        BigDecimal grandTotal = null;

        if (isGradeSwitched && usedGradeService && gradeData != null && gradeData.grandTotalRaw() != null) {
            grandTotal = gradeData.grandTotalRaw();
        } else if (quotation.getGrandTotal() != null) {
            grandTotal = quotation.getGrandTotal();
        } else if (usedGradeService && gradeData != null && gradeData.grandTotalRaw() != null) {
            grandTotal = gradeData.grandTotalRaw();
        }

        BigDecimal calculatedTotalAmount = subtotal.add(accessories).add(travel).add(otherCharges).subtract(discount);
        if (calculatedTotalAmount.compareTo(BigDecimal.ZERO) < 0) {
            calculatedTotalAmount = BigDecimal.ZERO;
        }

        BigDecimal offerAmountForSummary = zeroIfNull(quotation.getOfferAmount());
        BigDecimal offerPct = zeroIfNull(quotation.getOfferPercentage());
        if (isGradeSwitched && offerPct.compareTo(BigDecimal.ZERO) > 0) {
            offerAmountForSummary = calculatedTotalAmount.multiply(offerPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            calculatedTotalAmount = calculatedTotalAmount.subtract(offerAmountForSummary).max(BigDecimal.ZERO);
        }

        if (totalAmount == null || isGradeSwitched) {
            totalAmount = calculatedTotalAmount;
        }

        BigDecimal gstPct = zeroIfNull(quotation.getGstPercentage());
        if (isGradeSwitched) {
            gstAmount = gstPct.compareTo(BigDecimal.ZERO) > 0
                    ? calculatedTotalAmount.multiply(gstPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
        } else if (gstPct.compareTo(BigDecimal.ZERO) > 0 && gstAmount.compareTo(BigDecimal.ZERO) <= 0) {
            gstAmount = calculatedTotalAmount.multiply(gstPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        }

        if (grandTotal == null) {
            grandTotal = calculatedTotalAmount.add(gstAmount);
        }

        // --- GRAND TOTAL CLOSING ROW OF QUOTE SUMMARY TABLE ---
        PdfPTable tableGrandTotalRow = createSectionTable(numColumns, columnWidths);
        addQuoteGrandTotalRow(
                tableGrandTotalRow,
                totalOriginalPrice.add(accessories),
                subtotalOfferPrice.add(accessories)
        );
        tableGrandTotalRow.setSpacingBefore(0f);
        tableGrandTotalRow.setKeepTogether(true);
        tableGrandTotalRow.setTotalWidth(document.right() - document.left());
        tableGrandTotalRow.calculateHeights(true);
        if (writer.getVerticalPosition(false) - document.bottom() < tableGrandTotalRow.getTotalHeight() + 12f) {
            document.newPage();
        }
        document.add(tableGrandTotalRow);

        // --- FINANCIAL SUMMARY ROWS (ADDITIONAL CHARGES, GST, FINAL PAYABLE GRAND TOTAL) ---
        PdfPTable summaryTable = createSectionTable(numColumns, columnWidths);
        summaryTable.setWidthPercentage(100);
        summaryTable.setWidths(columnWidths);
        summaryTable.setKeepTogether(true);
        summaryTable.setSpacingBefore(4f);
        summaryTable.setSpacingAfter(2f);

        // 1. Subtotal: Sum of material offer prices (Offer Price)
        addSummaryRow(summaryTable, "Subtotal", rupees(subtotal), false);

        // 2. Accessories (if configured)
        if (accessories.compareTo(BigDecimal.ZERO) > 0) {
            addSummaryRow(summaryTable, "Accessories", rupees(accessories), false);
        }

        // 3. Travel Charges (if configured)
        if (travel.compareTo(BigDecimal.ZERO) > 0) {
            addSummaryRow(summaryTable, "Travel Charges", rupees(travel), false);
        }

        // 4. Other Charges (with description if configured)
        if (otherCharges.compareTo(BigDecimal.ZERO) > 0) {
            String otherChargesLabel = "Other Charges";
            if (quotation.getOtherChargesDescription() != null && !quotation.getOtherChargesDescription().trim().isEmpty()) {
                String desc = quotation.getOtherChargesDescription().trim();
                char first = desc.charAt(0);
                if (Character.isLowerCase(first)) {
                    desc = Character.toUpperCase(first) + desc.substring(1);
                }
                otherChargesLabel = "Other Charges (" + desc + ")";
            }
            addSummaryRow(summaryTable, otherChargesLabel, rupees(otherCharges), false);
        }

        // Row: Discount (if configured)
        if (discount.compareTo(BigDecimal.ZERO) > 0) {
            addSummaryRow(summaryTable, "Discount", "- " + rupees(discount), false);
        }

        // Row: Offer Price (if configured at quotation level)
        if (offerAmountForSummary.compareTo(BigDecimal.ZERO) > 0) {
            addSummaryRow(summaryTable, "Offer Price", "- " + rupees(offerAmountForSummary), false);
        }

        // 5. Total Amount
        addSummaryRow(summaryTable, "Total Amount", rupees(totalAmount), true);

        // 6. GST
        if (gstAmount.compareTo(BigDecimal.ZERO) > 0) {
            String gstLabel = (quotation.getGstPercentage() != null && quotation.getGstPercentage().compareTo(BigDecimal.ZERO) > 0)
                    ? "GST (" + quotation.getGstPercentage().stripTrailingZeros().toPlainString() + "%)"
                    : "GST";
            addSummaryRow(summaryTable, gstLabel, rupees(gstAmount), false);
        }

        // 7. Grand Total
        addGrandTotalRow(summaryTable, "GRAND TOTAL", grandTotal);

        // ========================================================
        // 4. AMOUNT IN WORDS (Matching exact quotation Grand Total)
        // ========================================================
        Paragraph wordsPar = new Paragraph();
        wordsPar.setKeepTogether(true);
        wordsPar.setSpacingBefore(2f);
        wordsPar.setSpacingAfter(2f);
        wordsPar.add(new Chunk("AMOUNT IN WORDS - ", new Font(Font.HELVETICA, 11.0f, Font.BOLD, COLOR_NAVY)));
        String wordsText = numberToWordsService.convertRupees(grandTotal).toUpperCase();
        wordsPar.add(new Chunk(wordsText, new Font(Font.HELVETICA, 10.5f, Font.BOLD, COLOR_TEXT_DARK)));

        // --- CALCULATE WHETHER COMPLETE AMOUNT SUMMARY BLOCK FITS ON CURRENT PAGE ---
        float tableEndY = writer.getVerticalPosition(false);
        summaryTable.setTotalWidth(document.right() - document.left());
        summaryTable.calculateHeights(true);
        float summaryTableHeight = summaryTable.getTotalHeight();
        float wordsEstimatedHeight = 22f;
        float safetyMargin = 10f;
        float requiredBlockSpace = summaryTableHeight + wordsEstimatedHeight + safetyMargin;
        float availableSpace = tableEndY - document.bottom();

        // If insufficient space is available on current page, move the entire summary block to next page
        if (availableSpace < requiredBlockSpace) {
            document.newPage();
        }

        document.add(summaryTable);
        document.add(wordsPar);

        // ========================================================
        // 5. PAYMENT TERMS BOX (Calculated from Grand Total)
        // ========================================================
        PdfPTable termsTable = new PdfPTable(1);
        termsTable.setWidthPercentage(100);
        termsTable.setKeepTogether(true);
        termsTable.setSpacingBefore(2f);
        termsTable.setSpacingAfter(2f);

        PdfPCell termsCell = new PdfPCell();
        termsCell.setBackgroundColor(COLOR_LIGHT_BG);
        termsCell.setBorderColor(COLOR_BORDER);
        termsCell.setBorderWidth(0.8f);
        termsCell.setPadding(4.5f);

        Paragraph termsHeading = new Paragraph("Payment Terms:", new Font(Font.HELVETICA, 12.0f, Font.BOLD, COLOR_GOLD));
        termsHeading.setSpacingAfter(2.5f);
        termsCell.addElement(termsHeading);

        Font bulletTitleFont = new Font(Font.HELVETICA, 9.8f, Font.BOLD, COLOR_TEXT_DARK);
        Font bulletTextFont = new Font(Font.HELVETICA, 9.5f, Font.NORMAL, COLOR_TEXT_DARK);

        BigDecimal effectiveGrand = grandTotal != null ? grandTotal : BigDecimal.ZERO;
        BigDecimal tokenVal = effectiveGrand.multiply(new BigDecimal("0.10")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal advanceVal = effectiveGrand.multiply(new BigDecimal("0.50")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal partVal = effectiveGrand.multiply(new BigDecimal("0.35")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal finalPaymentVal = effectiveGrand.setScale(0, RoundingMode.HALF_UP)
                .subtract(tokenVal).subtract(advanceVal).subtract(partVal);
        if (finalPaymentVal.compareTo(BigDecimal.ZERO) < 0) {
            finalPaymentVal = BigDecimal.ZERO;
        }

        termsCell.addElement(buildBullet("-  10% Token: ", rupees(tokenVal) + " - Commencement of 3D design on receipt of token."));
        termsCell.addElement(buildBullet("-  50% Advance: ", rupees(advanceVal) + " - Drawing will be sent for production on receipt of advance."));
        termsCell.addElement(buildBullet("-  35% Part Payment: ", rupees(partVal) + " - After the completion of frame work."));
        termsCell.addElement(buildBullet("-  5% Final Payment: ", rupees(finalPaymentVal) + " - The last day of work completion in site."));

        termsTable.addCell(termsCell);

        // Keep Payment Terms and bottom Signature row from leaving a blank signature-only page
        termsTable.setTotalWidth(document.right() - document.left());
        termsTable.calculateHeights(true);
        float termsSpaceNeeded = termsTable.getTotalHeight() + 26f;
        if (writer.getVerticalPosition(false) - document.bottom() < termsSpaceNeeded) {
            document.newPage();
        }
        document.add(termsTable);

        // ========================================================
        // 6. CUSTOMER REQUIREMENTS & NOTES
        // ========================================================
        if (quotation.getCustomerRequirements() != null && !quotation.getCustomerRequirements().isBlank()) {
            String reqStr = sanitizeForPdfPreserveNewlines(quotation.getCustomerRequirements());
            Paragraph reqHeading = new Paragraph("Customer Requirements:", pdfFont(10.5f, true, COLOR_NAVY, "Customer Requirements:"));
            reqHeading.setSpacingBefore(3f);
            document.add(reqHeading);
            Paragraph reqText = new Paragraph(reqStr, pdfFont(9.5f, false, COLOR_TEXT_DARK, reqStr));
            reqText.setSpacingAfter(4f);
            document.add(reqText);
        }

        if (quotation.getNotes() != null && !quotation.getNotes().isBlank()) {
            String notesStr = sanitizeForPdfPreserveNewlines(quotation.getNotes());
            Paragraph notesHeading = new Paragraph("Notes & Special Instructions:", pdfFont(10.5f, true, COLOR_NAVY, "Notes & Special Instructions:"));
            notesHeading.setSpacingBefore(3f);
            document.add(notesHeading);
            Paragraph notesText = new Paragraph(notesStr, pdfFont(9.5f, false, COLOR_TEXT_DARK, notesStr));
            notesText.setSpacingAfter(4f);
            document.add(notesText);
        }

        // ========================================================
        // 7. SIGNATURES BLOCK (Positioned dynamically near bottom margin)
        // ========================================================
        PdfPTable sigTable = new PdfPTable(2);
        sigTable.setWidthPercentage(100);
        sigTable.setWidths(new float[]{50f, 50f});

        Font sigFont = pdfFont(10.5f, true, COLOR_TEXT_DARK, "For Pravin KITCHENS & INTERIORS");

        // Customer Signature on the Left
        Paragraph sig1Par = new Paragraph("Customer Signature", sigFont);
        sig1Par.setAlignment(Element.ALIGN_LEFT);
        PdfPCell sig1 = new PdfPCell(sig1Par);
        sig1.setBorder(Rectangle.NO_BORDER);
        sig1.setHorizontalAlignment(Element.ALIGN_LEFT);
        sig1.setVerticalAlignment(Element.ALIGN_BOTTOM);
        sig1.setPaddingTop(4f);
        sig1.setPaddingBottom(2f);
        sig1.setPaddingLeft(6f);
        sig1.setPaddingRight(0f);

        // For Pravin KITCHENS & INTERIORS on the Right
        Paragraph sig2Par = new Paragraph("For Pravin KITCHENS & INTERIORS", sigFont);
        sig2Par.setAlignment(Element.ALIGN_RIGHT);
        PdfPCell sig2 = new PdfPCell(sig2Par);
        sig2.setBorder(Rectangle.NO_BORDER);
        sig2.setHorizontalAlignment(Element.ALIGN_RIGHT);
        sig2.setVerticalAlignment(Element.ALIGN_BOTTOM);
        sig2.setPaddingTop(4f);
        sig2.setPaddingBottom(2f);
        sig2.setPaddingLeft(0f);
        sig2.setPaddingRight(6f);

        sigTable.addCell(sig1);
        sigTable.addCell(sig2);

        // Dynamic vertical positioning:
        // Measure current vertical position after Payment Terms (and Notes/Requirements if any)
        float currentY = writer.getVerticalPosition(false);
        sigTable.setTotalWidth(document.right() - document.left());
        sigTable.calculateHeights(true);
        float sigHeight = sigTable.getTotalHeight();
        if (sigHeight <= 0) {
            sigHeight = 28f;
        }

        // Target: place the bottom of the signature table cleanly at bottom margin
        float targetBottomY = document.bottom();
        float targetTopY = targetBottomY + sigHeight;

        PdfContentByte directCb = writer.getDirectContent();

        if (currentY >= targetTopY + 4f) {
            // Fits cleanly on current page at bottom
            sigTable.writeSelectedRows(0, -1, document.left(), targetTopY, directCb);
        } else if (currentY >= targetBottomY + sigHeight - 8f) {
            // Squeeze right below current content if vertical space is tight
            sigTable.writeSelectedRows(0, -1, document.left(), currentY - 2f, directCb);
        } else {
            // Insufficient vertical space on page without clipping, move to new page
            document.newPage();
            sigTable.writeSelectedRows(0, -1, document.left(), targetTopY, writer.getDirectContent());
        }

        // Reset margins back to standard 46pt for subsequent template pages
        document.setMargins(25, 25, 46f, 20);
    }

    // ============================================================
    // TEMPLATE PAGE RENDERER WITH INVISIBLE SELECTABLE TEXT
    // ============================================================

    private void renderTemplatePage(
            PdfWriter writer,
            Document doc,
            String imagePath,
            String[] searchableKeywords,
            int pageNumber
    ) {
        PdfContentByte cb = writer.getDirectContentUnder();
        byte[] bytes = loadTemplateImage(imagePath);
        if (bytes != null) {
            try {
                Image img = Image.getInstance(bytes);
                img.setAbsolutePosition(0, 0);
                img.scaleAbsolute(PageSize.A4.getWidth(), PageSize.A4.getHeight());
                cb.addImage(img);
            } catch (Exception ignored) {}
        }

        // Add selectable / searchable text layer
        if (searchableKeywords != null && searchableKeywords.length > 0) {
            try {
                BaseFont bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, false);
                cb.beginText();
                cb.setFontAndSize(bf, 9);
                cb.setTextRenderingMode(3); // RenderMode 3 = Invisible
                float y = 780;
                for (String kw : searchableKeywords) {
                    cb.showTextAligned(Element.ALIGN_LEFT, kw, 40, y, 0);
                    y -= 16;
                }
                cb.endText();
                cb.setTextRenderingMode(0);
            } catch (Exception ignored) {}
        }

        writer.setPageEmpty(false);
    }

    private byte[] loadTemplateImage(String path) {
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is != null) {
                return is.readAllBytes();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void renderPdfTemplatePage(
            PdfWriter writer,
            Document doc,
            String pdfPath,
            String[] searchableKeywords
    ) {
        byte[] bytes;
        try (InputStream is = getClass().getResourceAsStream(pdfPath)) {
            if (is == null) {
                throw new IllegalStateException("Required PDF template resource not found: " + pdfPath);
            }
            bytes = is.readAllBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load PDF template resource: " + pdfPath, e);
        }

        try {
            PdfReader reader = new PdfReader(bytes);
            if (reader.getNumberOfPages() < 1) {
                throw new IllegalStateException("PDF template has no pages: " + pdfPath);
            }

            PdfImportedPage importedPage = writer.getImportedPage(reader, 1);
            Rectangle pageSize = doc.getPageSize();
            Rectangle importedSize = reader.getPageSizeWithRotation(1);

            float scaleX = pageSize.getWidth() / importedSize.getWidth();
            float scaleY = pageSize.getHeight() / importedSize.getHeight();
            float scale = Math.min(scaleX, scaleY);

            float offsetX = (pageSize.getWidth() - (importedSize.getWidth() * scale)) / 2f;
            float offsetY = (pageSize.getHeight() - (importedSize.getHeight() * scale)) / 2f;

            PdfContentByte cb = writer.getDirectContentUnder();
            int rotation = reader.getPageRotation(1);
            if (rotation == 90) {
                cb.addTemplate(importedPage, 0, -scale, scale, 0, offsetX, offsetY + importedSize.getHeight() * scale);
            } else if (rotation == 180) {
                cb.addTemplate(importedPage, -scale, 0, 0, -scale, offsetX + importedSize.getWidth() * scale, offsetY + importedSize.getHeight() * scale);
            } else if (rotation == 270) {
                cb.addTemplate(importedPage, 0, scale, -scale, 0, offsetX + importedSize.getWidth() * scale, offsetY);
            } else {
                cb.addTemplate(importedPage, scale, 0, 0, scale, offsetX, offsetY);
            }

            // Add selectable / searchable text layer
            if (searchableKeywords != null && searchableKeywords.length > 0) {
                try {
                    BaseFont bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, false);
                    cb.beginText();
                    cb.setFontAndSize(bf, 9);
                    cb.setTextRenderingMode(3); // RenderMode 3 = Invisible
                    float y = 780;
                    for (String kw : searchableKeywords) {
                        cb.showTextAligned(Element.ALIGN_LEFT, kw, 40, y, 0);
                        y -= 16;
                    }
                    cb.endText();
                    cb.setTextRenderingMode(0);
                } catch (Exception ignored) {}
            }

            writer.setPageEmpty(false);
        } catch (Exception e) {
            throw new RuntimeException("Failed to render PDF template page: " + pdfPath, e);
        }
    }

    // ============================================================
    // TABLE & FORMATTING HELPER METHODS
    // ============================================================

    private void addMetaRow(PdfPTable table, String label, String value) {
        String cleanLabel = sanitizeForPdf(safe(label));
        String cleanValue = sanitizeForPdf(safe(value));
        Font labelFont = pdfFont(10.2f, true, COLOR_TEXT_DARK, cleanLabel);
        Font valueFont = pdfFont(9.8f, false, COLOR_TEXT_DARK, cleanValue);

        PdfPCell lCell = new PdfPCell(new Phrase(cleanLabel, labelFont));
        lCell.setBorder(Rectangle.NO_BORDER);
        lCell.setPaddingTop(3.2f);
        lCell.setPaddingBottom(3.2f);
        lCell.setPaddingLeft(0f);
        lCell.setPaddingRight(4f);
        lCell.setHorizontalAlignment(Element.ALIGN_LEFT);
        lCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        PdfPCell vCell = new PdfPCell(new Phrase(cleanValue, valueFont));
        vCell.setBorder(Rectangle.NO_BORDER);
        vCell.setPaddingTop(3.2f);
        vCell.setPaddingBottom(3.2f);
        vCell.setPaddingLeft(4f);
        vCell.setPaddingRight(0f);
        vCell.setHorizontalAlignment(Element.ALIGN_LEFT);
        vCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        table.addCell(lCell);
        table.addCell(vCell);
    }

    private void addHeaderCell(PdfPTable table, String text, int alignment) {
        addHeaderCell(table, text, alignment, false);
    }

    private void addHeaderCell(PdfPTable table, String text, int alignment, boolean noWrap) {
        addHeaderCell(table, text, alignment, noWrap, 4.0f, 4.0f, false, false);
    }

    private void addHeaderCell(PdfPTable table, String text, int alignment, boolean noWrap, float paddingLeft, float paddingRight, boolean isFirstCol, boolean isLastCol) {
        Font headerFont = new Font(Font.HELVETICA, 8.5f, Font.BOLD, COLOR_HEADER_TEXT);
        PdfPCell cell = new PdfPCell(new Phrase(safe(text), headerFont));
        if (noWrap) {
            cell.setNoWrap(true);
        }
        cell.setBackgroundColor(COLOR_HEADER_BG);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(6.0f);
        cell.setPaddingBottom(6.0f);
        cell.setPaddingLeft(paddingLeft);
        cell.setPaddingRight(paddingRight);
        applyHorizontalCellBorders(cell, isFirstCol, isLastCol, COLOR_OUTER_BORDER, 0.85f, COLOR_OUTER_BORDER, 0.85f);
        table.addCell(cell);
    }

    private void addSummaryBodyCell(
            PdfPTable table,
            String text,
            int alignment,
            boolean noWrap,
            float fontSize,
            boolean isBold,
            Color textColor,
            boolean isFirstCol,
            boolean isLastCol) {
        addSummaryBodyCell(table, text, alignment, noWrap, fontSize, isBold, textColor, isFirstCol, isLastCol, COLOR_ROW_BORDER, 0.65f);
    }

    private void addSummaryBodyCell(
            PdfPTable table,
            String text,
            int alignment,
            boolean noWrap,
            float fontSize,
            boolean isBold,
            Color textColor,
            boolean isFirstCol,
            boolean isLastCol,
            Color bottomColor,
            float bottomWidth) {
        Font bodyFont = isBold
                ? new Font(Font.HELVETICA, fontSize, Font.BOLD, textColor)
                : new Font(Font.HELVETICA, fontSize, Font.NORMAL, textColor);
        PdfPCell cell = new PdfPCell(new Phrase(safe(text), bodyFont));
        if (noWrap) {
            cell.setNoWrap(true);
        }
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        cell.setPaddingTop(5.0f);
        cell.setPaddingBottom(5.0f);
        cell.setPaddingLeft(4.5f);
        cell.setPaddingRight(4.5f);
        cell.setBackgroundColor(Color.WHITE);
        applyHorizontalCellBorders(
                cell,
                isFirstCol,
                isLastCol,
                Color.WHITE,
                0f,
                bottomColor,
                bottomWidth);
        table.addCell(cell);
    }

    private void addSummaryRupeeCell(
            PdfPTable table,
            String text,
            Font font,
            boolean isFirstCol,
            boolean isLastCol,
            Color bottomColor,
            float bottomWidth) {
        PdfPCell cell = new PdfPCell(new Phrase(safe(text), font));
        cell.setNoWrap(true);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        cell.setPaddingTop(5.0f);
        cell.setPaddingBottom(5.0f);
        cell.setPaddingLeft(4.5f);
        cell.setPaddingRight(4.5f);
        cell.setBackgroundColor(Color.WHITE);
        applyHorizontalCellBorders(cell, isFirstCol, isLastCol, Color.WHITE, 0f, bottomColor, bottomWidth);
        table.addCell(cell);
    }

    private void addSummaryOfferPriceCell(
            PdfPTable table,
            String offerText,
            String discountLabel,
            boolean isFirstCol,
            boolean isLastCol,
            Color bottomColor,
            float bottomWidth) {
        PdfPCell cell = new PdfPCell();
        cell.setUseAscender(true);
        cell.setUseDescender(true);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        cell.setPaddingTop(5.0f);
        cell.setPaddingBottom(5.0f);
        cell.setPaddingLeft(4.5f);
        cell.setPaddingRight(4.5f);
        cell.setBackgroundColor(Color.WHITE);
        applyHorizontalCellBorders(cell, isFirstCol, isLastCol, Color.WHITE, 0f, bottomColor, bottomWidth);

        Paragraph pricePar = new Paragraph(safe(offerText), rupeeOfferFont);
        pricePar.setLeading(11.0f);
        pricePar.setAlignment(Element.ALIGN_LEFT);
        cell.addElement(pricePar);

        String badgeText = (discountLabel == null || discountLabel.isBlank()) ? "None" : discountLabel.trim();
        PdfPTable badgeTable = new PdfPTable(5);
        try {
            badgeTable.setTotalWidth(new float[]{17.0f, 2.0f, 21.5f, 2.0f, 22.5f});
        } catch (Exception ignored) {
            badgeTable.setTotalWidth(65f);
        }
        badgeTable.setLockedWidth(true);
        badgeTable.setHorizontalAlignment(Element.ALIGN_LEFT);
        badgeTable.setSpacingBefore(3.0f);
        badgeTable.setSpacingAfter(0f);

        addDiscountChipCell(badgeTable, "-5%", "-5%".equals(badgeText));
        addDiscountChipSpacer(badgeTable);
        addDiscountChipCell(badgeTable, "-10%", "-10%".equals(badgeText));
        addDiscountChipSpacer(badgeTable);
        addDiscountChipCell(badgeTable, "None", "None".equals(badgeText));

        cell.addElement(badgeTable);
        table.addCell(cell);
    }

    private void addDiscountChipCell(PdfPTable badgeTable, String label, boolean selected) {
        Font chipFont = new Font(
                Font.HELVETICA,
                6.0f,
                Font.BOLD,
                selected ? Color.WHITE : COLOR_SLATE_DARK);
        PdfPCell chip = new PdfPCell(new Phrase(label, chipFont));
        chip.setNoWrap(true);
        chip.setBorder(Rectangle.NO_BORDER);
        chip.setFixedHeight(11.0f);
        chip.setUseAscender(true);
        chip.setUseDescender(true);
        chip.setHorizontalAlignment(Element.ALIGN_CENTER);
        chip.setVerticalAlignment(Element.ALIGN_MIDDLE);
        chip.setPaddingTop(0.5f);
        chip.setPaddingBottom(0.5f);
        chip.setPaddingLeft(1.0f);
        chip.setPaddingRight(1.0f);

        final Color fillColor = selected ? COLOR_GOLD_ACCENT : new Color(248, 250, 252);
        final Color strokeColor = selected ? new Color(146, 95, 28) : new Color(203, 213, 225);
        final float strokeWidth = selected ? 0.7f : 0.55f;
        chip.setCellEvent(new PdfPCellEvent() {
            @Override
            public void cellLayout(PdfPCell c, Rectangle position, PdfContentByte[] canvases) {
                PdfContentByte canvas = canvases[PdfPTable.BACKGROUNDCANVAS];
                canvas.saveState();
                float x = position.getLeft() + 0.35f;
                float y = position.getBottom() + 0.35f;
                float w = Math.max(1.0f, position.getWidth() - 0.7f);
                float h = Math.max(1.0f, position.getHeight() - 0.7f);
                float radius = Math.min(3.5f, h / 2.2f);
                canvas.setColorFill(fillColor);
                canvas.setColorStroke(strokeColor);
                canvas.setLineWidth(strokeWidth);
                canvas.roundRectangle(x, y, w, h, radius);
                canvas.fillStroke();
                canvas.restoreState();
            }
        });
        badgeTable.addCell(chip);
    }

    private void addDiscountChipSpacer(PdfPTable badgeTable) {
        PdfPCell spacer = new PdfPCell(new Phrase(""));
        spacer.setBorder(Rectangle.NO_BORDER);
        spacer.setBackgroundColor(Color.WHITE);
        spacer.setPadding(0f);
        badgeTable.addCell(spacer);
    }

    private static String resolveOfferDiscountLabel(BigDecimal originalAmount, BigDecimal offerPrice) {
        if (originalAmount == null || originalAmount.compareTo(BigDecimal.ZERO) <= 0
                || offerPrice == null || offerPrice.compareTo(BigDecimal.ZERO) <= 0
                || offerPrice.compareTo(originalAmount) >= 0) {
            return "None";
        }
        BigDecimal ratio = offerPrice.divide(originalAmount, 6, RoundingMode.HALF_UP);
        long pct = Math.round((1.0d - ratio.doubleValue()) * 100.0d);
        if (pct == 5L) {
            return "-5%";
        } else if (pct == 10L) {
            return "-10%";
        } else if (pct > 0L) {
            return "-" + pct + "%";
        }
        return "None";
    }

    private void applyHorizontalCellBorders(
            PdfPCell cell,
            boolean isFirstCol,
            boolean isLastCol,
            Color topColor,
            float topWidth,
            Color bottomColor,
            float bottomWidth) {
        cell.setBorderWidthLeft(isFirstCol ? 0.85f : 0.55f);
        cell.setBorderColorLeft(isFirstCol ? COLOR_OUTER_BORDER : COLOR_ROW_BORDER);
        cell.setBorderWidthRight(isLastCol ? 0.85f : 0f);
        cell.setBorderColorRight(COLOR_OUTER_BORDER);
        cell.setBorderWidthTop(topWidth);
        cell.setBorderColorTop(topColor);
        cell.setBorderWidthBottom(bottomWidth);
        cell.setBorderColorBottom(bottomColor);
    }

    private void addBodyCell(PdfPTable table, String text, int alignment, boolean isAltRow) {
        addBodyCell(table, text, alignment, isAltRow, false, 1, false);
    }

    private void addBodyCell(PdfPTable table, String text, int alignment, boolean isAltRow, boolean noWrap) {
        addBodyCell(table, text, alignment, isAltRow, noWrap, 1, false);
    }

    private void addBodyCell(PdfPTable table, String text, int alignment, boolean isAltRow, boolean noWrap, int rowspan) {
        addBodyCell(table, text, alignment, isAltRow, noWrap, rowspan, false);
    }

    private void addBodyCell(PdfPTable table, String text, int alignment, boolean isAltRow, boolean noWrap, int rowspan, boolean isBold) {
        addBodyCell(table, text, alignment, isAltRow, noWrap, rowspan, isBold, 9.0f);
    }

    private void addBodyCell(PdfPTable table, String text, int alignment, boolean isAltRow, boolean noWrap, int rowspan, boolean isBold, float fontSize) {
        Font bodyFont = isBold
                ? new Font(Font.HELVETICA, fontSize, Font.BOLD, COLOR_TEXT_DARK)
                : new Font(Font.HELVETICA, fontSize, Font.NORMAL, COLOR_TEXT_DARK);
        PdfPCell cell = new PdfPCell(new Phrase(safe(text), bodyFont));
        if (noWrap) {
            cell.setNoWrap(true);
        }
        if (rowspan > 1) {
            cell.setRowspan(rowspan);
        }
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(3.5f);
        cell.setPaddingBottom(3.5f);
        cell.setPaddingLeft(3.5f);
        cell.setPaddingRight(3.5f);
        cell.setBorderColor(COLOR_BORDER);
        cell.setBorderWidth(0.5f);
        cell.setBackgroundColor(Color.WHITE);
        table.addCell(cell);
    }

    private void addMaterialCell(PdfPTable table, String materialName, String specification, boolean isAltRow) {
        addMaterialCell(table, materialName, specification, null, isAltRow, COLOR_ROW_BORDER, 0.65f);
    }

    private void addMaterialCell(
            PdfPTable table,
            String materialName,
            String specification,
            String imageUrl,
            boolean isAltRow,
            Color bottomColor,
            float bottomWidth) {
        Font mainFont = new Font(Font.HELVETICA, 9.0f, Font.BOLD, COLOR_SLATE_DARK);
        Font specFont = new Font(Font.HELVETICA, 8.8f, Font.NORMAL, COLOR_SLATE_DARK);

        PdfPCell cell = new PdfPCell();
        cell.setUseAscender(true);
        cell.setUseDescender(true);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        cell.setPaddingTop(5.0f);
        cell.setPaddingBottom(5.0f);
        cell.setPaddingLeft(4.5f);
        cell.setPaddingRight(4.5f);
        cell.setBackgroundColor(Color.WHITE);
        applyHorizontalCellBorders(cell, false, false, Color.WHITE, 0f, bottomColor, bottomWidth);

        Image itemImage = loadItemImage(imageUrl);
        boolean hasImage = (itemImage != null);
        String safeName = sanitizeForPdf(safe(materialName));
        boolean isPhotoPlaceholder = safeName.equalsIgnoreCase("PHOTO")
                || safeName.equalsIgnoreCase("PHOTO - PHOTO")
                || safeName.toUpperCase().matches("^PHOTO([\\s\\-_/]*[\\[\\(]?(FILE|FILES)[\\]\\)]?)?$");

        // If an actual image is available and the material name is "PHOTO", remove the PHOTO text
        boolean showName = !safeName.isBlank() && !safeName.equals("-") && !(hasImage && isPhotoPlaceholder);

        Paragraph namePar = null;
        if (showName) {
            namePar = new Paragraph(safeName.toUpperCase(), mainFont);
            namePar.setLeading(11.5f);
            namePar.setAlignment(Element.ALIGN_LEFT);
        }

        String cleanSpec = sanitizeForPdfPreserveNewlines(safe(specification));
        boolean hasSpec = (!cleanSpec.isBlank() && !cleanSpec.equals("-"));
        Paragraph specPar = null;
        if (hasSpec) {
            specPar = new Paragraph(formatSpecificationForPdf(safe(specification)), specFont);
            specPar.setLeading(12.0f);
            specPar.setAlignment(Element.ALIGN_LEFT);
        }

        if (namePar != null) {
            if (hasSpec || hasImage) {
                namePar.setSpacingAfter(2.0f);
            }
            cell.addElement(namePar);
        }

        if (specPar != null) {
            if (hasImage) {
                specPar.setSpacingAfter(3.5f);
            }
            cell.addElement(specPar);
        }

        if (hasImage) {
            itemImage.setAlignment(Image.ALIGN_LEFT);
            itemImage.scaleToFit(65f, 48f);
            cell.addElement(itemImage);
        } else if (namePar == null && specPar == null) {
            // Fallback if no name, no spec, and no image
            String fallbackText = safeName.isBlank() ? "-" : safeName.toUpperCase();
            Paragraph fallback = new Paragraph(fallbackText, pdfFont(9.8f, false, Color.BLACK, fallbackText));
            fallback.setLeading(12.5f);
            fallback.setAlignment(Element.ALIGN_LEFT);
            cell.addElement(fallback);
        }

        table.addCell(cell);
    }

    /**
     * Loads an image from an uploaded quotation item or material image reference.
     * Supports relative paths (/uploads/...), project-relative paths (uploads/...),
     * absolute file paths, web URLs, classpath resources, and Base64 data URIs.
     * If the image cannot be loaded or is missing, returns null safely without breaking PDF generation.
     */
    private Image loadItemImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        String cleanUrl = imageUrl.trim();

        // 1. Base64 data URI
        if (cleanUrl.startsWith("data:image/") && cleanUrl.contains(";base64,")) {
            try {
                String base64Data = cleanUrl.substring(cleanUrl.indexOf(";base64,") + 8);
                byte[] bytes = Base64.getDecoder().decode(base64Data);
                return Image.getInstance(bytes);
            } catch (Exception ignored) {}
        }

        // 2. Local file system lookup
        try {
            String rel = (cleanUrl.startsWith("/") || cleanUrl.startsWith("\\")) ? cleanUrl.substring(1) : cleanUrl;
            Path path = Paths.get(rel);
            if (!Files.isRegularFile(path)) {
                path = Paths.get("uploads").resolve(rel.replaceFirst("^uploads[/\\\\]", ""));
            }
            if (!Files.isRegularFile(path)) {
                path = Paths.get(cleanUrl);
            }
            if (!Files.isRegularFile(path)) {
                path = Paths.get(System.getProperty("user.dir", ".")).resolve(rel);
            }
            if (!Files.isRegularFile(path)) {
                path = Paths.get(System.getProperty("user.dir", ".")).resolve("uploads").resolve(rel.replaceFirst("^uploads[/\\\\]", ""));
            }

            if (Files.isRegularFile(path)) {
                byte[] bytes = Files.readAllBytes(path);
                try {
                    return Image.getInstance(bytes);
                } catch (Exception e) {
                    // Fallback to ImageIO decoding if format is not recognized natively by OpenPDF
                    try {
                        BufferedImage bimg = ImageIO.read(new ByteArrayInputStream(bytes));
                        if (bimg != null) {
                            ByteArrayOutputStream baos = new ByteArrayOutputStream();
                            ImageIO.write(bimg, "png", baos);
                            return Image.getInstance(baos.toByteArray());
                        }
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}

        // 3. Web URL
        if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            try {
                return Image.getInstance(URI.create(cleanUrl).toURL());
            } catch (Exception ignored) {}
        }

        // 4. Classpath resource
        try {
            String cpPath = cleanUrl.startsWith("/") ? cleanUrl : "/" + cleanUrl;
            InputStream is = getClass().getResourceAsStream(cpPath);
            if (is != null) {
                byte[] bytes = is.readAllBytes();
                return Image.getInstance(bytes);
            }
        } catch (Exception ignored) {}

        return null;
    }

    /**
     * Formats specification text for PDF display in Title Case.
     * Capitalizes the first letter of each word and converts remaining letters to lowercase,
     * while preserving numbers, measurements (e.g. 16mm), special characters, punctuation, and line breaks.
     *
     * Examples:
     * - "MARINE PLY 710 GRADE" -> "Marine Ply 710 Grade"
     * - "16MM THICKNESS" -> "16mm Thickness"
     * - "BRAND: FINE PLY/SABURI" -> "Brand: Fine Ply/Saburi"
     * - "INNER FINISH: FABRIC/OFF WHITE" -> "Inner Finish: Fabric/Off White"
     */
    public static String formatSpecificationForPdf(String specification) {
        if (specification == null || specification.isBlank()) {
            return specification;
        }

        Matcher matcher = SPEC_TITLE_CASE_PATTERN.matcher(specification);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                // Digits followed by unit/letters (e.g. "16MM" -> "16mm", "2ND" -> "2nd")
                String digits = matcher.group(1);
                String unit = matcher.group(2).toLowerCase(Locale.ROOT);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(digits + unit));
            } else if (matcher.group(3) != null) {
                // Word starting with letter: first letter capitalized, remaining lowercase
                String firstChar = matcher.group(3).toUpperCase(Locale.ROOT);
                String rest = matcher.group(4) != null ? matcher.group(4).toLowerCase(Locale.ROOT) : "";
                matcher.appendReplacement(sb, Matcher.quoteReplacement(firstChar + rest));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private void addRupeeCell(PdfPTable table, String text, boolean bold, boolean isGold, boolean isAltRow) {
        addRupeeCell(table, text, bold, isGold, isAltRow, 2.0f, 4.0f);
    }

    private void addRupeeCell(PdfPTable table, String text, boolean bold, boolean isGold, boolean isAltRow, float paddingLeft, float paddingRight) {
        addRupeeCell(table, text, bold, isGold, isAltRow, paddingLeft, paddingRight, false);
    }

    private void addRupeeCell(PdfPTable table, String text, boolean bold, boolean isGold, boolean isAltRow, float paddingLeft, float paddingRight, boolean isOfferAccent) {
        Font font;
        if (isGold) {
            font = rupeeGoldBoldFont;
        } else if (isOfferAccent) {
            font = rupeeOfferFont;
        } else if (bold) {
            font = rupeeBoldFont;
        } else {
            font = rupeeRegularFont;
        }

        PdfPCell cell = new PdfPCell(new Phrase(safe(text), font));
        cell.setNoWrap(true);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(4.0f);
        cell.setPaddingBottom(4.0f);
        cell.setPaddingLeft(paddingLeft);
        cell.setPaddingRight(paddingRight);
        cell.setBorderColor(COLOR_BORDER);
        cell.setBorderWidth(0.5f);
        cell.setBackgroundColor(Color.WHITE);
        table.addCell(cell);
    }

    private void addFillerRow(PdfPTable table, boolean isAltRow) {
        int colCount = table.getNumberOfColumns();
        for (int i = 0; i < colCount; i++) {
            PdfPCell cell = new PdfPCell(new Phrase(" ", rupeeFont));
            cell.setNoWrap(true);
            cell.setBorderColor(COLOR_BORDER);
            cell.setBorderWidth(0.5f);
            cell.setPadding(4.0f);
            cell.setBackgroundColor(Color.WHITE);
            table.addCell(cell);
        }
    }

    private PdfPTable createSectionTable(int numColumns, float[] columnWidths) {
        try {
            PdfPTable table = new PdfPTable(numColumns);
            table.setWidthPercentage(100);
            table.setWidths(columnWidths);
            table.setHeaderRows(0);
            table.setSpacingBefore(0f);
            table.setSpacingAfter(0f);
            return table;
        } catch (Exception e) {
            throw new RuntimeException("Error creating table: " + e.getMessage(), e);
        }
    }

    private void addTableHeaders(PdfPTable table, boolean showSize, boolean showSqft) {
        addHeaderCell(table, "#", Element.ALIGN_CENTER, true, 3.5f, 3.5f, true, false);
        addHeaderCell(table, "ROOM", Element.ALIGN_LEFT, false, 4.5f, 4.5f, false, false);
        addHeaderCell(table, "MATERIAL", Element.ALIGN_LEFT, false, 4.5f, 4.5f, false, false);
        if (showSize) {
            addHeaderCell(table, "SIZE", Element.ALIGN_LEFT, false, 4.5f, 4.5f, false, false);
        }
        if (showSqft) {
            addHeaderCell(table, "SQ.FT", Element.ALIGN_CENTER, true, 3.5f, 3.5f, false, false);
        }
        addHeaderCell(table, "AMOUNT", Element.ALIGN_LEFT, true, 4.5f, 4.5f, false, false);
        addHeaderCell(table, "OFFER PRICE", Element.ALIGN_LEFT, true, 4.5f, 4.5f, false, true);
    }

    private void addFloorHeadingRow(PdfPTable table, String floorName) {
        Font floorFont;
        try {
            BaseFont arialBold = BaseFont.createFont("C:/Windows/Fonts/arialbd.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            floorFont = new Font(arialBold, 9.8f, Font.NORMAL, COLOR_GOLD_ACCENT);
        } catch (Exception e) {
            floorFont = new Font(Font.HELVETICA, 9.8f, Font.BOLD, COLOR_GOLD_ACCENT);
        }
        String displayFloor = (floorName == null || floorName.isBlank()) ? "GROUND FLOOR" : floorName.trim().toUpperCase(Locale.ROOT);
        PdfPCell cell = new PdfPCell(new Phrase(displayFloor, floorFont));
        cell.setColspan(table.getNumberOfColumns());
        cell.setBackgroundColor(COLOR_FLOOR_BG);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(5.0f);
        cell.setPaddingBottom(5.0f);
        applyHorizontalCellBorders(cell, true, true, COLOR_FLOOR_BORDER, 0.75f, COLOR_FLOOR_BORDER, 0.75f);
        table.addCell(cell);
    }

    private void addCategoryHeadingRow(PdfPTable table, String emoji, String categoryName) {
        addCategoryHeadingRow(table, emoji, categoryName, false);
    }

    private void addCategoryHeadingRow(PdfPTable table, String emoji, String categoryName, boolean drawTopBorder) {
        Font catFont;
        try {
            BaseFont arialBold = BaseFont.createFont("C:/Windows/Fonts/arialbd.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            catFont = new Font(arialBold, 9.2f, Font.NORMAL, COLOR_GOLD_ACCENT);
        } catch (Exception e) {
            catFont = new Font(Font.HELVETICA, 9.2f, Font.BOLD, COLOR_GOLD_ACCENT);
        }
        String displayCat = (categoryName == null || categoryName.isBlank()) ? "GENERAL" : categoryName.trim().toUpperCase(Locale.ROOT);
        Phrase catPhrase = new Phrase();
        if (emoji != null && !emoji.isBlank() && categoryEmojiFont != null) {
            String cleanEmoji = emoji.trim().replace("\uFE0F", "");
            if (!cleanEmoji.isBlank()) {
                catPhrase.add(new Chunk(cleanEmoji + " ", categoryEmojiFont));
            }
        }
        catPhrase.add(new Chunk(displayCat, catFont));
        PdfPCell cell = new PdfPCell(catPhrase);
        cell.setColspan(table.getNumberOfColumns());
        cell.setBackgroundColor(COLOR_CAT_BG);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(4.5f);
        cell.setPaddingBottom(4.5f);
        cell.setPaddingLeft(8.0f);
        applyHorizontalCellBorders(
                cell,
                true,
                true,
                drawTopBorder ? COLOR_OUTER_BORDER : COLOR_CAT_BG,
                drawTopBorder ? 0.85f : 0f,
                COLOR_ROW_BORDER,
                0.7f);
        table.addCell(cell);
    }

    private void addWorkTypeHeadingRow(PdfPTable table, String workTypeText, boolean showSize, boolean showSqft) {
        addWorkTypeCell(table, "", true, false);
        addWorkTypeCell(table, workTypeText, false, false);
        addWorkTypeCell(table, "", false, false);
        if (showSize) {
            addWorkTypeCell(table, "", false, false);
        }
        if (showSqft) {
            addWorkTypeCell(table, "", false, false);
        }
        addWorkTypeCell(table, "", false, false);
        addWorkTypeCell(table, "", false, true);
    }

    private void addWorkTypeCell(PdfPTable table, String text, boolean isFirstCol, boolean isLastCol) {
        Font workTypeFont = new Font(Font.HELVETICA, 8.8f, Font.BOLD, COLOR_SLATE_DARK);
        PdfPCell cell = new PdfPCell(new Phrase(safe(text), workTypeFont));
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPaddingTop(4.5f);
        cell.setPaddingBottom(3.5f);
        cell.setPaddingLeft(4.5f);
        cell.setPaddingRight(4.5f);
        cell.setBackgroundColor(Color.WHITE);
        applyHorizontalCellBorders(cell, isFirstCol, isLastCol, Color.WHITE, 0f, COLOR_WORKTYPE_BORDER, 0.85f);
        table.addCell(cell);
    }

    private void addQuoteGrandTotalRow(PdfPTable table, BigDecimal totalOriginal, BigDecimal totalOffer) {
        Font labelFont = new Font(Font.HELVETICA, 9.6f, Font.BOLD, COLOR_GRAND_LABEL);
        int labelColspan = Math.max(1, table.getNumberOfColumns() - 2);

        PdfPCell labelCell = new PdfPCell(new Phrase("GRAND TOTAL", labelFont));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(6.0f);
        labelCell.setPaddingBottom(6.0f);
        labelCell.setPaddingRight(10f);
        labelCell.setBackgroundColor(COLOR_FLOOR_BG);
        applyHorizontalCellBorders(labelCell, true, false, COLOR_GOLD_ACCENT, 1.4f, COLOR_GOLD_ACCENT, 1.8f);
        table.addCell(labelCell);

        PdfPCell amtCell = new PdfPCell(new Phrase(rupees(totalOriginal), rupeeBoldFont));
        amtCell.setNoWrap(true);
        amtCell.setHorizontalAlignment(Element.ALIGN_LEFT);
        amtCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        amtCell.setPaddingTop(6.0f);
        amtCell.setPaddingBottom(6.0f);
        amtCell.setPaddingLeft(4.5f);
        amtCell.setPaddingRight(4.5f);
        amtCell.setBackgroundColor(COLOR_FLOOR_BG);
        applyHorizontalCellBorders(amtCell, false, false, COLOR_GOLD_ACCENT, 1.4f, COLOR_GOLD_ACCENT, 1.8f);
        table.addCell(amtCell);

        PdfPCell offerCell = new PdfPCell(new Phrase(rupees(totalOffer), rupeeOfferFont));
        offerCell.setNoWrap(true);
        offerCell.setHorizontalAlignment(Element.ALIGN_LEFT);
        offerCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        offerCell.setPaddingTop(6.0f);
        offerCell.setPaddingBottom(6.0f);
        offerCell.setPaddingLeft(4.5f);
        offerCell.setPaddingRight(4.5f);
        offerCell.setBackgroundColor(COLOR_FLOOR_BG);
        applyHorizontalCellBorders(offerCell, false, true, COLOR_GOLD_ACCENT, 1.4f, COLOR_GOLD_ACCENT, 1.8f);
        table.addCell(offerCell);
    }

    private static class PdfRoomGroup {
        final String floorName;
        final String roomName;
        final java.util.Map<String, List<PdfItemData>> categories = new java.util.LinkedHashMap<>();
        final java.util.Map<String, String> categoryEmojis = new java.util.HashMap<>();
        BigDecimal roomOriginalTotal = BigDecimal.ZERO;
        BigDecimal roomOfferTotal = BigDecimal.ZERO;

        PdfRoomGroup(String floorName, String roomName) {
            this.floorName = floorName;
            this.roomName = roomName;
        }

        void setCategoryEmoji(String categoryName, String emoji) {
            if (categoryName == null || categoryName.isBlank() || emoji == null || emoji.isBlank()) {
                return;
            }
            categoryEmojis.putIfAbsent(categoryName.trim(), emoji.trim());
        }

        void addItem(String categoryName, PdfItemData item) {
            String key = (categoryName == null || categoryName.isBlank()) ? "GENERAL" : categoryName.trim();
            categories.computeIfAbsent(key, k -> new ArrayList<>()).add(item);
            roomOriginalTotal = roomOriginalTotal.add(item.price);
            roomOfferTotal = roomOfferTotal.add(item.offerPrice);
        }

        void orderCategoriesWithAccessoriesLast() {
            if (categories.size() <= 1) {
                return;
            }
            java.util.Map<String, List<PdfItemData>> regular = new java.util.LinkedHashMap<>();
            java.util.Map<String, List<PdfItemData>> accessories = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<String, List<PdfItemData>> entry : categories.entrySet()) {
                if (WorkCategoryService.isAccessoriesCategoryName(entry.getKey())) {
                    accessories.put(entry.getKey(), entry.getValue());
                } else {
                    regular.put(entry.getKey(), entry.getValue());
                }
            }
            if (!accessories.isEmpty()) {
                categories.clear();
                categories.putAll(regular);
                categories.putAll(accessories);
            }
        }

        boolean isAccessoriesOnly() {
            if (categories.isEmpty()) {
                return false;
            }
            for (String catKey : categories.keySet()) {
                if (!WorkCategoryService.isAccessoriesCategoryName(catKey)) {
                    return false;
                }
            }
            return true;
        }
    }

    private static List<PdfRoomGroup> sortRoomGroupsWithAccessoriesLast(List<PdfRoomGroup> groups) {
        if (groups == null || groups.size() <= 1) {
            return groups;
        }
        List<PdfRoomGroup> regular = new ArrayList<>(groups.size());
        List<PdfRoomGroup> accessoriesOnly = new ArrayList<>();
        for (PdfRoomGroup rg : groups) {
            if (rg.isAccessoriesOnly()) {
                accessoriesOnly.add(rg);
            } else {
                regular.add(rg);
            }
        }
        if (accessoriesOnly.isEmpty()) {
            return groups;
        }
        regular.addAll(accessoriesOnly);
        return regular;
    }

    private void addDualAmountRow(
            PdfPTable table,
            String label,
            BigDecimal originalTotal,
            BigDecimal offerTotal,
            Color bgColor,
            Color labelColor,
            Font leftAmountFont,
            Font rightAmountFont) {
        Font labelFont = new Font(Font.HELVETICA, 10.0f, Font.BOLD, labelColor);

        int labelColspan = Math.max(1, table.getNumberOfColumns() - 2);
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(4.0f);
        labelCell.setPaddingBottom(4.0f);
        labelCell.setPaddingRight(8f);
        labelCell.setBorderColor(COLOR_BORDER);
        labelCell.setBorderWidth(0.5f);
        labelCell.setBackgroundColor(bgColor);
        table.addCell(labelCell);

        PdfPCell priceCell = new PdfPCell(new Phrase(rupees(originalTotal), leftAmountFont));
        priceCell.setNoWrap(true);
        priceCell.setColspan(1);
        priceCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        priceCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        priceCell.setPaddingTop(4.0f);
        priceCell.setPaddingBottom(4.0f);
        priceCell.setPaddingLeft(2.0f);
        priceCell.setPaddingRight(6.0f);
        priceCell.setBorderColor(COLOR_BORDER);
        priceCell.setBorderWidth(0.5f);
        priceCell.setBackgroundColor(bgColor);
        table.addCell(priceCell);

        PdfPCell offerCell = new PdfPCell(new Phrase(rupees(offerTotal), rightAmountFont));
        offerCell.setNoWrap(true);
        offerCell.setColspan(1);
        offerCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        offerCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        offerCell.setPaddingTop(4.0f);
        offerCell.setPaddingBottom(4.0f);
        offerCell.setPaddingLeft(4.0f);
        offerCell.setPaddingRight(6.0f);
        offerCell.setBorderColor(COLOR_BORDER);
        offerCell.setBorderWidth(0.5f);
        offerCell.setBackgroundColor(bgColor);
        table.addCell(offerCell);
    }

    public static String formatSectionHeading(String text) {
        String clean = sanitizeForPdf(text);
        if (clean.isBlank()) {
            return "-";
        }
        String[] words = clean.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (!w.isEmpty()) {
                if (sb.length() > 0) sb.append(" ");
                boolean wordAllCaps = w.length() > 1
                        && w.equals(w.toUpperCase(Locale.ROOT))
                        && !w.equals(w.toLowerCase(Locale.ROOT));
                if (wordAllCaps) {
                    sb.append(Character.toUpperCase(w.charAt(0)));
                    sb.append(w.substring(1).toLowerCase(Locale.ROOT));
                } else {
                    sb.append(w);
                }
            }
        }
        return sb.length() > 0 ? sb.toString() : "-";
    }

    public static String sanitizeForPdf(String text) {
        if (text == null) {
            return "";
        }
        String stripped = stripUnsupportedSymbols(text);
        return stripped.replaceAll("[ \\t\\r\\n]+", " ").trim();
    }

    private static String sanitizeForPdfPreserveNewlines(String text) {
        if (text == null) {
            return "";
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append("\n");
            sb.append(stripUnsupportedSymbols(lines[i]).replaceAll("[ \\t]+", " ").trim());
        }
        return sb.toString().trim();
    }

    private static String stripUnsupportedSymbols(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); ) {
            int cp = input.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0xFE0E || cp == 0xFE0F || cp == 0x200D) {
                continue;
            }
            if (cp >= 0x1F000
                    || (cp >= 0x2600 && cp <= 0x27BF)
                    || (cp >= 0x2B00 && cp <= 0x2BFF)
                    || (cp >= 0x2300 && cp <= 0x23FF)) {
                continue;
            }
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    private static class PdfItemData {
        final String workType;
        final String materialText;
        final String specification;
        final String imageUrl;
        final String sizeStr;
        final String sqftStr;
        final String unitStr;
        final BigDecimal price;
        final BigDecimal offerPrice;
        final String discountLabel;

        PdfItemData(String workType, String materialText, String specification, String imageUrl,
                    String sizeStr, String sqftStr, String unitStr, BigDecimal price, BigDecimal offerPrice) {
            this.workType = workType;
            this.materialText = materialText;
            this.specification = specification;
            this.imageUrl = imageUrl;
            this.sizeStr = sizeStr;
            this.sqftStr = sqftStr;
            this.unitStr = unitStr;
            this.price = price != null ? price : BigDecimal.ZERO;
            this.offerPrice = offerPrice != null ? offerPrice : this.price;
            this.discountLabel = resolveOfferDiscountLabel(this.price, this.offerPrice);
        }
    }

    private void addTotalRow(PdfPTable table, BigDecimal priceTotal, BigDecimal offerPriceTotal) {
        Font labelFont = pdfFont(9.5f, true, COLOR_TEXT_DARK, "Total");

        int labelColspan = Math.max(1, table.getNumberOfColumns() - 2);
        PdfPCell labelCell = new PdfPCell(new Phrase("Total", labelFont));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(4.5f);
        labelCell.setPaddingBottom(4.5f);
        labelCell.setPaddingRight(6f);
        labelCell.setBorderColor(COLOR_BORDER);
        labelCell.setBorderWidth(0.5f);
        labelCell.setBackgroundColor(COLOR_LIGHT_BG);
        table.addCell(labelCell);

        // Price Total under PRICE column (colspan 1)
        PdfPCell priceCell = new PdfPCell(new Phrase(rupees(priceTotal), rupeeBoldFont));
        priceCell.setNoWrap(true);
        priceCell.setColspan(1);
        priceCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        priceCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        priceCell.setPaddingTop(4.5f);
        priceCell.setPaddingBottom(4.5f);
        priceCell.setPaddingLeft(2.0f);
        priceCell.setPaddingRight(6.0f);
        priceCell.setBorderColor(COLOR_BORDER);
        priceCell.setBorderWidth(0.5f);
        priceCell.setBackgroundColor(COLOR_LIGHT_BG);
        table.addCell(priceCell);

        // Offer Price Total under OFFER PRICE column (colspan 1)
        PdfPCell offerCell = new PdfPCell(new Phrase(rupees(offerPriceTotal), rupeeBoldFont));
        offerCell.setNoWrap(true);
        offerCell.setColspan(1);
        offerCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        offerCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        offerCell.setPaddingTop(4.5f);
        offerCell.setPaddingBottom(4.5f);
        offerCell.setPaddingLeft(4.0f);
        offerCell.setPaddingRight(4.0f);
        offerCell.setBorderColor(COLOR_BORDER);
        offerCell.setBorderWidth(0.5f);
        offerCell.setBackgroundColor(COLOR_LIGHT_BG);
        table.addCell(offerCell);
    }

    private void addSummaryRow(PdfPTable table, String label, String amountText, boolean isBold) {
        String cleanLabel = sanitizeForPdf(safe(label));
        Font labelFont = pdfFont(9.5f, isBold, COLOR_TEXT_DARK, cleanLabel);
        Font valFont = isBold ? rupeeBoldFont : rupeeFont;

        int labelColspan = Math.max(1, table.getNumberOfColumns() - 2);
        PdfPCell labelCell = new PdfPCell(new Phrase(cleanLabel, labelFont));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(4.5f);
        labelCell.setPaddingBottom(4.5f);
        labelCell.setPaddingRight(6f);
        labelCell.setBorderColor(COLOR_BORDER);
        labelCell.setBorderWidth(0.65f);
        labelCell.setBackgroundColor(COLOR_LIGHT_BG);
        table.addCell(labelCell);

        PdfPCell valCell = new PdfPCell(new Phrase(amountText, valFont));
        valCell.setNoWrap(true);
        valCell.setColspan(2);
        valCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        valCell.setPaddingTop(4.5f);
        valCell.setPaddingBottom(4.5f);
        valCell.setPaddingLeft(2.0f);
        valCell.setPaddingRight(4.0f);
        valCell.setBorderColor(COLOR_BORDER);
        valCell.setBorderWidth(0.65f);
        valCell.setBackgroundColor(COLOR_LIGHT_BG);
        table.addCell(valCell);
    }

    private void addGrandTotalRow(PdfPTable table, String label, BigDecimal grandTotal) {
        String cleanLabel = sanitizeForPdf(safe(label));
        Font labelFont = pdfFont(10.5f, true, COLOR_HEADER_TEXT, cleanLabel);

        int labelColspan = Math.max(1, table.getNumberOfColumns() - 2);
        PdfPCell labelCell = new PdfPCell(new Phrase(cleanLabel, labelFont));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(6.0f);
        labelCell.setPaddingBottom(6.0f);
        labelCell.setPaddingRight(6f);
        labelCell.setBackgroundColor(COLOR_HEADER_BG);
        labelCell.setBorderColor(COLOR_HEADER_BG);
        table.addCell(labelCell);

        // GRAND TOTAL VALUE (Colspan 2)
        String amtText = rupees(grandTotal);
        PdfPCell totalCell = new PdfPCell(new Phrase(amtText, rupeeGoldBoldFont));
        totalCell.setNoWrap(true);
        totalCell.setColspan(2);
        totalCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totalCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        totalCell.setPaddingTop(6.0f);
        totalCell.setPaddingBottom(6.0f);
        totalCell.setPaddingLeft(2.0f);
        totalCell.setPaddingRight(4.0f);
        totalCell.setBackgroundColor(COLOR_HEADER_BG);
        totalCell.setBorderColor(COLOR_HEADER_BG);
        table.addCell(totalCell);
    }

    private Paragraph buildBullet(String prefix, String text) {
        Paragraph p = new Paragraph();
        p.setLeading(13.5f);
        p.add(new Chunk(prefix, pdfFont(9.5f, true, COLOR_TEXT_DARK, prefix)));
        p.add(new Chunk(text, pdfFont(9.2f, false, COLOR_TEXT_DARK, text)));
        return p;
    }

    private String resolveItemFormula(QuotationItem item) {
        if (item == null) return CalculationFormula.FORMULA_L_X_W;
        if (item.getFormula() != null && !item.getFormula().isBlank()) {
            return item.getFormula();
        }
        if (item.getMaterial() != null && item.getMaterial().getFormula() != null && !item.getMaterial().getFormula().isBlank()) {
            return item.getMaterial().getFormula();
        }
        if (item.getMaterialOption() != null && item.getMaterialOption().getFormula() != null && !item.getMaterialOption().getFormula().isBlank()) {
            return item.getMaterialOption().getFormula();
        }
        return CalculationFormula.FORMULA_L_PLUS_W_X_H;
    }

    private String resolveUnit(QuotationItem item, PricingMode pricingMode) {
        if (item.getMeasurementType() == MeasurementType.ROLL || (item.getMaterial() != null && item.getMaterial().getMeasurementType() == MeasurementType.ROLL)) {
            return "ROLL";
        }
        if (item.getMeasurementType() == MeasurementType.QUANTITY) {
            return "QTY";
        }
        if (item.getMeasurementType() == MeasurementType.FILES) {
            return "FILES";
        }
        if (item.getMaterial() != null && item.getMaterial().getMeasurementType() == MeasurementType.QUANTITY) {
            return "QTY";
        }
        if (item.getMaterial() != null && item.getMaterial().getMeasurementType() == MeasurementType.FILES) {
            return "FILES";
        }
        if (item.getMaterialOption() != null && pricingMode != null) {
            Optional<Pricing> pricingOpt = pricingRepository.findByMaterialOptionIdAndPricingMode(
                    item.getMaterialOption().getId(),
                    pricingMode
            );
            if (pricingOpt.isPresent() && pricingOpt.get().getUnit() != null) {
                String u = pricingOpt.get().getUnit().trim().toUpperCase();
                switch (u) {
                    case "SQFT":
                    case "SQ.FT":
                    case "SQ_FT":
                    case "SFT":
                        return "SQ.FT";
                    case "RUNNING_FEET":
                    case "RFT":
                    case "R.FT":
                        return "R.FT";
                    case "NOS":
                    case "NO":
                    case "QUANTITY":
                        return "QTY";
                    case "FILES":
                        return "FILES";
                    case "ROLL":
                    case "ROLLS":
                        return "ROLL";
                    case "LUMP_SUM":
                    case "LS":
                        return "LS";
                    default:
                        return u;
                }
            }
        }
        return "SQ.FT";
    }

    private String buildSize(BigDecimal length, BigDecimal width, BigDecimal height) {
        boolean hasL = length != null && length.compareTo(BigDecimal.ZERO) > 0;
        boolean hasW = width != null && width.compareTo(BigDecimal.ZERO) > 0;
        boolean hasH = height != null && height.compareTo(BigDecimal.ZERO) > 0;

        if (!hasL && !hasW && !hasH) {
            return "-";
        }

        StringBuilder sb = new StringBuilder();
        if (hasL) sb.append(format(length));
        if (hasW) {
            if (sb.length() > 0) sb.append(" x ");
            sb.append(format(width));
        }
        if (hasH) {
            if (sb.length() > 0) sb.append(" x ");
            sb.append(format(height));
        }
        return sb.toString();
    }

    private String rupees(BigDecimal amount) {
        if (amount == null) {
            amount = BigDecimal.ZERO;
        }
        String formatted = com.example.pravin_quotation.util.IndianCurrencyFormatter.formatBigDecimal(amount);
        return (hasUnicodeRupee ? "₹\u00A0" : "Rs.\u00A0") + formatted;
    }

    private String format(BigDecimal value) {
        if (value == null) {
            return "0.00";
        }
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public String resolveQuotationType(Quotation quotation) {
        if (quotation == null || quotation.getId() == null) {
            return formatSingleGrade(quotation != null ? quotation.getPricingMode() : null);
        }
        List<QuotationRoom> rooms = quotationRoomRepository.findByQuotationId(quotation.getId());
        Set<PricingMode> usedGrades = new LinkedHashSet<>();
        if (rooms != null) {
            for (QuotationRoom room : rooms) {
                if (room == null || Boolean.FALSE.equals(room.getActive())) {
                    continue;
                }
                List<QuotationItem> items = quotationItemRepository.findByQuotationRoomId(room.getId());
                if (items != null) {
                    for (QuotationItem item : items) {
                        if (item != null && Boolean.TRUE.equals(item.getActive())) {
                            PricingMode mode = item.getEffectivePricingMode();
                            if (mode != null) {
                                usedGrades.add(mode);
                            }
                        }
                    }
                }
            }
        }

        if (usedGrades.isEmpty()) {
            return formatSingleGrade(quotation.getPricingMode());
        }

        List<String> gradeNames = new ArrayList<>();
        if (usedGrades.contains(PricingMode.PREMIUM)) {
            gradeNames.add("Premium");
        }
        if (usedGrades.contains(PricingMode.MIDDLE)) {
            gradeNames.add(usedGrades.size() > 1 ? "Middle" : "Middle / Standard");
        }
        if (usedGrades.contains(PricingMode.ECONOMY)) {
            gradeNames.add("Economy");
        }

        return gradeNames.isEmpty() ? formatSingleGrade(quotation.getPricingMode()) : String.join(" + ", gradeNames);
    }

    private static String formatSingleGrade(PricingMode mode) {
        if (mode == null) return "-";
        switch (mode) {
            case PREMIUM: return "Premium";
            case MIDDLE: return "Middle / Standard";
            case ECONOMY: return "Economy";
            default: return mode.name();
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
