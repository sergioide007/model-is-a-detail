package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.application.RuntimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
class RuntimeController {

    private final RuntimeService runtime;
    private final RuntimeProperties properties;

    RuntimeController(RuntimeService runtime, RuntimeProperties properties) {
        this.runtime = runtime;
        this.properties = properties;
    }

    @GetMapping("/runtime/memory")
    @Operation(summary = "Memory of this instance now",
            description = "Role operations. Heap and non-heap as the JVM accounts them, the processors and memory "
                    + "the JVM believes it has, and the cgroup usage and limit when it runs in a container")
    @ApiResponse(responseCode = "200", description = "One reading of this instance")
    MemoryReport memory() {
        return MemoryReport.of(runtime.current());
    }

    @GetMapping(path = "/runtime/memory/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Follow memory live",
            description = "Role operations. Server-Sent Events: one 'memory' event per runtime.stream-every, "
                    + "for the seconds asked, capped by runtime.longest-stream")
    @ApiResponse(responseCode = "200", description = "One reading per interval",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = MemoryReport.class)))
    Flux<ServerSentEvent<MemoryReport>> stream(@Parameter(description = "How long to follow")
            @RequestParam(name = "seconds", defaultValue = "10") long seconds) {
        Duration length = Duration.ofSeconds(Math.clamp(seconds, 1, properties.longestStream().toSeconds()));
        return Flux.interval(Duration.ZERO, properties.streamEvery()).onBackpressureDrop().take(length)
                .map(_ -> ServerSentEvent.builder(MemoryReport.of(runtime.current())).event("memory").build());
    }
}
