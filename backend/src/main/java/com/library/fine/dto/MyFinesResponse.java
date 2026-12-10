package com.library.fine.dto;

import java.math.BigDecimal;
import java.util.List;

public record MyFinesResponse(
        BigDecimal outstandingBalance, boolean blocked, List<FineResponse> fines) {}
