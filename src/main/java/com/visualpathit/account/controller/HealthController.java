package com.visualpathit.account.controller;

import javax.sql.DataSource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    private final DataSource dataSource;
    public HealthController(DataSource dataSource) { this.dataSource = dataSource; }

    @GetMapping("/health/live")
    public String live() { return "UP"; }

    @GetMapping("/health/ready")
    public ResponseEntity<String> ready() {
        try (var connection = dataSource.getConnection()) {
            return connection.isValid(2) ? ResponseEntity.ok("UP") : ResponseEntity.status(503).body("DOWN");
        } catch (Exception ex) { return ResponseEntity.status(503).body("DOWN"); }
    }
}
