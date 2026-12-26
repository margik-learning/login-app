package demo;

import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

// The same 100 ms wait, written the reactive way: no thread is held while waiting.
@SpringBootApplication
@RestController
public class WaitApp {
    public static void main(String[] args) { SpringApplication.run(WaitApp.class, args); }

    @GetMapping("/wait")
    Mono<String> waitABit() {
        return Mono.delay(Duration.ofMillis(100)).map(x -> "done without holding a thread");
    }

    @GetMapping("/actuator/health")
    Mono<String> health() { return Mono.just("{\"status\":\"UP\"}"); }
}
