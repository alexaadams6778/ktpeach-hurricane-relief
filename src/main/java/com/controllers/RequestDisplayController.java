package com.controllers;
import com.model.*;
import java.util.stream.Collectors;
/** Shared display wording; the request itself remains in the model. */
final class RequestDisplayController {
    private RequestDisplayController() { }
    static String id(HelpRequest r) { return r.getRequestID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT); }
    static String support(HelpRequest r) {
        String topic = r.getTopic();
        String text = r.getNeededSkills().stream().map(s -> s.label)
                .filter(label -> !label.equals(topic)).collect(Collectors.joining(" · "));
        if (topic != null) text = topic + (text.isEmpty() ? "" : " · " + text);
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
