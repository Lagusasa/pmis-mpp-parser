package com.pmis.mppparser.service;

import com.pmis.mppparser.dto.*;
import net.sf.mpxj.*;
import net.sf.mpxj.reader.UniversalProjectReader;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class MppParserService {

    public ProjectDto parse(MultipartFile file) throws Exception {
        ProjectFile project = new UniversalProjectReader().read(file.getInputStream());
        ProjectProperties props = project.getProjectProperties();

        AtomicInteger sortCounter = new AtomicInteger(0);

        List<TaskDto> tasks = project.getTasks().stream()
                .filter(t -> t.getName() != null
                        && t.getUniqueID() != null
                        && t.getUniqueID() != 0)
                .map(t -> mapTask(t, sortCounter.getAndIncrement()))
                .collect(Collectors.toList());

        List<ResourceDto> resources = project.getResources().stream()
                .filter(r -> r.getName() != null
                        && r.getUniqueID() != null
                        && r.getUniqueID() != 0)
                .map(this::mapResource)
                .collect(Collectors.toList());

        List<AssignmentDto> assignments = project.getResourceAssignments().stream()
                .filter(a -> a.getTask() != null
                        && a.getResource() != null
                        && a.getTask().getUniqueID() != null
                        && a.getTask().getUniqueID() != 0
                        && a.getResource().getUniqueID() != null
                        && a.getResource().getUniqueID() != 0)
                .map(this::mapAssignment)
                .collect(Collectors.toList());

        List<DependencyDto> dependencies = project.getTasks().stream()
                .filter(t -> t.getPredecessors() != null
                        && t.getUniqueID() != null
                        && t.getUniqueID() != 0)
                .flatMap(t -> t.getPredecessors().stream()
                        .filter(rel -> rel.getTargetTask() != null)
                        .map(rel -> new DependencyDto(
                                rel.getTargetTask().getUniqueID(),
                                t.getUniqueID(),
                                mapRelationType(rel.getType()),
                                (int) Math.round(durationToDays(rel.getLag()))
                        )))
                .collect(Collectors.toList());

        String projectName = props.getName();
        if (projectName == null || projectName.isBlank()) {
            projectName = file.getOriginalFilename();
        }

        return new ProjectDto(
                projectName,
                formatDate(props.getStartDate()),
                formatDate(props.getFinishDate()),
                tasks,
                resources,
                assignments,
                dependencies
        );
    }

    private TaskDto mapTask(Task t, int sortOrder) {
        Task parent = t.getParentTask();
        Integer parentUid = (parent != null
                && parent.getUniqueID() != null
                && parent.getUniqueID() != 0)
                ? parent.getUniqueID() : null;

        boolean isSummary = Boolean.TRUE.equals(t.getSummary());
        boolean isMilestone = Boolean.TRUE.equals(t.getMilestone());

        String wbs = t.getWBS();
        if (wbs == null || wbs.isBlank()) {
            wbs = t.getOutlineNumber();
        }
        if (wbs == null || wbs.isBlank()) {
            wbs = String.valueOf(t.getID());
        }

        Number pctNum = t.getPercentageComplete();
        double pct = pctNum != null ? pctNum.doubleValue() : 0.0;

        Number costNum = t.getCost();
        double cost = costNum != null ? costNum.doubleValue() : 0.0;

        Number actualCostNum = t.getActualCost();
        double actualCost = actualCostNum != null ? actualCostNum.doubleValue() : 0.0;

        return new TaskDto(
                t.getUniqueID(),
                t.getName(),
                wbs,
                t.getOutlineLevel() != null ? t.getOutlineLevel() : 1,
                isSummary,
                isMilestone,
                parentUid,
                formatDate(t.getStart()),
                formatDate(t.getFinish()),
                durationToDays(t.getDuration()),
                pct,
                formatDate(t.getBaselineStart()),
                formatDate(t.getBaselineFinish()),
                cost,
                actualCost,
                t.getResourceNames(),
                sortOrder
        );
    }

    private ResourceDto mapResource(Resource r) {
        String type = "labor";
        ResourceType rType = r.getType();
        if (rType == ResourceType.MATERIAL || rType == ResourceType.COST) {
            type = "material";
        }

        double rate = 0;
        Rate standardRate = r.getStandardRate();
        if (standardRate != null) {
            rate = standardRate.getAmount();
            TimeUnit unit = standardRate.getUnits();
            if (unit == TimeUnit.DAYS)    rate = rate / 8.0;
            else if (unit == TimeUnit.WEEKS) rate = rate / 40.0;
            else if (unit == TimeUnit.MINUTES) rate = rate * 60.0;
        }

        Number maxUnitsNum = r.getMaxUnits();
        double maxUnits = maxUnitsNum != null ? maxUnitsNum.doubleValue() * 100.0 : 100.0;

        return new ResourceDto(
                r.getUniqueID(),
                r.getName(),
                type,
                rate,
                maxUnits,
                r.getEmailAddress()
        );
    }

    private AssignmentDto mapAssignment(ResourceAssignment a) {
        Number unitsNum = a.getUnits();
        double units = unitsNum != null ? unitsNum.doubleValue() * 100.0 : 100.0;
        double workHours = durationToDays(a.getWork()) * 8.0;
        Number costNum = a.getCost();
        double cost = costNum != null ? costNum.doubleValue() : 0.0;

        return new AssignmentDto(
                a.getTask().getUniqueID(),
                a.getResource().getUniqueID(),
                units,
                workHours,
                cost
        );
    }

    private String mapRelationType(RelationType type) {
        if (type == null) return "FS";
        return switch (type) {
            case FINISH_FINISH -> "FF";
            case START_START   -> "SS";
            case START_FINISH  -> "SF";
            default            -> "FS";
        };
    }

    private double durationToDays(Duration duration) {
        if (duration == null || duration.getDuration() == 0) return 0;
        return switch (duration.getUnits()) {
            case MINUTES -> duration.getDuration() / 480.0;
            case HOURS   -> duration.getDuration() / 8.0;
            case DAYS    -> duration.getDuration();
            case WEEKS   -> duration.getDuration() * 5.0;
            case MONTHS  -> duration.getDuration() * 22.0;
            default      -> duration.getDuration();
        };
    }

    private String formatDate(Date date) {
        if (date == null) return null;
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
