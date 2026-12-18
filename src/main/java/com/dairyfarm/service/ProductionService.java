package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import java.time.LocalDate;
import java.util.List;

public interface ProductionService {
    ProductionResponse recordProduction(ProductionRequest request);

    List<ProductionResponse> dailyReport(LocalDate start, LocalDate end);
}
