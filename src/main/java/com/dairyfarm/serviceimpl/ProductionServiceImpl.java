package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ProductionServiceImpl implements ProductionService {
    @Autowired private MilkProductionRepository records;

    @Autowired private Clock clock;

    @Override
    public ProductionResponse recordProduction(ProductionRequest request) {
        LocalDate date = request.getProductionDate();
        if (date.isAfter(LocalDate.now(clock)))
            throw new ApiException("Production cannot be in the future");
        MilkProduction day = records.findByProductionDate(date).orElseGet(MilkProduction::new);
        day.setProductionDate(date);
        day.setCowMilkLitres(request.getCowMilkLitres());
        day.setBuffaloMilkLitres(request.getBuffaloMilkLitres());
        day.setWastedLitres(request.getWastedLitres());
        if (net(day).signum() < 0) throw new ApiException("Waste exceeds production");
        return response(records.save(day));
    }

    @Override
    public List<ProductionResponse> dailyReport(LocalDate start, LocalDate end) {
        if (start == null) start = LocalDate.now(clock);
        if (end == null) end = start;
        if (start.isAfter(end)) throw new ApiException("Start date must be on or before end date");
        List<ProductionResponse> result = new ArrayList<>();
        for (MilkProduction day :
                records.findByProductionDateBetweenOrderByProductionDateDesc(start, end))
            result.add(response(day));
        return result;
    }

    private BigDecimal net(MilkProduction day) {
        return day.getCowMilkLitres()
                .add(day.getBuffaloMilkLitres())
                .subtract(day.getWastedLitres());
    }

    private ProductionResponse response(MilkProduction d) {
        return new ProductionResponse(
                d.getProductionId(),
                d.getProductionDate(),
                d.getCowMilkLitres(),
                d.getBuffaloMilkLitres(),
                d.getWastedLitres(),
                net(d));
    }
}
