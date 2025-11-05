package com.example.PdfGeneration.domain.model.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class DeviceInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private String deviceId;
    private String deviceName;
    private String ipAddress;
    private String vendorId;
    private String osVersion;
    private String osType;
    private String appVersion;
    private String endToEndId;
    private String newDeviceId;
    private String deviceFlag;
    private String devicePlatform;
    private String deviceModel;
    private String deviceType;


}