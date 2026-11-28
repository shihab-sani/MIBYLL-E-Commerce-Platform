package online.shop.Services;

import com.resend.Resend;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    @Value("${RESEND_API_KEY}")
    private String apiKey;

    @Value("${RESEND_FROM_EMAIL:onboarding@resend.dev}")
    private String fromEmail;

    @Value("${RESEND_TEST_MODE:false}")
    private boolean testMode;

    @Value("${RESEND_TEST_RECIPIENT:}")
    private String testRecipient;

    private final Resend resend;

    public EmailService(@Value("${RESEND_API_KEY}") String apiKey) {
        this.resend = new Resend(apiKey);
    }

    @Async // Important: Run in a separate thread to not block the main request
    public void sendEmail(String to, String subject, String htmlContent) {
        // In test mode, override the recipient to comply with resend.dev restrictions
        String finalRecipient = testMode ? testRecipient : to;

        CreateEmailOptions params = CreateEmailOptions.builder()
                .from(fromEmail)
                .to(finalRecipient)
                .subject(testMode ? "[TEST] " + subject : subject) // Prefix for clarity
                .html(htmlContent)
                .build();

        try {
            CreateEmailResponse data = resend.emails().send(params);
            System.out.println("Email sent to " + finalRecipient + " (ID: " + data.getId() + ")");
        } catch (Exception e) {
            // In a real app, use a proper logger (e.g., SLF4J)
            System.err.println("Failed to send email to " + finalRecipient + ": " + e.getMessage());
        }
    }

}
