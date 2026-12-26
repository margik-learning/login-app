package demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// One endpoint that waits 100 ms, the way a request waits for a slow database or another service.
// Run it with platform threads (the default) or with -Dspring.threads.virtual.enabled=true.
@SpringBootApplication
@RestController
public class WaitApp {
    public static void main(String[] args) { SpringApplication.run(WaitApp.class, args); }

    @GetMapping("/wait")
    String waitABit() throws InterruptedException {
        Thread.sleep(100);                       // the thread does nothing while it waits
        return "done on " + (Thread.currentThread().isVirtual() ? "a virtual thread" : "a platform thread");
    }

    @GetMapping("/actuator/health")
    String health() { return "{\"status\":\"UP\"}"; }
}
