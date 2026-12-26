# login-app

**You type your email and password, and the site knows you. What happened in between?**

This is a small but real login app. You can sign up, log in, stay logged in, see a private profile page, log out, and reset a forgotten password. It is the app you build in section 1 of the Margik pathway **Complete development**. In sections 2 to 6 you put it online, measure it, package it and run it.

Run it first. Then open the code and see how it works.

**Your route:** [get ready](#step-1-get-ready) → [start the app](#step-2-start-the-app) → [try it](#step-3-try-it) → [check it](#step-4-check-that-everything-works) → [look inside](#step-5-look-inside) → [put it online](#step-6-put-it-online)

---

## Step 1: Get ready

You need two programs. The app downloads everything else by itself.

| Program | Check it in a terminal | You should see |
|---|---|---|
| Java 21 (a JDK) | `java -version` | a first line with `21` |
| Docker Desktop, or Docker Engine on Linux | `docker version` | a **Client** part and a **Server** part |

Only a Client part? Docker is installed but not running. Open Docker Desktop and wait until it says it is running.

Now get the code:

```bash
git clone https://github.com/margik-learning/login-app.git
cd login-app
```

No Git? Use **Code > Download ZIP** on this page, unpack it, and rename the folder `login-app-main` to `login-app`. Then open a terminal in that folder.

## Step 2: Start the app

1. Start the database. The first time, this downloads Postgres.

   ```bash
   docker compose up -d
   ```

2. Start the backend. The first time, this downloads the libraries, so give it a few minutes.

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

   On Windows, use `.\mvnw.cmd spring-boot:run` for the second line.

3. Wait for a line with `Started LoginApplication`. The terminal now looks stuck. That is good: the app is running in it. Leave it open.

4. Open [http://localhost:8080](http://localhost:8080) in your browser.

## Step 3: Try it

1. **Sign up.** The password needs at least 15 characters. A short sentence works well.
2. **Log in** and open your profile. Change your display name.
3. **Log out**, then open [the profile page](http://localhost:8080/profile.html) again. You can't see it any more.
4. **Forget your password.** Ask for a reset link, then look in the terminal where the app runs. No real email is sent: on your laptop, the app writes the link there.

Before you do the next one, guess what will happen: **log in with a wrong password five times, and then with the right one.**

<details>
<summary>Show the answer</summary>

The right password is refused too. After 5 wrong tries, the app blocks that email for 15 minutes, so that nobody can sit there guessing. Restart the app and the block is gone, because it is kept in memory.

</details>

## Step 4: Check that everything works

**The quick check** walks through the app like a browser does. Leave the app running, open a second terminal in the `login-app` folder, and run:

```bash
bash scripts/smoke-test.sh
```

The last line should be `All steps passed.` On Windows, run it in Git Bash.

**The tests** check the rules one by one. They start their own database, so Docker must be running:

```bash
cd backend
./mvnw test
```

You should see `Tests run: 16, Failures: 0, Errors: 0`.

**To stop:** press Ctrl+C in the app's terminal, then run `docker compose down` in the `login-app` folder. Your users are kept. With `docker compose down -v` they are deleted too.

## Step 5: Look inside

```mermaid
flowchart LR
  B["Browser<br/>frontend/"] -->|"email and password"| S["Spring Boot app<br/>backend/"]
  S -->|"find the user"| D[("Postgres")]
  D -->|"password hash"| S
  S -->|"session cookie"| B
```

The browser sends your email and password to the backend. The backend gets your user from the database and compares the password with the stored **hash**, a scrambled form that can't be turned back into the password. If they match, the browser gets a **session cookie**. It sends that cookie with every next request, and that is how the site knows you.

| Folder or file | What is in it |
|---|---|
| `frontend/` | The pages: plain HTML, CSS and JavaScript, with no build step |
| `backend/` | The app: Java 21, Spring Boot 4.2, Spring Security |
| `backend/src/main/resources/db/migration/` | The tables, created when the app starts |
| `docker-compose.yml` | The Postgres 17 database for your laptop |
| `scripts/smoke-test.sh` | The quick check from step 4 |
| `DEPLOY-CONTRACT.md` | Every setting and every API address |

Inside `backend/src/main/java/com/example/loginapp/`, each folder is one job:

| Folder | Its job |
|---|---|
| `config/` | The security rules. **Start reading here**, with `SecurityConfig.java`. |
| `auth/` | Sign up, log in, and the limit on wrong passwords |
| `user/` | The user and how it is stored |
| `me/` | The private profile |
| `reset/` | The forgotten password |
| `mail/` | The "email" that is written to the log |
| `web/` | Clear error messages |

## Step 6: Put it online

`backend/Dockerfile` builds an image that runs on most hosting platforms. The settings it needs are in `.env.example`, and [DEPLOY-CONTRACT.md](DEPLOY-CONTRACT.md) explains each one. Section 2 of the pathway does it click by click.

Never write a real password in a file of this project. Type it into the settings page of your platform.

**Before real people use it**, know what is missing on purpose:

- It does not check that an email address is really yours.
- It sends no real email.
- There is no second login step, such as a code on your phone.
- Sessions are kept in memory. A restart logs everyone out, and you can run only one copy of the app.

---

## Files for sections 3 to 6

The later sections of the pathway use more files. Each folder has its own short README.

| Folder | What is in it |
|---|---|
| [section-3-measure](section-3-measure/) | Load tests, test users, and the same app in Python, Node.js, Go and Rust |
| [section-4-package](section-4-package/) | The app with an email worker and a nightly job, platform settings, and five broken Dockerfiles to fix |
| [section-5-cloud](section-5-cloud/) | Scripts for Google Cloud, AWS and Azure, and the Terraform files |
| [section-6-metrics](section-6-metrics/) | A lab copy of the app with problems to find and fix |

If you only want the login app, you can ignore them.

---

## If something goes wrong

- **"Cannot connect to the Docker daemon":** Docker is not running. Start it and try again.
- **Port 5432 is already in use:** another Postgres is running on your computer. Stop it first.
- **Port 8080 is already in use:** start the app on another port with `PORT=8081 ./mvnw spring-boot:run`. In PowerShell, run `$env:PORT=8081` first. Then open port 8081 in your browser.
- **"Connection to localhost:5432 refused":** the database is not up yet. Run `docker compose up -d`, wait a few seconds, and start the app again.
- **"release version 21 not supported":** an older Java is being used. Check `java -version` again.
- **"Permission denied" for `./mvnw`:** run `chmod +x mvnw` once. This can happen after a ZIP download.
- **Start again from zero:** `docker compose down -v`, then go back to step 2.

## License

MIT, see [LICENSE](LICENSE). Use it, change it, and learn from it.
