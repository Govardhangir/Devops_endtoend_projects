package com.visualpathit.account.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.visualpathit.account.model.User;
import com.visualpathit.account.service.UserService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class FileUploadControllerTest {

    @TempDir
    Path tempDir;

    @Test
    void uploadsAndRetrievesValidPngForOwnerOnly() throws Exception {
        UserService users = mock(UserService.class);
        var user = new User();
        user.setId(7L);
        user.setUsername("alice");
        when(users.findByUsername("alice")).thenReturn(user);

        var controller = new FileUploadController(users, tempDir);
        Principal principal = () -> "alice";

        byte[] png = samplePng();
        var multipart = new MockMultipartFile("file", "avatar.png", "image/png", png);

        String response = controller.uploadFileHandler(multipart, principal);
        assertTrue(response.startsWith("Image uploaded: "));
        String filename = response.substring("Image uploaded: ".length()).trim();
        assertTrue(Files.isRegularFile(tempDir.resolve(filename)));
        assertEquals(filename, user.getProfileImg());
        verify(users).update(user);

        var downloaded = controller.getUploadedFile(filename, principal);
        assertEquals(HttpStatus.OK, downloaded.getStatusCode());
        assertEquals("nosniff", downloaded.getHeaders().getFirst("X-Content-Type-Options"));
        assertNotNull(downloaded.getBody());
        assertTrue(downloaded.getBody().contentLength() > 0);

        User other = new User();
        other.setId(8L);
        other.setUsername("bob");
        other.setProfileImg(UUID.randomUUID() + ".png");
        when(users.findByUsername("bob")).thenReturn(other);
        var forbidden = assertThrows(ResponseStatusException.class,
            () -> controller.getUploadedFile(filename, () -> "bob"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
    }

    @Test
    void rejectsInvalidImageOversizedUploadAndPathTraversal() {
        UserService users = mock(UserService.class);
        var controller = new FileUploadController(users, tempDir);
        Principal principal = () -> "alice";

        var badFile = new MockMultipartFile("file", "bad.png", "image/png", "not-an-image".getBytes(StandardCharsets.UTF_8));
        assertEquals(HttpStatus.BAD_REQUEST,
            assertThrows(ResponseStatusException.class, () -> controller.uploadFileHandler(badFile, principal)).getStatusCode());

        var oversized = new MockMultipartFile("file", "big.png", "image/png", new byte[131073]);
        assertEquals(HttpStatus.BAD_REQUEST,
            assertThrows(ResponseStatusException.class, () -> controller.uploadFileHandler(oversized, principal)).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST,
            assertThrows(ResponseStatusException.class, () -> controller.getUploadedFile("../etc/passwd", principal)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
            assertThrows(ResponseStatusException.class, () -> controller.getUploadedFile("not-a-uuid.txt", principal)).getStatusCode());
    }

    private static byte[] samplePng() throws Exception {
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}

