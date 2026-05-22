package com.pmis.mppparser.dto;

public record DependencyDto(
    int predecessorUid,
    int successorUid,
    String type,
    int lagDays
) {}
