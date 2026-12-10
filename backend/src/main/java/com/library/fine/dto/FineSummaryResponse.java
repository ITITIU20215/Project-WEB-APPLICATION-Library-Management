package com.library.fine.dto;

import java.math.BigDecimal;

public record FineSummaryResponse(
        BigDecimal outstandingBalance, BigDecimal blockThreshold, boolean blocked) {}
