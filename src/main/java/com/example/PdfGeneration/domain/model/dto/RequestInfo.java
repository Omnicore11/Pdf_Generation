package com.example.PdfGeneration.domain.model.dto;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RequestInfo {

    @JsonProperty("customerNumber")
    @NotBlank(message = "customerNumber is required")
    private String customerNumber;

    @JsonProperty("accountNumber")
    @NotBlank(message = "accountNumber is required")
    private String accountNumber;

    @JsonProperty("segmentName")
    @NotBlank(message = "segmentName is required")
    private String segmentName;

    @JsonProperty("fieldType")
    private String fieldType;
}
