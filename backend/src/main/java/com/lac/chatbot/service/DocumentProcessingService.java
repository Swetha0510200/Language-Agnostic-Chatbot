package com.lac.chatbot.service;

import com.lac.chatbot.config.AppProperties;
import com.lac.chatbot.dto.DocumentDtos.DocumentChunkDto;
import com.lac.chatbot.dto.DocumentDtos.DocumentDto;
import com.lac.chatbot.dto.DocumentDtos.UpdateDocumentRequest;
import com.lac.chatbot.entity.DocumentChunk;
import com.lac.chatbot.entity.KnowledgeDocument;
import com.lac.chatbot.entity.User;
import com.lac.chatbot.exception.BadRequestException;
import com.lac.chatbot.exception.ResourceNotFoundException;
import com.lac.chatbot.repository.DocumentChunkRepository;
import com.lac.chatbot.repository.KnowledgeDocumentRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class DocumentProcessingService {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessingService.class);
    private static final int TARGET_CHUNK_CHARS = 780;
    private static final int CHUNK_OVERLAP_CHARS = 140;
    private static final long MAX_FILE_BYTES = 20L * 1024L * 1024L;
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?।\\n])\\s+");
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
            "have", "has", "will", "would", "can", "could", "should", "into", "about",
            "your", "their", "they", "which", "when", "where", "what", "who", "how",
            "also", "been", "being", "than", "then", "only", "such", "more", "most"
    );

    private final KnowledgeDocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final UserService userService;
    private final EmbeddingService embeddingService;
    private final ActivityLogService activityLogService;
    private final AppProperties appProperties;
    private final QueryCacheService queryCacheService;

    public DocumentProcessingService(
            KnowledgeDocumentRepository documentRepository,
            DocumentChunkRepository chunkRepository,
            UserService userService,
            EmbeddingService embeddingService,
            ActivityLogService activityLogService,
            AppProperties appProperties,
            QueryCacheService queryCacheService
    ) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.userService = userService;
        this.embeddingService = embeddingService;
        this.activityLogService = activityLogService;
        this.appProperties = appProperties;
        this.queryCacheService = queryCacheService;
    }

    @Transactional
    public DocumentDto uploadDocument(
            MultipartFile file,
            String title,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            String category,
            String description,
            boolean verified,
            Long uploaderId
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a non-empty PDF file to upload.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BadRequestException("Uploaded file exceeds the 20 MB limit.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Could not read uploaded file bytes: " + ex.getMessage());
        }

        return processAndIndexBytes(
                bytes, originalName, title, sourceOrganization, sourceUrl,
                languageCode, category, description, verified, uploaderId
        );
    }

    @Transactional
    public DocumentDto processAndIndexBytes(
            byte[] bytes,
            String originalName,
            String title,
            String sourceOrganization,
            String sourceUrl,
            String languageCode,
            String category,
            String description,
            boolean verified,
            Long uploaderId
    ) {
        String lower = originalName.toLowerCase(Locale.ROOT);
        String fileType;
        if (lower.endsWith(".pdf")) {
            fileType = "PDF";
            if (!hasPdfHeader(bytes)) {
                throw new BadRequestException("Invalid PDF file: '" + originalName + "' does not start with a valid %PDF header.");
            }
        } else if (lower.endsWith(".txt") || lower.endsWith(".md")) {
            fileType = "TXT";
        } else {
            throw new BadRequestException("Unsupported file format. Only PDF (.pdf) and plain text (.txt, .md) files are accepted.");
        }

        String fileHash = sha256Hex(bytes);
        Optional<KnowledgeDocument> existing = documentRepository.findByFileHash(fileHash);
        if (existing.isPresent()) {
            throw new BadRequestException("Duplicate document detected: '" + existing.get().getTitle()
                    + "' (" + existing.get().getFileName() + ") is already uploaded and indexed.");
        }

        User uploader = uploaderId != null ? userService.getUserEntity(uploaderId) : null;

        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setTitle(title != null && !title.isBlank() ? title.trim() : stripExtension(originalName));
        doc.setFileName(originalName);
        doc.setFileType(fileType);
        doc.setSourceOrganization(blankToNull(sourceOrganization));
        doc.setSourceUrl(blankToNull(sourceUrl));
        doc.setLanguageCode(languageCode != null && !languageCode.isBlank() ? languageCode.trim().toLowerCase() : "en");
        doc.setCategory(category != null && !category.isBlank() ? category.trim() : "General");
        doc.setDescription(blankToNull(description));
        doc.setVerified(verified);
        doc.setUploadedBy(uploader);
        doc.setFileSizeBytes(bytes.length);
        doc.setFileHash(fileHash);
        doc.setStatus(KnowledgeDocument.DocumentStatus.UPLOADED);
        doc = documentRepository.save(doc);

        try {
            Path storageDir = Path.of(appProperties.getUpload().getDir());
            Files.createDirectories(storageDir);
            String safeFileName = doc.getId() + "_" + originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
            Path storedPath = storageDir.resolve(safeFileName);
            Files.write(storedPath, bytes);
            doc.setStoragePath(storedPath.toString());
            doc.setStatus(KnowledgeDocument.DocumentStatus.PROCESSING);
            doc = documentRepository.save(doc);

            List<PageContent> pages = extractPages(bytes, fileType);
            if (pages.isEmpty() || pages.stream().allMatch(p -> p.text().isBlank())) {
                throw new BadRequestException("No extractable text found in '" + originalName + "'. Scanned image-only PDFs require OCR before upload.");
            }

            List<DocumentChunk> chunks = buildChunks(doc, pages);
            chunkRepository.saveAll(chunks);

            doc.setTotalPages(pages.size());
            doc.setTotalChunks(chunks.size());
            doc.setErrorMessage(null);
            doc.setStatus(KnowledgeDocument.DocumentStatus.INDEXED);
            doc = documentRepository.save(doc);
            queryCacheService.invalidateAll();

            if (uploader != null) {
                activityLogService.log(uploader.getId(), uploader.getEmail(), "DOCUMENT_INDEXED", "DOCUMENT", doc.getId(),
                        "Indexed '" + doc.getTitle() + "' (" + doc.getTotalPages() + " pages, " + doc.getTotalChunks() + " chunks)",
                        "SUCCESS");
            }
            return toDto(doc);
        } catch (Exception ex) {
            doc.setStatus(KnowledgeDocument.DocumentStatus.FAILED);
            doc.setErrorMessage(ex.getMessage() != null ? ex.getMessage() : "PDF text extraction failed.");
            documentRepository.save(doc);
            if (uploader != null) {
                activityLogService.log(uploader.getId(), uploader.getEmail(), "DOCUMENT_FAILED", "DOCUMENT", doc.getId(),
                        "Extraction failed: " + doc.getErrorMessage(), "FAILED");
            }
            if (ex instanceof BadRequestException bre) {
                throw bre;
            }
            throw new BadRequestException("Failed to extract text from '" + originalName + "': " + ex.getMessage());
        }
    }

    @Transactional
    public DocumentDto reindexDocument(Long documentId, Long adminId, String adminEmail) {
        KnowledgeDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentId));
        if (doc.getStoragePath() == null || !Files.exists(Path.of(doc.getStoragePath()))) {
            throw new BadRequestException("Stored source file is missing on disk; please re-upload the document.");
        }

        doc.setStatus(KnowledgeDocument.DocumentStatus.PROCESSING);
        doc.setErrorMessage(null);
        documentRepository.save(doc);

        try {
            byte[] bytes = Files.readAllBytes(Path.of(doc.getStoragePath()));
            List<PageContent> pages = extractPages(bytes, doc.getFileType());
            if (pages.isEmpty()) {
                throw new BadRequestException("No extractable text found during re-indexing.");
            }

            doc.getChunks().clear();
            documentRepository.flush();

            List<DocumentChunk> rebuilt = buildChunks(doc, pages);
            doc.getChunks().addAll(rebuilt);
            doc.setTotalPages(pages.size());
            doc.setTotalChunks(rebuilt.size());
            doc.setStatus(KnowledgeDocument.DocumentStatus.INDEXED);
            KnowledgeDocument saved = documentRepository.save(doc);
            queryCacheService.invalidateAll();

            activityLogService.log(adminId, adminEmail, "DOCUMENT_REINDEX", "DOCUMENT", saved.getId(),
                    "Re-indexed '" + saved.getTitle() + "' (" + saved.getTotalChunks() + " chunks)", "SUCCESS");
            return toDto(saved);
        } catch (Exception ex) {
            doc.setStatus(KnowledgeDocument.DocumentStatus.FAILED);
            doc.setErrorMessage(ex.getMessage());
            documentRepository.save(doc);
            throw new BadRequestException("Re-indexing failed: " + ex.getMessage());
        }
    }

    public List<DocumentDto> getAllDocuments() {
        return documentRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    public List<DocumentChunkDto> getDocumentChunks(Long documentId) {
        if (!documentRepository.existsById(documentId)) {
            throw new ResourceNotFoundException("Document not found: " + documentId);
        }
        return chunkRepository.findByDocumentIdOrderByChunkIndexAsc(documentId).stream()
                .map(c -> new DocumentChunkDto(
                        c.getId(), c.getChunkIndex(), c.getPageNumber(), c.getSectionHeading(),
                        c.getContent(), c.getSimplifiedContent(), c.getLanguageCode(),
                        c.getKeywords(), c.getTokenCount()
                ))
                .toList();
    }

    @Transactional
    public DocumentDto updateDocument(Long documentId, UpdateDocumentRequest req, Long adminId, String adminEmail) {
        KnowledgeDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentId));
        if (req.title() != null && !req.title().isBlank()) doc.setTitle(req.title().trim());
        if (req.sourceOrganization() != null) doc.setSourceOrganization(blankToNull(req.sourceOrganization()));
        if (req.sourceUrl() != null) doc.setSourceUrl(blankToNull(req.sourceUrl()));
        if (req.languageCode() != null && !req.languageCode().isBlank()) doc.setLanguageCode(req.languageCode().trim().toLowerCase());
        if (req.category() != null && !req.category().isBlank()) doc.setCategory(req.category().trim());
        if (req.description() != null) doc.setDescription(blankToNull(req.description()));
        if (req.verified() != null) doc.setVerified(req.verified());

        // Re-tag chunks language & re-compute embeddings cleanly on metadata update
        for (DocumentChunk c : doc.getChunks()) {
            c.setLanguageCode(doc.getLanguageCode());
            if (c.getEmbeddingJson() == null || c.getEmbeddingJson().isBlank()) {
                c.setEmbeddingJson(embeddingService.serialize(embeddingService.embed(doc.getTitle() + " " + c.getContent())));
            }
        }

        KnowledgeDocument saved = documentRepository.save(doc);
        queryCacheService.invalidateAll();
        activityLogService.log(adminId, adminEmail, "DOCUMENT_UPDATE", "DOCUMENT", saved.getId(),
                "Updated & re-indexed metadata (verified=" + saved.isVerified() + ")", "SUCCESS");
        return toDto(saved);
    }

    @Transactional
    public void deleteDocument(Long documentId, Long adminId, String adminEmail) {
        KnowledgeDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentId));
        if (doc.getStoragePath() != null) {
            try {
                Files.deleteIfExists(Path.of(doc.getStoragePath()));
            } catch (IOException ignored) {}
        }
        documentRepository.delete(doc);
        queryCacheService.invalidateAll();
        activityLogService.log(adminId, adminEmail, "DOCUMENT_DELETE", "DOCUMENT", documentId,
                "Deleted document '" + doc.getTitle() + "'", "SUCCESS");
    }

    public record AttachmentExtractResult(String fileName, String fileType, int pageCount, String extractedText) {}

    public AttachmentExtractResult extractTransientAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a non-empty PDF or text file.");
        }
        if (file.getSize() > 5L * 1024L * 1024L) {
            throw new BadRequestException("Chat attachment size must not exceed 5 MB.");
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment.txt";
        String lower = originalName.toLowerCase(Locale.ROOT);
        String fileType;
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Could not read attachment: " + ex.getMessage());
        }
        if (lower.endsWith(".pdf")) {
            fileType = "PDF";
            if (!hasPdfHeader(bytes)) {
                throw new BadRequestException("Invalid PDF attachment: missing %PDF- header.");
            }
        } else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") || lower.endsWith(".json")) {
            fileType = "TXT";
        } else {
            throw new BadRequestException("Unsupported file format. Upload PDF (.pdf), TXT (.txt), MD (.md), CSV, or JSON.");
        }
        try {
            List<PageContent> pages = extractPages(bytes, fileType);
            if (pages.isEmpty()) {
                throw new BadRequestException("No extractable text found in '" + originalName + "'.");
            }
            StringBuilder sb = new StringBuilder();
            for (PageContent p : pages) {
                String clean = cleanPdfPageArtifacts(p.text());
                if (!clean.isBlank()) {
                    sb.append("[Page ").append(p.pageNumber()).append("]\n").append(clean).append("\n\n");
                }
                if (sb.length() >= 14000) break;
            }
            String extracted = sb.toString().trim();
            if (extracted.length() > 14000) {
                extracted = extracted.substring(0, 14000) + "...";
            }
            return new AttachmentExtractResult(originalName, fileType, pages.size(), extracted);
        } catch (BadRequestException bre) {
            throw bre;
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read '" + originalName + "': " + ex.getMessage());
        }
    }

    private String cleanPdfPageArtifacts(String text) {
        if (text == null) return "";
        return text
                .replaceAll("(?i)page\\s+\\d+\\s+of\\s+\\d+", "")
                .replaceAll("\\.{4,}\\s*\\d*", " ")
                .trim();
    }

    private record PageContent(int pageNumber, String text) {}

    private List<PageContent> extractPages(byte[] bytes, String fileType) throws IOException {
        List<PageContent> pages = new ArrayList<>();
        if ("PDF".equals(fileType)) {
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                if (pdf.isEncrypted()) {
                    throw new BadRequestException("Encrypted or password-protected PDFs cannot be extracted.");
                }
                int total = pdf.getNumberOfPages();
                PDFTextStripper stripper = new PDFTextStripper();
                for (int p = 1; p <= total; p++) {
                    stripper.setStartPage(p);
                    stripper.setEndPage(p);
                    String text = normalizeWhitespace(stripper.getText(pdf));
                    if (!text.isBlank()) {
                        pages.add(new PageContent(p, text));
                    }
                }
            }
        } else {
            String raw = new String(bytes, StandardCharsets.UTF_8);
            String cleaned = normalizeWhitespace(raw);
            if (!cleaned.isBlank()) {
                int page = 1;
                for (int i = 0; i < cleaned.length(); i += 2500) {
                    int end = Math.min(cleaned.length(), i + 2500);
                    pages.add(new PageContent(page++, cleaned.substring(i, end).trim()));
                }
            }
        }
        return pages;
    }

    private List<DocumentChunk> buildChunks(KnowledgeDocument doc, List<PageContent> pages) {
        List<DocumentChunk> result = new ArrayList<>();
        int chunkIndex = 0;
        for (PageContent page : pages) {
            String text = page.text();
            String currentHeading = extractLeadingHeading(text);

            int start = 0;
            while (start < text.length()) {
                int end = Math.min(text.length(), start + TARGET_CHUNK_CHARS);
                if (end < text.length()) {
                    int lastPeriod = text.lastIndexOf('.', end);
                    int lastNewline = text.lastIndexOf('\n', end);
                    int boundary = Math.max(lastPeriod, lastNewline);
                    if (boundary > start + TARGET_CHUNK_CHARS / 2) {
                        end = boundary + 1;
                    }
                }
                String chunkText = cleanPdfPageArtifacts(text.substring(start, end)).trim();
                int tokenCount = chunkText.isEmpty() ? 0 : chunkText.split("\\s+").length;
                if (chunkText.length() >= 40 && tokenCount >= 5) {
                    DocumentChunk chunk = new DocumentChunk();
                    chunk.setDocument(doc);
                    chunk.setChunkIndex(chunkIndex++);
                    chunk.setPageNumber(page.pageNumber());
                    chunk.setSectionHeading(currentHeading);
                    chunk.setContent(chunkText);
                    chunk.setSimplifiedContent(simplifyText(chunkText));
                    chunk.setLanguageCode(doc.getLanguageCode());
                    chunk.setKeywords(extractTopKeywords(chunkText));
                    chunk.setTokenCount(tokenCount);
                    float[] vector = embeddingService.embed(doc.getTitle() + " " + currentHeading + " " + chunkText);
                    chunk.setEmbeddingJson(embeddingService.serialize(vector));
                    result.add(chunk);
                }
                if (end >= text.length()) break;
                start = Math.max(start + 1, end - CHUNK_OVERLAP_CHARS);
            }
        }
        return result;
    }

    public String simplifyText(String text) {
        if (text == null || text.isBlank()) return "";
        String[] sentences = SENTENCE_SPLIT.split(text.trim());
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (String s : sentences) {
            String clean = s.replaceAll("\\s+", " ").trim();
            if (clean.length() < 15) continue;
            if (count > 0) sb.append("\n");
            sb.append("• ").append(clean);
            count++;
            if (count >= 3) break;
        }
        if (sb.isEmpty()) {
            return text.length() > 280 ? text.substring(0, 280) + "..." : text;
        }
        return sb.toString();
    }

    private boolean hasPdfHeader(byte[] bytes) {
        if (bytes == null || bytes.length < 5) return false;
        String prefix = new String(bytes, 0, Math.min(bytes.length, 32), StandardCharsets.US_ASCII);
        return prefix.contains("%PDF-");
    }

    private String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String extractLeadingHeading(String pageText) {
        String[] lines = pageText.split("\\R");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.length() >= 4 && trimmed.length() <= 90) {
                return trimmed;
            }
            if (!trimmed.isEmpty()) break;
        }
        return "Section";
    }

    private String extractTopKeywords(String text) {
        Map<String, Integer> freq = new HashMap<>();
        for (String raw : text.toLowerCase(Locale.ROOT).split("[\\s\\p{Punct}]+")) {
            if (raw.length() < 3 || STOP_WORDS.contains(raw)) continue;
            freq.merge(raw, 1, Integer::sum);
        }
        return freq.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(12)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));
    }

    private String normalizeWhitespace(String raw) {
        if (raw == null) return "";
        return raw.replace("\r\n", "\n")
                .replaceAll("-\\n", "")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private String stripExtension(String name) {
        int idx = name.lastIndexOf('.');
        return idx > 0 ? name.substring(0, idx) : name;
    }

    private String blankToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    public DocumentDto toDto(KnowledgeDocument d) {
        return new DocumentDto(
                d.getId(),
                d.getTitle(),
                d.getFileName(),
                d.getFileType(),
                d.getSourceOrganization(),
                d.getSourceUrl(),
                d.getLanguageCode(),
                d.getCategory(),
                d.getDescription(),
                d.isVerified(),
                d.getStatus().name(),
                d.getFileHash(),
                d.getErrorMessage(),
                d.getTotalPages(),
                d.getTotalChunks(),
                d.getFileSizeBytes(),
                d.getUploadedBy() != null ? d.getUploadedBy().getEmail() : null,
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }
}
