package com.example.PdfGeneration.domain.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Header {

    @JsonProperty("customerName")
    private String customerName;

    @JsonProperty("accountNumber")
    private String accountNumber;

    @JsonProperty("iban")
    private String iban;

    @JsonProperty("statementPeriod")
    private String statementPeriod;

    @JsonProperty("relationshipManager")
    private String relationshipManager; // only for private segment

    @JsonProperty("branchName")
    private String branchName;
}
