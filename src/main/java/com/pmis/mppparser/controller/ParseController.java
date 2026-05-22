package com.pmis.mppparser.controller;

import com.pmis.mppparser.dto.ProjectDto;
import com.pmis.mppparser.service.MppParserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class ParseController {

    private final MppParserService parserService;

    public ParseController(MppParserService parserService) {
        this.parserService = parserService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok", "service", "mpp-parser"));
    }

    @PostMapping("/parse")
    public ResponseEntity<?> parse(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No se recibió ningún archivo"));
        }

        String filename = file.getOriginalFilename();
        if (filename == null || (!filename.toLowerCase().endsWith(".mpp")
                && !filename.toLowerCase().endsWith(".xml")
                && !filename.toLowerCase().endsWith(".mpx")
                && !filename.toLowerCase().endsWith(".xer"))) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Formato no soportado. Use .mpp, .xml (MSPDI), .mpx o .xer (Primavera)"));
        }

        try {
            ProjectDto result = parserService.parse(file);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.unprocessableEntity()
                    .body(Map.of("error", "Error al parsear el archivo: " + e.getMessage()));
        }
    }
}
