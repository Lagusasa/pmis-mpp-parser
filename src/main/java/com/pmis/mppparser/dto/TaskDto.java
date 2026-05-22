package com.pmis.mppparser.dto;

public record TaskDto(
    int uid,
    String name,
    String wbsCode,
    int outlineLevel,
    boolean isSummary,
    boolean isMilestone,
    Integer parentUid,
    String plannedStart,
    String plannedFinish,
    double durationDays,
    double percentComplete,
    String baselineStart,
    String baselineFinish,
    double budgetCost,
    double actualCost,
    String responsible,
    int sortOrder
) {}
