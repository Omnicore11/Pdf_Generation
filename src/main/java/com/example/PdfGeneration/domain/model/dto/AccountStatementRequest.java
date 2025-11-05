package com.example.PdfGeneration.domain.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccountStatementRequest {

    @JsonProperty("requestInfo")
    @Valid
    @NotNull(message = "requestInfo is mandatory")
    private RequestInfo requestInfo;

    @JsonProperty("deviceInfo")
    @Valid
    @NotNull(message = "deviceInfo is mandatory")
    private DeviceInfo deviceInfo;
}
