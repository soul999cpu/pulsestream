package io.github.soul999cpu.pulsestream;

import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class PlayController {
    private final PlayService service;
    private final String mode;

    PlayController(PlayService service, Environment environment) {
        this.service = service;
        this.mode = environment.matchesProfiles("stack") ? "stack" : "demo";
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "up", "mode", mode);
    }

    @PostMapping("/plays")
    ResponseEntity<PlayService.Receipt> submit(@RequestBody PlayEvent event) {
        PlayService.Receipt receipt = service.submit(event);
        HttpStatus status = receipt.offset() == null ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(receipt);
    }

    @GetMapping("/stats")
    ResponseEntity<SongStats> stats(@RequestParam String songName) {
        PlayEvent.requireText("songName", songName);
        return ResponseEntity.of(service.statsFor(songName));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> invalidJson() {
        return ResponseEntity.badRequest().body(Map.of("error",
                "Send a JSON object with songName, playId and listenerId as nonblank strings."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalid(IllegalArgumentException ex) {
        HttpStatus status = ex instanceof PlayConflict ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({DataAccessException.class, org.springframework.kafka.KafkaException.class,
            org.apache.kafka.common.KafkaException.class})
    ResponseEntity<Map<String, String>> dependencyUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", "Service temporarily unavailable. Retry using the same playId."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> unavailable(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", ex.getReason()));
    }
}
