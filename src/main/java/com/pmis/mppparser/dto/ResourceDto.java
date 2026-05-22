package com.pmis.mppparser.dto;

public record ResourceDto(
    int uid,
    String name,
    String resourceType,
    double ratePerHour,
    double maxUnits,
    String email
) {}
