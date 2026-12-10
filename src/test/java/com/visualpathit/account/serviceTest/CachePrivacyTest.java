package com.visualpathit.account.serviceTest;
import com.visualpathit.account.model.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

public class CachePrivacyTest {
    @Test public void cachedJsonExcludesCredentialsAndRoleGraphs() {
        var user = new User(); user.setUsername("testuser");
        user.setPassword("test-only-hash"); user.setPasswordConfirm("test-only-confirmation");
        var role = new Role(); role.setName("ROLE_ADMIN"); user.setRoles(java.util.Set.of(role));
        String json = JsonMapper.builder().build().writeValueAsString(user);
        assertFalse(json.contains("password")); assertFalse(json.contains("ROLE_ADMIN"));
        assertTrue(json.contains("testuser"));
    }
}
