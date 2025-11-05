package com.example.PdfGeneration.domain.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccountStatementData {

    @JsonProperty("header")
    private Header header;

    @JsonProperty("transactions")
    private List<Transaction> transactions;

    @JsonProperty("footer")
    private Footer footer;
}
