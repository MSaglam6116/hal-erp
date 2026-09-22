package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.application.port.HksQueryGateway.ValuePresence;

import java.math.BigDecimal;

public record HksQueryValueResponse(ValuePresence presence, String lexicalValue, BigDecimal decimalValue) {}
