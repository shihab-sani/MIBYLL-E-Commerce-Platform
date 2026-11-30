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

    @Async
    public void sendEmail(String to, String subject, String htmlContent) {
        String finalRecipient;
        String finalSubject;
        String finalHtml;

        if (testMode) {
            // Resend free tier only allows sending to the account owner's verified email.
            // We still route to testRecipient but expose the INTENDED recipient in subject + body
            // so you can verify the routing logic (admin vs customer) is correct.
            finalRecipient = testRecipient;
            finalSubject = "[TEST → " + to + "] " + subject;
            finalHtml =
                    "<div style=\"background:#fff3cd;border:1px solid #ffc107;padding:12px;" +
                            "margin-bottom:20px;font-family:monospace;font-size:13px;\">" +
                            "<strong>⚠️ TEST MODE</strong><br/>" +
                            "This email was <em>intended</em> for: <strong>" + to + "</strong><br/>" +
                            "It is being delivered to the test inbox until a domain is purchased." +
                            "</div>" + htmlContent;
        } else {
            finalRecipient = to;
            finalSubject = subject;
            finalHtml = htmlContent;
        }

        CreateEmailOptions params = CreateEmailOptions.builder()
                .from(fromEmail)
                .to(finalRecipient)
                .subject(finalSubject)
                .html(finalHtml)
                .build();

        try {
            CreateEmailResponse data = resend.emails().send(params);
            System.out.println("✅ Email sent to " + finalRecipient
                    + " (intended: " + to + ") (ID: " + data.getId() + ")");
        } catch (Exception e) {
            System.err.println("❌ Failed to send email to " + finalRecipient
                    + " (intended: " + to + "): " + e.getMessage());
        }
    }
}
