"""How much memory do open database connections cost Postgres?

Opens 10, 50 and 90 connections, runs one query on each, and prints the memory of the Postgres container.
Then it tries 110, which is more than Postgres allows by default.

Before you run it:  pip install "psycopg[binary]"   and start the login app's database (docker compose up -d)
Usage:              python3 pg-connections.py [container-name]    (default: the first container that uses postgres:17)
"""
import subprocess
import sys
import time

import psycopg

DB = 'postgresql://loginapp:loginapp@localhost:5432/loginapp'


def docker(*args):
    return subprocess.run(['docker', *args], capture_output=True, text=True, check=True).stdout.strip()


names = docker('ps', '--filter', 'ancestor=postgres:17', '--format', '{{.Names}}').splitlines()
container = sys.argv[1] if len(sys.argv) > 1 else (names[0] if names else sys.exit('No postgres:17 container is running.'))

for n in (0, 10, 50, 90, 110):
    connections = []
    try:
        for _ in range(n):
            c = psycopg.connect(DB)
            connections.append(c)
            c.execute("SELECT count(*) FROM users WHERE email LIKE 'user1%'").fetchone()
        time.sleep(2)
        print(f'{n:>3} connections: {docker("stats", "--no-stream", "--format", "{{.MemUsage}}", container)}')
    except psycopg.OperationalError as e:
        print(f'{n:>3} connections: stopped after {len(connections)}. Postgres said: {str(e).strip().splitlines()[-1]}')
    for c in connections:
        c.close()
    time.sleep(1)
