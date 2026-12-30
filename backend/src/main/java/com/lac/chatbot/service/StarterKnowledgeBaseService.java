package com.lac.chatbot.service;

import com.lac.chatbot.repository.KnowledgeDocumentRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Imports genuine official Education and Government Scholarship PDFs
 * from the repository's knowledge-base/ directory without duplicating already-indexed files.
 */
@Service
public class StarterKnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(StarterKnowledgeBaseService.class);

    private static final Map<String, String[]> METADATA_MAP = Map.ofEntries(
            Map.entry("01_PM_USP_CSSS_Guidelines.pdf", new String[]{
                    "PM-USP Central Sector Scheme of Scholarship for College and University Students",
                    "Ministry of Education, Government of India",
                    "https://scholarships.gov.in",
                    "Central Scholarship"
            }),
            Map.entry("03_NSP_Scheme_Guidelines_2.pdf", new String[]{
                    "National Scholarship Portal — Central Scholarship Scheme Guidelines (Set 1)",
                    "National Scholarship Portal (NSP)",
                    "https://scholarships.gov.in",
                    "Scholarship Guidelines"
            }),
            Map.entry("04_NSP_Scheme_Guidelines_3.pdf", new String[]{
                    "National Scholarship Portal — Central Scholarship Scheme Guidelines (Set 2)",
                    "National Scholarship Portal (NSP)",
                    "https://scholarships.gov.in",
                    "Scholarship Guidelines"
            }),
            Map.entry("05_NSP_Scheme_Guidelines_4.pdf", new String[]{
                    "National Scholarship Portal — Central Scholarship Scheme Guidelines (Set 3)",
                    "National Scholarship Portal (NSP)",
                    "https://scholarships.gov.in",
                    "Scholarship Guidelines"
            }),
            Map.entry("06_NSP_Scheme_Guidelines_5.pdf", new String[]{
                    "National Scholarship Portal — Central Scholarship Scheme Guidelines (Set 4)",
                    "National Scholarship Portal (NSP)",
                    "https://scholarships.gov.in",
                    "Scholarship Guidelines"
            }),
            Map.entry("07_NSP_Scheme_Guidelines_6.pdf", new String[]{
                    "National Scholarship Portal — Central Scholarship Scheme Guidelines (Set 5)",
                    "National Scholarship Portal (NSP)",
                    "https://scholarships.gov.in",
                    "Scholarship Guidelines"
            }),
            Map.entry("08_UGC_SJSGC_Fellowship.pdf", new String[]{
                    "UGC Savitribai Jyotirao Phule Fellowship for Single Girl Child (SJSGC)",
                    "University Grants Commission (UGC)",
                    "https://www.ugc.gov.in",
                    "UGC Fellowship"
            }),
            Map.entry("09_UGC_SC_Fellowship.pdf", new String[]{
                    "UGC National Fellowship for Scheduled Caste Students",
                    "University Grants Commission (UGC)",
                    "https://www.ugc.gov.in",
                    "UGC Fellowship"
            }),
            Map.entry("10_UGC_ST_Fellowship.pdf", new String[]{
                    "UGC National Fellowship for Higher Education of ST Students",
                    "University Grants Commission (UGC)",
                    "https://www.ugc.gov.in",
                    "UGC Fellowship"
            }),
            Map.entry("11_UGC_PwD_Fellowship.pdf", new String[]{
                    "UGC National Fellowship for Persons with Disabilities (PwD)",
                    "University Grants Commission (UGC)",
                    "https://www.ugc.gov.in",
                    "UGC Fellowship"
            }),
            Map.entry("12_Education_PM_USHA_Guidelines.pdf", new String[]{
                    "Pradhan Mantri Uchchatar Shiksha Abhiyan (PM-USHA) Guidelines",
                    "Ministry of Education, Government of India",
                    "https://www.education.gov.in",
                    "Higher Education Policy"
            })
    );

    private final DocumentProcessingService documentProcessingService;
    private final KnowledgeDocumentRepository documentRepository;

    public StarterKnowledgeBaseService(
            DocumentProcessingService documentProcessingService,
            KnowledgeDocumentRepository documentRepository
    ) {
        this.documentProcessingService = documentProcessingService;
        this.documentRepository = documentRepository;
    }

    public int importStarterIfEmpty() {
        if (documentRepository.count() > 0) {
            return 0;
        }
        return importStarterDocuments(null);
    }

    public int importStarterDocuments(Long adminId) {
        Path kbDir = resolveKnowledgeBaseDir();
        if (kbDir == null) {
            log.info("No starter knowledge-base directory found; skipping automatic starter import.");
            return 0;
        }

        int imported = 0;
        try (Stream<Path> stream = Files.list(kbDir)) {
            List<Path> pdfs = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
                    .sorted()
                    .toList();

            for (Path pdfPath : pdfs) {
                String fileName = pdfPath.getFileName().toString();
                try {
                    byte[] bytes = Files.readAllBytes(pdfPath);
                    String[] meta = METADATA_MAP.get(fileName);
                    String title = meta != null ? meta[0] : deriveTitleFromPdf(bytes, fileName);
                    String org = meta != null ? meta[1] : "Official Education / Government Portal";
                    String url = meta != null ? meta[2] : null;
                    String category = meta != null ? meta[3] : "Education & Scholarships";

                    documentProcessingService.processAndIndexBytes(
                            bytes, fileName, title, org, url,
                            "en", category, "Official government education/scholarship guideline document",
                            true, adminId
                    );
                    imported++;
                } catch (Exception ex) {
                    log.debug("Skipped starter PDF {}: {}", fileName, ex.getMessage());
                }
            }
        } catch (Exception ex) {
            log.warn("Error scanning starter knowledge base {}: {}", kbDir, ex.getMessage());
        }
        if (imported > 0) {
            log.info("Imported {} official Education & Scholarship PDFs into verified knowledge base.", imported);
        }
        return imported;
    }

    private Path resolveKnowledgeBaseDir() {
        List<Path> candidates = List.of(
                Path.of("../knowledge-base"),
                Path.of("knowledge-base"),
                Path.of("./knowledge-base")
        );
        for (Path p : candidates) {
            if (Files.isDirectory(p)) {
                return p.toAbsolutePath().normalize();
            }
        }
        return null;
    }

    private String deriveTitleFromPdf(byte[] bytes, String fallbackFileName) {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            String docTitle = pdf.getDocumentInformation() != null ? pdf.getDocumentInformation().getTitle() : null;
            if (docTitle != null && docTitle.trim().length() > 5) {
                return docTitle.trim();
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(1);
            String firstPage = stripper.getText(pdf);
            for (String line : firstPage.split("\\R")) {
                String clean = line.trim();
                if (clean.length() >= 10 && clean.length() <= 110) {
                    return clean;
                }
            }
        } catch (Exception ignored) {}
        return fallbackFileName.replace(".pdf", "").replace('_', ' ');
    }
}
