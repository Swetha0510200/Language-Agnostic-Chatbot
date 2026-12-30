package com.lac.chatbot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChatAndAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthRbacPdfIndexingAndRagFlow() throws Exception {
        // 1. Register regular user (auto-assigned ROLE_USER only)
        String registerJson = objectMapper.writeValueAsString(Map.of(
                "fullName", "Priya Sharma",
                "email", "priya@example.com",
                "password", "Password@123",
                "preferredLanguageCode", "en"
        ));
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.roles[0]").value("ROLE_USER"))
                .andReturn();
        String userToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // 2. Verify regular user cannot claim reserved admin email via register
        String spoofAdminJson = objectMapper.writeValueAsString(Map.of(
                "fullName", "Fake Admin",
                "email", "admin@test.local",
                "password", "Password@123"
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(spoofAdminJson))
                .andExpect(status().isForbidden());

        // 3. Verify regular user receives 403 Forbidden on ALL admin & PDF endpoints
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/documents")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        MockMultipartFile dummyPdf = new MockMultipartFile(
                "file", "hack.pdf", "application/pdf", "%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
        mockMvc.perform(multipart("/api/admin/documents/upload")
                        .file(dummyPdf)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/documents/upload")
                        .file(dummyPdf)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 4. Login as bootstrapped admin & check invalid credentials
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@test.local",
                                "password", "WrongPassword!"
                        ))))
                .andExpect(status().isUnauthorized());

        MvcResult adminRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@test.local",
                                "password", "TestAdminPassword123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminRes.getResponse().getContentAsString()).get("token").asText();

        // 5. Invalid PDF disguised with .pdf extension must be rejected cleanly
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "corrupted.pdf", "application/pdf", "not a real pdf".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/documents/upload")
                        .file(fakePdf)
                        .param("title", "Broken File")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid PDF")));

        // 6. Admin uploads a real generated PDF document
        byte[] pdfBytes = createSamplePdf("PM-USP Scholarship Eligibility: Meritorious students above 80th percentile with family income below Rs. 4.5 lakh per annum can apply online on NSP portal for Rs. 12,000 per annum.");
        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "pm_usp_guidelines.pdf", "application/pdf", pdfBytes);

        MvcResult uploadRes = mockMvc.perform(multipart("/api/admin/documents/upload")
                        .file(pdfFile)
                        .param("title", "PM-USP Scholarship Guidelines")
                        .param("sourceOrganization", "Ministry of Education")
                        .param("languageCode", "en")
                        .param("category", "Scholarship")
                        .param("verified", "true")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.status").value("INDEXED"))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andReturn();
        long docId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        // 7. Duplicate upload must be rejected
        mockMvc.perform(multipart("/api/admin/documents/upload")
                        .file(pdfFile)
                        .param("title", "PM-USP Scholarship Guidelines")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Duplicate document")));

        // 8. User cannot delete or update documents
        mockMvc.perform(delete("/api/admin/documents/" + docId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 9. Conversational greeting succeeds without PDF sources
        MvcResult greetRes = mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "message", "Hello!",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("CONVERSATIONAL"))
                .andReturn();
        long convId = objectMapper.readTree(greetRes.getResponse().getContentAsString()).get("conversationId").asLong();

        // 10. English, Tamil, and Hindi scholarship questions retrieve verified PDF with page citation
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "Who can apply for the PM-USP scholarship?",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.sources[0].documentTitle").value("PM-USP Scholarship Guidelines"))
                .andExpect(jsonPath("$.sources[0].pageNumber").value(1));

        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "உதவித்தொகை தகுதி மற்றும் வருமான வரம்பு என்ன?",
                                "preferredLanguage", "ta"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedLanguage").value("ta"))
                .andExpect(jsonPath("$.sources[0].documentTitle").value("PM-USP Scholarship Guidelines"));

        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "छात्रवृत्ति के लिए पात्रता और आवेदन प्रक्रिया क्या है?",
                                "preferredLanguage", "hi"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedLanguage").value("hi"))
                .andExpect(jsonPath("$.sources[0].documentTitle").value("PM-USP Scholarship Guidelines"));

        // 11. Coding / general AI question never attaches unrelated scholarship PDFs and handles missing LLM key honestly
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "Write a Python function for binary search",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.uncertaintyWarning").value(org.hamcrest.Matchers.containsString("NOT_CONFIGURED")))
                .andExpect(jsonPath("$.sources").isEmpty());

        // 12. Unsupported nonsense question must return UNVERIFIED with 0 fabricated sources
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "What is the xyzzyx blorptastic fee for qwerty999?",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.sources").isEmpty());

        // 13. Admin re-index & delete work cleanly
        mockMvc.perform(post("/api/admin/documents/" + docId + "/reindex")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INDEXED"));

        mockMvc.perform(delete("/api/admin/documents/" + docId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 14. User can list, rename, and fetch own conversation without LazyInitializationException; Admin cannot read user's private conversation
        mockMvc.perform(get("/api/chat/conversations")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(convId))
                .andExpect(jsonPath("$[0].messageCount").isNumber());

        mockMvc.perform(put("/api/chat/conversations/" + convId)
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Renamed Session"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed Session"));

        // 15. Deterministic math evaluation (percentage & discount) works instantly even when LLM is disabled
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "Calculate 15% of 2400",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("GENERAL_AI"))
                .andExpect(jsonPath("$.responseText").value(org.hamcrest.Matchers.containsString("360")));

        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "conversationId", convId,
                                "message", "₹800 with a 15% discount",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("GENERAL_AI"))
                .andExpect(jsonPath("$.responseText").value(org.hamcrest.Matchers.containsString("680")));

        // 15b. Cross-session persistent user memory capture, CRUD & sensitive data filter
        mockMvc.perform(post("/api/chat/ask")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "message", "Hii, I am Swetha",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseText").value(org.hamcrest.Matchers.containsString("Swetha")));

        mockMvc.perform(get("/api/memory")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].key").value("preferred_name"))
                .andExpect(jsonPath("$[0].value").value("Swetha"));

        mockMvc.perform(post("/api/memory")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "key", "secret",
                                "value", "my password is 123456"
                        ))))
                .andExpect(status().isBadRequest());

        // 15c. SSE streaming endpoint returns delta and complete events
        MvcResult sseInit = mockMvc.perform(post("/api/chat/ask/stream")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "message", "What is 2 + 3?",
                                "preferredLanguage", "en"
                        ))))
                .andExpect(request().asyncStarted())
                .andReturn();
        sseInit.getAsyncResult(5000);
        MvcResult sseRes = mockMvc.perform(asyncDispatch(sseInit))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(sseRes.getResponse().getContentAsString()).contains("event:complete");
        assertThat(sseRes.getResponse().getContentAsString()).contains("5");

        // 16. Private user attachment extraction & vision honesty check (without touching Admin KB)
        MockMultipartFile userNote = new MockMultipartFile(
                "file", "notes.txt", "text/plain",
                "Quantum mechanics studies atomic scale energy levels.".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/chat/extract-attachment")
                        .file(userNote)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("notes.txt"))
                .andExpect(jsonPath("$.extractedText").value(org.hamcrest.Matchers.containsString("Quantum mechanics")));

        MockMultipartFile sampleImg = new MockMultipartFile(
                "image", "photo.png", "image/png", new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/api/chat/analyze-image")
                        .file(sampleImg)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supported").value(false))
                .andExpect(jsonPath("$.errorCode").value("VISION_MODEL_NOT_CONFIGURED"));

        mockMvc.perform(get("/api/chat/conversations/" + convId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // 17. Privacy control clears user's own conversation history
        mockMvc.perform(delete("/api/user/conversations")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedCount").value(3));
    }

    private byte[] createSamplePdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
