package com.dairyfarm.controller;

import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Invoice APIs")
public class InvoiceController {
    @Autowired private InvoiceService invoiceService;

    @Operation(summary = "Download an invoice as order owner or admin")
    @GetMapping(value = "/{id}/invoice", produces = "application/pdf")
    public ResponseEntity<byte[]> downloadInvoice(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"invoice-" + id + ".pdf\"")
                .body(invoiceService.downloadInvoice(id));
    }
}
