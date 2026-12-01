package com.moneyhad.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfileUpdateRequest {
    private String name;
    private Double monthlyIncome;
    private String financialGoal;
    private String riskAppetite;
}
