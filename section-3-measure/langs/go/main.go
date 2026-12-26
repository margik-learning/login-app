// The login API in Go, for the RAM and CPU comparison only.
// Same endpoints, JSON, users table and BCrypt strength 10 as the Java app.
// Go's standard library has no sessions or CSRF protection: sessions come from alexedwards/scs,
// and the CSRF check is written here by hand.
package main

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	"encoding/base64"
	"encoding/json"
	"log"
	"net/http"
	"os"
	"strings"
	"time"

	"github.com/alexedwards/scs/v2"
	"github.com/jackc/pgx/v5/pgxpool"
	"golang.org/x/crypto/bcrypt"
)

var (
	db  *pgxpool.Pool
	sm  = scs.New()
	ctx = context.Background()
)

func token() string {
	b := make([]byte, 32)
	rand.Read(b)
	return base64.RawURLEncoding.EncodeToString(b)
}

func send(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(code)
	json.NewEncoder(w).Encode(v)
}

func csrfOK(r *http.Request) bool {
	want := sm.GetString(r.Context(), "csrf")
	sent := r.Header.Get("X-CSRF-TOKEN")
	return want != "" && subtle.ConstantTimeCompare([]byte(sent), []byte(want)) == 1
}

type creds struct {
	Email       string `json:"email"`
	Password    string `json:"password"`
	DisplayName string `json:"displayName"`
}

func main() {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		url = "postgresql://loginapp:loginapp@127.0.0.1:5432/loginapp?pool_max_conns=10"
	}
	var err error
	if db, err = pgxpool.New(ctx, url); err != nil {
		log.Fatal(err)
	}
	sm.Lifetime = 30 * time.Minute
	sm.Cookie.Name = "JSESSIONID"
	sm.Cookie.SameSite = http.SameSiteLaxMode
	mux := http.NewServeMux()
	mux.HandleFunc("GET /actuator/health", func(w http.ResponseWriter, r *http.Request) { send(w, 200, map[string]string{"status": "UP"}) })
	mux.HandleFunc("GET /api/auth/csrf", func(w http.ResponseWriter, r *http.Request) {
		t := sm.GetString(r.Context(), "csrf")
		if t == "" {
			t = token()
			sm.Put(r.Context(), "csrf", t)
		}
		send(w, 200, map[string]string{"headerName": "X-CSRF-TOKEN", "token": t})
	})
	mux.HandleFunc("POST /api/auth/signup", func(w http.ResponseWriter, r *http.Request) {
		if !csrfOK(r) {
			send(w, 403, map[string]string{"error": "csrf"})
			return
		}
		var c creds
		json.NewDecoder(r.Body).Decode(&c)
		email := strings.ToLower(c.Email)
		if !strings.Contains(email, "@") || len(c.Password) < 15 || len(c.Password) > 64 {
			send(w, 400, map[string]string{"error": "validation"})
			return
		}
		h, _ := bcrypt.GenerateFromPassword([]byte(c.Password), 10)
		var id int64
		err := db.QueryRow(r.Context(), `INSERT INTO users (email, password_hash, display_name) VALUES ($1, $2, $3)
			ON CONFLICT (email) DO NOTHING RETURNING id`, email, "{bcrypt}"+string(h), displayName(c, email)).Scan(&id)
		if err != nil {
			send(w, 409, map[string]string{"error": "email_taken"})
			return
		}
		send(w, 201, map[string]any{"id": id, "email": email})
	})
	mux.HandleFunc("POST /api/auth/login", func(w http.ResponseWriter, r *http.Request) {
		if !csrfOK(r) {
			send(w, 403, map[string]string{"error": "csrf"})
			return
		}
		// the log-in form is form-encoded, like the Java app's
		c := creds{Email: r.PostFormValue("email"), Password: r.PostFormValue("password")}
		email := strings.ToLower(c.Email)
		var stored string
		err := db.QueryRow(r.Context(), "SELECT password_hash FROM users WHERE email = $1", email).Scan(&stored)
		if err != nil || bcrypt.CompareHashAndPassword([]byte(strings.TrimPrefix(stored, "{bcrypt}")), []byte(c.Password)) != nil {
			send(w, 401, map[string]string{"error": "bad_credentials"})
			return
		}
		sm.RenewToken(r.Context()) // new session id after login (stops session fixation)
		sm.Put(r.Context(), "user", email)
		sm.Put(r.Context(), "csrf", token())
		send(w, 200, map[string]string{"email": email})
	})
	mux.HandleFunc("POST /api/auth/logout", func(w http.ResponseWriter, r *http.Request) {
		if !csrfOK(r) {
			send(w, 403, map[string]string{"error": "csrf"})
			return
		}
		sm.Destroy(r.Context())
		w.WriteHeader(204)
	})
	mux.HandleFunc("GET /api/me", func(w http.ResponseWriter, r *http.Request) {
		u := sm.GetString(r.Context(), "user")
		if u == "" {
			send(w, 401, map[string]string{"error": "not_logged_in"})
			return
		}
		send(w, 200, map[string]string{"email": u})
	})
	port := os.Getenv("PORT")
	if port == "" {
		port = "8080"
	}
	log.Fatal(http.ListenAndServe(":"+port, sm.LoadAndSave(mux)))
}

func displayName(c creds, email string) string {
	if c.DisplayName != "" {
		return c.DisplayName
	}
	return email
}
