package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/production")
@Tag(name = "Production APIs")
public class ProductionController {
    @Autowired private ProductionService productionService;

    @Operation(summary = "Record or correct daily milk production and waste in litres")
    @PostMapping
    public ResponseEntity<ProductionResponse> recordProduction(
            @Valid @RequestBody ProductionRequest request) {
        return ResponseEntity.ok(productionService.recordProduction(request));
    }

    @Operation(summary = "View production by day, defaulting to today")
    @GetMapping
    public ResponseEntity<List<ProductionResponse>> dailyReport(
            @RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end) {
        return ResponseEntity.ok(productionService.dailyReport(start, end));
    }
}
