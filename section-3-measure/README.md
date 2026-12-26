# Section 3: RAM and CPU experiments

How much memory does a login app need? Is Go really faster than Java? The files here let you measure it on your own computer.

Open a terminal in this folder (`section-3-measure`) for the commands in section 3, unless the page names another folder.

| File or folder | What you use it for |
|---|---|
| `seed.sql` | Creates 5,000 test users. Sign up `seed@example.com` in the app first, as the page shows. |
| `login-test.js` | The load test: many pretend users who log in and open their profile |
| `experiment-sheet.csv` | A table for your results. Open it in any spreadsheet. |
| `Dockerfile.cds` | An image that starts faster. Copy it into `backend/` and build it there. |
| `langs/` | The same login API in Python, Node.js, Go and Rust |
| `demo/` | Two tiny apps that only wait: one with threads, one reactive |
| `wait-test.js` | The load test for those two tiny apps |
| `pg-connections.py` | Shows how much memory open database connections cost |

The apps in `langs/` are for comparing speed and memory only. Their login protection is written by hand and has no limit on wrong passwords, so never use them for a real product.
