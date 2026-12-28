package org.finnexplorer.saasreview.receipt;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.finnexplorer.saasreview.user.User;
import org.finnexplorer.saasreview.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReceiptUploadTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;

    private UserPrincipal uploader;

    @BeforeEach
    void createUser() {
        User user = new User();
        user.setEmail("upload@example.com");
        user.setPhone("9000000001");
        user.setPasswordHash("not-used");
        user.setCreatedAt(LocalDateTime.now());
        uploader = UserPrincipal.from(users.save(user));
    }

    @Test
    void currentReceiptIsAcceptedOnlyOnce() throws Exception {
        byte[] receipt = jioHotstarReceipt(LocalDate.now().minusDays(10), "1000001");

        upload(receipt).andExpect(status().isCreated()).andExpect(jsonPath("$.planId").exists());
        upload(receipt).andExpect(status().isConflict());
    }

    @Test
    void oldReceiptIsRefusedWithAReason() throws Exception {
        upload(jioHotstarReceipt(LocalDate.now().minusYears(3), "1000002"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail", startsWith("The paid period ended")));
    }

    @Test
    void unreadableFileIsRefused() throws Exception {
        upload("%PDF not really".getBytes()).andExpect(status().is(422));
    }

    @Test
    void signInIsRequired() throws Exception {
        mockMvc.perform(multipart("/receipts").file(new MockMultipartFile("file", new byte[1])))
                .andExpect(status().isForbidden());
    }

    private ResultActions upload(byte[] content) throws Exception {
        return mockMvc.perform(
                multipart("/receipts")
                        .file(new MockMultipartFile("file", content))
                        .with(user(uploader)));
    }

    /** An invented receipt with the lines the parser needs. */
    private static byte[] jioHotstarReceipt(LocalDate start, String invoice) throws IOException {
        DateTimeFormatter format = DateTimeFormatter.ISO_LOCAL_DATE;
        String[] lines = {
            "Jiostar India Private Limited",
            "Invoice No: " + invoice,
            "Name of Package: Premium 1 Year",
            "Period of subscription: "
                    + start.format(format)
                    + " to "
                    + start.plusYears(1).minusDays(1).format(format)
        };
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.setLeading(16);
                content.newLineAtOffset(50, 700);
                for (String line : lines) {
                    content.showText(line);
                    content.newLine();
                }
                content.endText();
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            return bytes.toByteArray();
        }
    }
}
