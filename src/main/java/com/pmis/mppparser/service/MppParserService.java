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
                .filter(t -> t.getName() != null && t.getUniqueID() != null && t.getUniqueID() != 0)
                .map(t -> mapTask(t, sortCounter.getAndIncrement()))
                .collect(Collectors.toList());

        List<ResourceDto> resources = project.getResources().stream()
                .filter(r -> r.getName() != null && r.getUniqueID() != null && r.getUniqueID() != 0)
                .map(this::mapResource)
                .collect(Collectors.toList());

        List<AssignmentDto> assignments = project.getResourceAssignments().stream()
                .filter(a -> a.getTask() != null && a.getResource() != null
                        && a.getTask().getUniqueID() != 0 && a.getResource().getUniqueID() != 0)
                .map(this::mapAssignment)
                .collect(Collectors.toList());

        List<DependencyDto> dependencies = project.getTasks().stream()
                .filter(t -> t.getPredecessors() != null && t.getUniqueID() != null && t.getUniqueID() != 0)
                .flatMap(t -> t.getPredecessors().stream()
                        .filter(rel -> rel.getTargetTask() != null)
                        .map(rel -> new DependencyDto(
                                rel.getTargetTask().getUniqueID(),
                                t.getUniqueID(),
                                mapRelationType(rel.getType()),
                                (int) Math.round(durationToDays(rel.getLag()))
                        )))
                .collect(Collectors.toList());

        return new ProjectDto(
                props.getName() != null ? props.getName() : file.getOriginalFilename(),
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
        Integer parentUid = (parent != null && parent.getUniqueID() != null && parent.getUniqueID() != 0)
                ? parent.getUniqueID() : null;

        boolean isSummary = Boolean.TRUE.equals(t.getSummary());
        boolean isMilestone = Boolean.TRUE.equals(t.getMilestone());

        String wbs = t.getWBS();
        if (wbs == null || wbs.isBlank()) wbs = t.getOutlineNumber();
        if (wbs == null || wbs.isBlank()) wbs = String.valueOf(t.getID());

        double pct = t.getPercentageComplete() != null ? t.getPercentageComplete().doubleValue() : 0.0;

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
                t.getCost() != null ? t.getCost().doubleValue() : 0.0,
                t.getActualCost() != null ? t.getActualCost().doubleValue() : 0.0,
                t.getResourceNames(),
                sortOrder
        );
    }

    private ResourceDto mapResource(Resource r) {
        String type = "labor";
        if (r.getType() != null) {
            type = switch (r.getType()) {
                case MATERIAL -> "material";
                case COST -> "material";
                default -> "labor";
            };
        }

        double rate = 0;
        if (r.getStandardRate() != null) {
            Rate standardRate = r.getStandardRate();
            rate = standardRate.getAmount();
            if (standardRate.getUnits() == TimeUnit.DAYS) rate = rate / 8.0;
            else if (standardRate.getUnits() == TimeUnit.WEEKS) rate = rate / 40.0;
            else if (standardRate.getUnits() == TimeUnit.MINUTES) rate = rate * 60.0;
        }

        double maxUnits = r.getMaxUnits() != null ? r.getMaxUnits() * 100.0 : 100.0;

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
        double units = a.getUnits() != null ? a.getUnits() * 100.0 : 100.0;
        double workHours = durationToDays(a.getWork()) * 8.0;
        double cost = a.getCost() != null ? a.getCost().doubleValue() : 0.0;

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
            case START_START -> "SS";
            case START_FINISH -> "SF";
            default -> "FS";
        };
    }

    private double durationToDays(Duration duration) {
        if (duration == null || duration.getDuration() == 0) return 0;
        return switch (duration.getUnits()) {
            case MINUTES -> duration.getDuration() / 480.0;
            case HOURS -> duration.getDuration() / 8.0;
            case DAYS -> duration.getDuration();
            case WEEKS -> duration.getDuration() * 5.0;
            case MONTHS -> duration.getDuration() * 22.0;
            default -> duration.getDuration();
        };
    }

    private String formatDate(Date date) {
        if (date == null) return null;
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
