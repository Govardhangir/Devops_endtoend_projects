package com.visualpathit.account.serviceTest;

import com.visualpathit.account.service.SecurityServiceImpl;
import org.junit.jupiter.api.*;
import org.mockito.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class SecuritySessionTest {
    @Mock private AuthenticationManager manager;
    @InjectMocks private SecurityServiceImpl service;
    private AutoCloseable mocks;
    @BeforeEach public void setup() { mocks = MockitoAnnotations.openMocks(this); }
    @AfterEach public void cleanup() throws Exception {
        SecurityContextHolder.clearContext(); RequestContextHolder.resetRequestAttributes(); mocks.close();
    }
    @Test public void rejectedCredentialsCannotAuthenticateTheSession() {
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("Rejected"));
        assertThrows(BadCredentialsException.class, () -> service.autologin("testuser", "test-input"));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
    @Test public void successfulAuthenticationIsSavedInTheHttpSession() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));
        var authenticated = UsernamePasswordAuthenticationToken.authenticated("testuser", null, java.util.List.of());
        when(manager.authenticate(any())).thenReturn(authenticated);
        assertTrue(service.autologin("testuser", "test-input"));
        assertSame(authenticated, SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(request.getSession().getAttribute("SPRING_SECURITY_CONTEXT"));
    }
}
