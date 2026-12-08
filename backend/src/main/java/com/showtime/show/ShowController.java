package com.showtime.show;

import com.showtime.show.ShowDtos.SeatMapDto;
import com.showtime.show.ShowDtos.ShowDto;
import java.time.LocalDate;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

/** Public, read-only discovery endpoints. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ShowController {

    private final ShowService shows;
    private final SeatEventBroadcaster broadcaster;

    @GetMapping("/cities")
    public List<String> cities() {
        return shows.cities();
    }

    @GetMapping("/shows")
    public List<ShowDto> search(@RequestParam Long movieId,
                                @RequestParam String city,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return shows.search(movieId, city, date);
    }

    @GetMapping("/shows/{id}/seats")
    public SeatMapDto seatMap(@PathVariable Long id) {
        return shows.seatMap(id);
    }

    /** Live seat changes for an open seat map (Server-Sent Events). */
    @GetMapping(value = "/shows/{id}/seats/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter seatStream(@PathVariable Long id) {
        return broadcaster.subscribe(id);
    }
}
