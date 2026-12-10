package com.visualpathit.account.serviceTest;

import com.visualpathit.account.model.*;
import com.visualpathit.account.repository.*;
import com.visualpathit.account.service.UserServiceImpl;
import org.junit.jupiter.api.*;
import org.mockito.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class UserServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private BCryptPasswordEncoder encoder;
    @InjectMocks private UserServiceImpl service;
    private AutoCloseable mocks;
    @BeforeEach public void setup() { mocks = MockitoAnnotations.openMocks(this); }
    @AfterEach public void cleanup() throws Exception { mocks.close(); }

    @Test public void profileUpdateDoesNotEncodeAnExistingHashOrChangeRoles() {
        var user = new User(); user.setPassword("existing-test-hash");
        service.update(user);
        assertEquals("existing-test-hash", user.getPassword());
        verifyNoInteractions(encoder, roleRepository);
        verify(userRepository).save(user);
    }
    @Test public void registrationAssignsOnlyTheUserRole() {
        var role = new Role(); role.setName("ROLE_USER");
        var user = new User(); user.setPassword("test-input");
        when(roleRepository.findByName("ROLE_USER")).thenReturn(role);
        when(encoder.encode("test-input")).thenReturn("test-hash");
        service.save(user);
        assertEquals(java.util.Set.of(role), user.getRoles());
        assertEquals("test-hash", user.getPassword());
        verify(roleRepository, never()).findAll();
    }
}
