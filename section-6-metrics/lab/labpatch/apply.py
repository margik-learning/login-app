"""Turns a copy of the login app's backend into the section 6 lab copy. build.sh runs it. Usage: python3 apply.py <backend-dir>
Every change is marked SECTION 6 LAB."""
import os, re, shutil, sys
B = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))
J = os.path.join(B, 'src/main/java/com/example/loginapp')

def edit(rel, old, new):
    p = os.path.join(B, rel); s = open(p).read()
    assert old in s, (rel, old[:60])
    open(p, 'w').write(s.replace(old, new, 1))

# 1. Prometheus registry
edit('pom.xml', '        <!-- The Postgres driver -->', '''        <!-- SECTION 6 LAB: metrics in Prometheus format at /actuator/prometheus -->
        <dependency>
            <groupId>io.micrometer</groupId>
            <artifactId>micrometer-registry-prometheus</artifactId>
        </dependency>
        <!-- The Postgres driver -->''')
# 2. expose it, with histograms
edit('src/main/resources/application.properties', 'management.endpoints.web.exposure.include=health,info\n',
     '# SECTION 6 LAB: prometheus added to the exposed endpoints\nmanagement.endpoints.web.exposure.include=health,info,prometheus\n'
     '# SECTION 6 LAB: histograms on HTTP timings, so p95 and p99 can be computed\nmanagement.metrics.distribution.percentiles-histogram.http.server.requests=true\n')
# 3. let the local load generator read it
edit('src/main/java/com/example/loginapp/config/SecurityConfig.java',
     '.requestMatchers("/api/auth/**", "/actuator/health/**", "/actuator/info", "/error").permitAll()',
     '.requestMatchers("/api/auth/**", "/actuator/health/**", "/actuator/info", "/error").permitAll()\n'
     '                // SECTION 6 LAB ONLY: lets a local Prometheus or k6 read metrics without logging in. On a public\n'
     '                // address, protect this (a separate private port, a token, or push metrics out instead).\n'
     '                .requestMatchers("/actuator/prometheus").permitAll()')
# 4. the lab package and its table
shutil.copytree(os.path.join(HERE, 'lab'), os.path.join(J, 'lab'), dirs_exist_ok=True)
shutil.copy(os.path.join(HERE, 'V3__lab_login_events.sql'), os.path.join(B, 'src/main/resources/db/migration/'))
# 5. a gauge and an optional clean-up for the failed-login map
edit('src/main/java/com/example/loginapp/auth/LoginAttemptService.java', '    private void prune(', '''    /** SECTION 6 LAB: how many emails the map holds (exported as a gauge by LabMetrics). */
    public int trackedEmails() {
        return failures.size();
    }

    /**
     * SECTION 6 LAB FIX (off unless LAB_LIMITER_CLEANUP=true): every minute, drop emails whose failures are all
     * older than the window. Without this, every email ever tried stays in the map: see the memory topics.
     */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60_000)
    public void cleanUp() {
        if (!"true".equals(System.getenv("LAB_LIMITER_CLEANUP"))) {
            return;
        }
        failures.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                prune(e.getValue());
                return e.getValue().isEmpty();
            }
        });
    }

    private void prune(''')
print('lab copy ready in', B)
