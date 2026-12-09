package online.shop.Services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stores uploaded images/videos.
 * <p>
 *  - If CLOUDINARY_CLOUD_NAME / CLOUDINARY_API_KEY / CLOUDINARY_API_SECRET are set, files go to
 *    Cloudinary (free plan) and the returned URL is an absolute https URL. This is REQUIRED on
 *    hosts with an ephemeral disk (Render free), where local files vanish on every restart.
 *  - Otherwise files are written to the local upload directory (fine for local development).
 */
@Slf4j
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif", "mp4", "webm");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "webm");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;   // Cloudinary free plan limit
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;  // Cloudinary free plan limit
    private static final Pattern SECURE_URL = Pattern.compile("\"secure_url\"\\s*:\\s*\"([^\"]+)\"");

    public record StoredFile(String url, String filename) {}

    private final Path uploadDir;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String apiBase;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public FileStorageService(
            @Value("${app.upload.dir:uploads}") String dir,
            @Value("${cloudinary.cloud-name:}") String cloudName,
            @Value("${cloudinary.api-key:}") String apiKey,
            @Value("${cloudinary.api-secret:}") String apiSecret,
            @Value("${cloudinary.api-base:https://api.cloudinary.com}") String apiBase) {
        this.uploadDir = Paths.get(dir).toAbsolutePath().normalize();
        this.cloudName = cloudName == null ? "" : cloudName.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
        this.apiBase = apiBase.endsWith("/") ? apiBase.substring(0, apiBase.length() - 1) : apiBase;
        log.info("File storage mode: {}", isCloudinaryEnabled() ? "Cloudinary (" + this.cloudName + ")" : "local disk (" + uploadDir + ")");
    }

    public boolean isCloudinaryEnabled() {
        return !cloudName.isEmpty() && !apiKey.isEmpty() && !apiSecret.isEmpty();
    }

    // ------------------------------------------------------------------ upload

    /**
     * Validates and stores an uploaded file.
     * @throws IllegalArgumentException for bad input (-> HTTP 400)
     * @throws IOException when the storage provider fails (-> HTTP 502)
     */
    public StoredFile storeUpload(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Empty file");
        }
        String original = file.getOriginalFilename();
        if (original == null || !original.contains(".")) {
            throw new IllegalArgumentException("Invalid file name");
        }
        String ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("File type not allowed. Only images and videos are permitted.");
        }
        boolean video = VIDEO_EXTENSIONS.contains(ext);
        String id = UUID.randomUUID().toString().replace("-", "");
        String filename = id + "." + ext;

        if (!isCloudinaryEnabled()) {
            Files.createDirectories(uploadDir);
            Files.copy(file.getInputStream(), uploadDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            return new StoredFile("/uploads/" + filename, filename);
        }

        if (!video && file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image is too large (maximum 10 MB).");
        }
        if (video && file.getSize() > MAX_VIDEO_BYTES) {
            throw new IllegalArgumentException("Video is too large (maximum 100 MB).");
        }
        String url = uploadToCloudinary(file, ext, video, "mibyll/" + id);
        return new StoredFile(url, filename);
    }

    private String uploadToCloudinary(MultipartFile file, String ext, boolean video, String publicId) throws IOException {
        long timestamp = Instant.now().getEpochSecond();
        String signature = sha1Hex("public_id=" + publicId + "&timestamp=" + timestamp + apiSecret);
        String boundary = "----mibyll" + UUID.randomUUID().toString().replace("-", "");

        StringBuilder pre = new StringBuilder();
        addField(pre, boundary, "api_key", apiKey);
        addField(pre, boundary, "timestamp", String.valueOf(timestamp));
        addField(pre, boundary, "public_id", publicId);
        addField(pre, boundary, "signature", signature);
        pre.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"file\"; filename=\"upload.").append(ext).append("\"\r\n")
                .append("Content-Type: application/octet-stream\r\n\r\n");
        byte[] preBytes = pre.toString().getBytes(StandardCharsets.UTF_8);
        byte[] postBytes = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        long length = preBytes.length + file.getSize() + postBytes.length;

        // Streamed body: the file is never fully loaded into memory (important on a 512 MB server).
        HttpRequest.BodyPublisher body = HttpRequest.BodyPublishers.fromPublisher(
                HttpRequest.BodyPublishers.concat(
                        HttpRequest.BodyPublishers.ofByteArray(preBytes),
                        HttpRequest.BodyPublishers.ofInputStream(() -> openStream(file)),
                        HttpRequest.BodyPublishers.ofByteArray(postBytes)),
                length);

        HttpRequest request = HttpRequest.newBuilder(URI.create(apiBase + "/v1_1/" + cloudName + "/" + (video ? "video" : "image") + "/upload"))
                .timeout(Duration.ofMinutes(2))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(body)
                .build();

        HttpResponse<String> response = send(request);
        if (response.statusCode() != 200) {
            log.error("Cloudinary upload failed: HTTP {} - {}", response.statusCode(), abbreviate(response.body()));
            throw new IOException("Cloudinary upload failed (HTTP " + response.statusCode() + ")");
        }
        Matcher m = SECURE_URL.matcher(response.body());
        if (!m.find()) {
            log.error("Cloudinary response had no secure_url: {}", abbreviate(response.body()));
            throw new IOException("Cloudinary returned an unexpected response");
        }
        return m.group(1).replace("\\/", "/");
    }

    // ------------------------------------------------------------------ delete

    public void deleteFile(String fileUrl) {
        if (fileUrl == null || fileUrl.isBlank()) return;
        try {
            if (isCloudinaryUrl(fileUrl)) {
                deleteFromCloudinary(fileUrl);
                return;
            }
            if (fileUrl.contains("://")) return; // some other external URL - not ours to delete

            // Local file: extract just the filename (e.g. "uuid.jpg") from "/uploads/uuid.jpg"
            String filename = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
            Path target = uploadDir.resolve(filename).normalize();
            if (target.startsWith(uploadDir) && Files.exists(target)) {
                Files.delete(target);
                log.info("Deleted orphaned file: {}", filename);
            }
        } catch (Exception e) {
            log.error("Could not delete file: {}", fileUrl, e);
        }
    }

    public void deleteFiles(List<String> fileUrls) {
        if (fileUrls == null) return;
        fileUrls.forEach(this::deleteFile);
    }

    private boolean isCloudinaryUrl(String url) {
        return isCloudinaryEnabled() && url.startsWith("https://res.cloudinary.com/" + cloudName + "/");
    }

    /** URL looks like <a href="https://res.cloudinary.com/">...</a><cloud>/<image|video>/upload/v123/mibyll/<id>.<ext> */
    private void deleteFromCloudinary(String url) throws IOException {
        String rest = url.substring(("https://res.cloudinary.com/" + cloudName + "/").length());
        int slash = rest.indexOf('/');
        if (slash < 0) return;
        String resourceType = rest.substring(0, slash);                  // image | video | raw
        String afterType = rest.substring(slash + 1);                    // upload/v123/mibyll/<id>.<ext>
        if (!afterType.startsWith("upload/")) return;
        String path = afterType.substring("upload/".length()).replaceFirst("^v\\d+/", "");
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int dot = path.lastIndexOf('.');
        if (dot > path.lastIndexOf('/')) path = path.substring(0, dot);
        String publicId = URLDecoder.decode(path, StandardCharsets.UTF_8);
        if (!publicId.startsWith("mibyll/")) return;                     // only ever delete our own uploads

        long timestamp = Instant.now().getEpochSecond();
        String signature = sha1Hex("public_id=" + publicId + "&timestamp=" + timestamp + apiSecret);
        String form = "public_id=" + URLEncoder.encode(publicId, StandardCharsets.UTF_8)
                + "&timestamp=" + timestamp
                + "&api_key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8)
                + "&signature=" + signature;
        HttpRequest request = HttpRequest.newBuilder(URI.create(apiBase + "/v1_1/" + cloudName + "/" + resourceType + "/destroy"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() == 200) {
            log.info("Deleted Cloudinary asset: {}", publicId);
        } else {
            log.warn("Cloudinary delete failed for {}: HTTP {}", publicId, response.statusCode());
        }
    }

    // ------------------------------------------------------------------ helpers

    private HttpResponse<String> send(HttpRequest request) throws IOException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while contacting Cloudinary", e);
        }
    }

    private static InputStream openStream(MultipartFile file) {
        try {
            return file.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void addField(StringBuilder sb, String boundary, String name, String value) {
        sb.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"").append(name).append("\"\r\n\r\n")
                .append(value).append("\r\n");
    }

    static String sha1Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String abbreviate(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
