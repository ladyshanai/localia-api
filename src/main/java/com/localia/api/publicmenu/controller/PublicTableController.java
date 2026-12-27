package com.localia.api.publicmenu.controller;

import com.localia.api.publicmenu.dto.PublicTableResponse;
import com.localia.api.publicmenu.service.PublicMenuService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lo primero que se consulta al escanear el QR de una mesa. */
@RestController
@RequestMapping("/api/public/tables/{code}")
public class PublicTableController {

    private final PublicMenuService publicMenuService;

    public PublicTableController(PublicMenuService publicMenuService) {
        this.publicMenuService = publicMenuService;
    }

    @GetMapping
    public ResponseEntity<PublicTableResponse> getTable(@PathVariable String code) {
        return ResponseEntity.ok(publicMenuService.getTable(code));
    }
}
