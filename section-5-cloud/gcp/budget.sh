#!/bin/bash
# A 10 USD monthly budget that emails the billing admins at 50%, 90% and 100% (actual) and 100% (forecast).
# A budget only sends alerts. It does not stop anything.
BILLING=$(gcloud billing accounts list --format='value(name)' --limit=1)
gcloud billing budgets create --billing-account="$BILLING" --display-name="login-app-budget" \
  --budget-amount=10USD --threshold-rule=percent=0.5 --threshold-rule=percent=0.9 \
  --threshold-rule=percent=1.0 --threshold-rule=percent=1.0,basis=forecasted-spend
