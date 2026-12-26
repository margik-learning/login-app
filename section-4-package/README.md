# Section 4: package the app

The [app](app/) folder holds the login app with two extra jobs. One jar does all three, and the setting `APP_ROLE` picks which:

| `APP_ROLE` | What it does |
|---|---|
| `web` (the default) | The website |
| `worker` | Sends the welcome emails. It never stops. |
| `cleanup` | Deletes old password-reset tokens, then stops. |

It also has a settings file for each platform: `render.yaml`, `netlify.toml`, `.railway/railway.ts`, `backend/fly.toml` and `frontend/vercel.json`.

## Run it

This app uses the same ports as the login app at the top of this repository, so stop that one first.

```bash
cd app
docker compose up -d
cd backend
./mvnw -DskipTests package
java -jar target/login-app.jar
```

Open [http://localhost:8080](http://localhost:8080). The page "A tour of the ready-made app" shows how to start the other two jobs.

## Put it online

The platforms look for their settings files at the top of a repository. So copy **what is inside** `app/` into a new repository of your own, and deploy that one.

## The five broken Dockerfiles

They are in `app/broken-dockerfiles/`, for the project "fix five broken Dockerfiles". Each one looks fine and has several problems, on purpose. The passwords and keys in them are made up. Build them from the `backend` folder:

```bash
docker build -f ../broken-dockerfiles/Dockerfile.1 -t broken1 .
```

Dockerfile 3 also needs `start.sh`. Copy it into `backend` first.
