package online.shop.Controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class FileController {
    private final Path uploadDir;

    // ✅ ALLOWLIST OF SAFE EXTENSIONS
    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(
            "jpg", "jpeg", "png", "webp", "gif", "mp4", "webm"
    );

    public FileController(@Value("${app.upload.dir:uploads}") String dir) throws IOException {
        this.uploadDir = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadDir);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Empty file"));
        }

        String original = file.getOriginalFilename();
        if (original == null || !original.contains(".")) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid file name"));
        }

        // ✅ VALIDATE EXTENSION
        String ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            return ResponseEntity.badRequest().body(Map.of("message", "File type not allowed. Only images and videos are permitted."));
        }

        // ✅ SERVER-GENERATED FILENAME (Prevents Path Traversal)
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

        String base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        String url = base + "/uploads/" + filename;

        return ResponseEntity.ok(Map.of("url", url, "filename", filename));
    }
}
