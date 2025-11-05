package com.example.PdfGeneration.adapter.api.service;

import org.springframework.stereotype.Service;


import org.springframework.stereotype.Service;

@Service
public class StatementService {

    private final PdfGenerator pdfGenerator;

    public StatementService(PdfGenerator pdfGenerator) {
        this.pdfGenerator = pdfGenerator;
    }

    public byte[] generatePdf(String segmentName) {
        if (segmentName == null || segmentName.isBlank()) segmentName = "Retail";
        return pdfGenerator.generate(segmentName);
    }
}

