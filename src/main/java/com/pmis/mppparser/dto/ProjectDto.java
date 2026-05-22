package com.pmis.mppparser.dto;

import java.util.List;

public record ProjectDto(
    String projectName,
    String startDate,
    String finishDate,
    List<TaskDto> tasks,
    List<ResourceDto> resources,
    List<AssignmentDto> assignments,
    List<DependencyDto> dependencies
) {}
