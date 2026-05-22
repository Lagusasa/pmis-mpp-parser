package com.pmis.mppparser.dto;

public record AssignmentDto(
    int taskUid,
    int resourceUid,
    double units,
    double workHours,
    double cost
) {}
