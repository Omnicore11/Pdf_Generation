package com.example.PdfGeneration.adapter.api.controller;



import com.example.PdfGeneration.adapter.api.service.StatementService;
import com.example.PdfGeneration.domain.model.dto.AccountStatementRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/statement")
public class StatementController {

    private final StatementService statementService;

    public StatementController(StatementService statementService) {
        this.statementService = statementService;
    }

    @PostMapping("/generate")
    public ResponseEntity<byte[]> generate(@RequestBody AccountStatementRequest request) {
        String segment = (request.getRequestInfo() != null && request.getRequestInfo().getSegmentName() != null)
                ? request.getRequestInfo().getSegmentName()
                : "Retail"; // default

        String fieldType = (request.getRequestInfo() != null && request.getRequestInfo().getFieldType() != null)
                ? request.getRequestInfo().getFieldType()
                : "PDF";

        if (!"PDF".equalsIgnoreCase(fieldType)) {
            return ResponseEntity.badRequest().body(null);
        }

        byte[] pdf = statementService.generatePdf(segment);

        String filename = "AccountStatement-" + segment + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
