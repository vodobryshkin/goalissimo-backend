package ru.goalissimo.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

final class MatchRefereeRequests {

    private MatchRefereeRequests() {
    }

    static MockHttpServletRequestBuilder assign(long matchId, int profileId) {
        return put("/api/v1/matches/{matchId}/referee", matchId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refereeId\":%d}".formatted(profileId));
    }
}
