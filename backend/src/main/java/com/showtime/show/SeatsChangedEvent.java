package com.showtime.show;

import java.util.List;

/** Published inside a transaction; delivered to browsers only after that transaction commits. */
public record SeatsChangedEvent(Long showId, List<SeatChange> changes) {

    public record SeatChange(Long id, SeatStatus status) {}

    /** Used by the sweeper, where individual seats are not known: tells clients to reload the map. */
    public static SeatsChangedEvent refresh(Long showId) {
        return new SeatsChangedEvent(showId, null);
    }
}
