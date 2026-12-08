package com.showtime.show;

import com.showtime.show.SeatEventBroadcaster.SeatUpdate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class SeatEventListener {

    private final SeatEventBroadcaster broadcaster;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSeatsChanged(SeatsChangedEvent event) {
        broadcaster.publish(event.showId(), new SeatUpdate(event.changes(), event.changes() == null));
    }
}
