package com.controllers;
import com.model.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
/** Shared display wording; the request itself remains in the model. */
final class RequestDisplayController {
    private RequestDisplayController() { }
    static String id(HelpRequest r) { return r.getRequestID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT); }
    static String categories(HelpRequest r) {
        return r.getCategories().stream().map(category -> category.label).collect(Collectors.joining(" · "));
    }
    static String support(HelpRequest r) {
        Stream<String> categories = r.getCategories().isEmpty()
                ? Stream.ofNullable(r.getTopic()) : r.getCategories().stream().map(category -> category.label);
        String text = Stream.concat(categories, r.getNeededSkills().stream().map(skill -> skill.label))
                .distinct().collect(Collectors.joining(" · "));
        if (r.requiresMedicalStaff()) text += (text.isEmpty() ? "" : " · ") + "Medical staff";
        if (r.requiresCertification()) text += (text.isEmpty() ? "" : " · ") + "Certified volunteer";
        return text.isEmpty() ? "General support" : text;
    }
    static String group(HelpRequest r) {
        return r.getNumberOfPeople() + (r.getNumberOfPeople() == 1 ? " person" : " people")
                + " · " + r.getNumberOfPets() + (r.getNumberOfPets() == 1 ? " pet" : " pets");
    }
    static String stage(HelpRequest r) {
        switch (r.getStatus()) {
            case OPEN: return "Finding a volunteer";
            case ASSIGNED: return "Volunteer assigned";
            case IN_PROGRESS: return "Support on the way";
            case COMPLETE: return "Request complete";
            case CANCELLED: return "Request cancelled";
            default: return "Request received";
        }
    }
    static String area(HelpRequest r) {
        Location l = r.getLocation();
        if (l == null) return "Location not provided";
        return java.util.stream.Stream.of(l.getAddress(), l.getCity(), l.getState(), l.getZipCode())
                .filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(", "));
    }
}
