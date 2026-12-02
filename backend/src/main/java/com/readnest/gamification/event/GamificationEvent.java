package com.readnest.gamification.event;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class GamificationEvent {
    private final UUID studentId;
    private final List<String> newlyEarnedBadgeCodes = new ArrayList<>();

    public GamificationEvent(UUID studentId) {
        this.studentId = studentId;
    }

    public UUID studentId() {
        return studentId;
    }

    public List<String> newlyEarnedBadgeCodes() {
        return List.copyOf(newlyEarnedBadgeCodes);
    }

    public void addNewlyEarnedBadge(String code) {
        newlyEarnedBadgeCodes.add(code);
    }
}
