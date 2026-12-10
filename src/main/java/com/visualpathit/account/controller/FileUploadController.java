package com.visualpathit.account.controller;

import java.nio.file.*;
import java.security.Principal;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.visualpathit.account.service.UserService;
import com.visualpathit.account.utils.MemcachedUtils;

@Controller
public class FileUploadController {
    private final UserService users;
    public FileUploadController(UserService users) { this.users = users; }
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
            } finally { reader.dispose(); }
        }
        var directory = Path.of(System.getenv().getOrDefault("UPLOAD_DIR", System.getProperty("catalina.home", ".") + "/tmpFiles"));
        Files.createDirectories(directory);
        var name = UUID.randomUUID() + ".png";
        var path = directory.resolve(name);
        ImageIO.write(image, "png", path.toFile());
        var user = users.findByUsername(principal.getName());
        user.setProfileImg(name);
        user.setProfileImgPath(path.toString());
        try { users.update(user); } catch (RuntimeException ex) { Files.deleteIfExists(path); throw ex; }
        MemcachedUtils.invalidate(String.valueOf(user.getId()));
        return "Image uploaded";
    }
}
