package com.visualpathit.account.controller;

import java.nio.file.*;
import java.security.Principal;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.visualpathit.account.service.UserService;
import com.visualpathit.account.utils.MemcachedUtils;

@Controller
public class FileUploadController {
    private static final Pattern SAFE_PNG_NAME =
        Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.png$");

    private final UserService users;
    private final Path configuredUploadDir;

    @Autowired
    public FileUploadController(UserService users) {
        this(users, null);
    }

    FileUploadController(UserService users, Path configuredUploadDir) {
        this.users = users;
        this.configuredUploadDir = configuredUploadDir;
    }

    Path resolveUploadDirectory() {
        if (configuredUploadDir != null) {
            return configuredUploadDir.toAbsolutePath().normalize();
        }
        String envDir = System.getenv("UPLOAD_DIR");
        String dir = (envDir != null && !envDir.isBlank())
            ? envDir
            : System.getProperty("catalina.home", ".") + "/tmpFiles";
        return Path.of(dir).toAbsolutePath().normalize();
    }

    @GetMapping("/upload")
    public String upload() { return "upload"; }

    @PostMapping("/uploadFile")
    @ResponseBody
    public String uploadFileHandler(@RequestParam("file") MultipartFile file, Principal principal) throws Exception {
        if (file.isEmpty() || file.getSize() > 131072) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be at most 128 KiB");
        java.awt.image.BufferedImage image;
        try (var stream = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 16000000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image dimensions too large");
                image = reader.read(0);
                if (image == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image");
            } finally { reader.dispose(); }
        }
        var directory = resolveUploadDirectory();
        Files.createDirectories(directory);
        var name = UUID.randomUUID() + ".png";
        var path = directory.resolve(name).normalize();
        if (!path.startsWith(directory)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid upload path");
        ImageIO.write(image, "png", path.toFile());
        var user = users.findByUsername(principal.getName());
        if (user == null) {
            Files.deleteIfExists(path);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        user.setProfileImg(name);
        user.setProfileImgPath(path.toString());
        try { users.update(user); } catch (RuntimeException ex) { Files.deleteIfExists(path); throw ex; }
        MemcachedUtils.invalidate(String.valueOf(user.getId()));
        return "Image uploaded: " + name;
    }

    @GetMapping("/uploads/{filename:.+}")
    public ResponseEntity<Resource> getUploadedFile(@PathVariable("filename") String filename, Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (filename == null || !SAFE_PNG_NAME.matcher(filename).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filename");
        }
        var user = users.findByUsername(principal.getName());
        if (user == null || !filename.equals(user.getProfileImg())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        var directory = resolveUploadDirectory();
        var path = directory.resolve(filename).normalize();
        if (!path.startsWith(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid path");
        }
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found");
        }
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
            .body(new FileSystemResource(path));
    }
}
