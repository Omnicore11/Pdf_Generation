package com.example.PdfGeneration.domain.model.dto;


import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Footer {

    @JsonProperty("generatedOn")
    private String generatedOn;

    @JsonProperty("disclaimer")
    private String disclaimer;

    @JsonProperty("contactInfo")
    private String contactInfo;
}
