package com.session19_bai3.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LogoutAllDevicesRequest {

    private String refreshToken;
}
