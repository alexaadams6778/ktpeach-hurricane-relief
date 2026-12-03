package com.model;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Categories derived from residents' support needs. Only some require a volunteer skill. */
public enum RequestCategory {
    TRANSPORTATION("Transportation", "Ride to a shelter", Skill.TRANSPORTATION),
    MEDICAL("Medical", "Medical staff", Skill.MEDICAL),
    SUPPLIES("Supplies", "Supplies delivery", null),
    SHELTER("Shelter", "Find a shelter", null);

    public final String label;
    final Skill requiredSkill;
    private final String supportNeed;

    RequestCategory(String label, String supportNeed, Skill requiredSkill) {
        this.label = label;
        this.supportNeed = supportNeed;
        this.requiredSkill = requiredSkill;
    }

    public static List<RequestCategory> fromSupportNeeds(Collection<String> selectedNeeds) {
        return Stream.of(values()).filter(category -> selectedNeeds.contains(category.supportNeed))
                .collect(Collectors.toList());
    }
}
