package com.visualpathit.account;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class GlobalExceptionHandler {

    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND)
    @ExceptionHandler(UserNotFoundException.class)
    public String handleUserNotFoundException(UserNotFoundException ex, HttpServletRequest request) {
        request.setAttribute("errorMessage", ex.getMessage());
        return "forward:/WEB-INF/views/error/404.jsp";
    }

    @ExceptionHandler(BadCredentialsException.class)
    public String handleBadCredentialsException(BadCredentialsException ex, HttpServletRequest request) {
        request.setAttribute("errorMessage", "Invalid username or password.");
        return "forward:/WEB-INF/views/error/500.jsp"; // You can choose a different page for BadCredentialsException if preferred
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<String> forbidden(Exception ex) {
        return org.springframework.http.ResponseEntity.status(403).body("Access denied");
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<String> status(org.springframework.web.server.ResponseStatusException ex) {
        return org.springframework.http.ResponseEntity.status(ex.getStatusCode()).body("Request rejected");
    }

    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    public String handleGenericException(Exception ex, HttpServletRequest request) {
        org.slf4j.LoggerFactory.getLogger(getClass()).error("Request failed", ex);
        request.setAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
        return "forward:/WEB-INF/views/error/500.jsp";
    }
}
