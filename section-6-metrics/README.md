# Section 6: the lab

The lab is a copy of the login app with a few problems built in on purpose, and a database with a million rows. You measure it, find what is slow, and fix it. Projects 2 and 3 use it.

**It runs only on your computer. Never put it online:** its metrics page is open to everyone.

## Start it

You need Java 21, Docker and Python 3. On Windows, use WSL. Stop the login app first, because the lab uses port 8080 too.

```bash
cd section-6-metrics/lab
./build.sh
./start.sh
```

`build.sh` copies the login app into `lab/backend`, adds the lab parts and builds the image. `start.sh` starts everything and creates 2,000 users the first time.

When you see `Ready`, open [http://localhost:8080](http://localhost:8080) and log in as `user1@example.com` with the password `correct horse battery staple`.

## Put load on it

```bash
VUS=1 DUR=30s ./load.sh admin.js
```

`VUS` is the number of pretend users and `DUR` is how long the test runs.

| Script | What the pretend users do |
|---|---|
| `admin.js` | Open the admin page with the 50 newest users |
| `mylogins.js` | Open "my last 10 log-ins" |
| `me.js` | Open their profile |
| `login.js` | Log in, again and again |
| `stuffing.js` | Attack: try wrong passwords for made-up emails |
| `steps.js` | A mix at a fixed speed, set with `RATE=100` instead of `VUS` |

## Change something

Edit the code in `lab/backend`, then run `./build.sh` and `./start.sh` again. The data stays.

These settings go in front of `./start.sh`, for example `CPUS=4 LAB_NPLUSONE=false ./start.sh`:

| Setting | Normal value | What it does |
|---|---|---|
| `CPUS` | `1` | How many CPUs the app gets |
| `MEMORY` | `512m` | How much memory the app gets |
| `JVM_FLAGS` | `-XX:MaxRAMPercentage=75` | Flags for Java |
| `LAB_NPLUSONE` | `true` | `false` makes the admin page use one query |
| `APP_LOGIN_WINDOW` | `15m` | How long wrong passwords are remembered |
| `LAB_LIMITER_CLEANUP` | `false` | `true` turns on a ready-made fix for project 3. Try your own first. |

## Look inside

```bash
docker exec -it lab-pg psql -U loginapp -d loginapp     # the database
docker exec lab-app jcmd 1 GC.class_histogram           # what is in the app's memory
docker logs lab-app                                     # the app's log
```

The metrics are at [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus).

## Stop it

`./stop.sh` removes the lab and its data. Your code in `lab/backend` stays. To start with fresh code too, delete that folder.
