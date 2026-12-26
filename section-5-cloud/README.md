# Section 5: standard cloud

Scripts and settings to run the login app on Google Cloud, AWS or Azure.

**These create things that cost money.** Set a budget alert first, and delete everything when you are done. The course shows both.

| Folder | What is in it |
|---|---|
| `gcp/` | Google Cloud Run: deploy, set a budget, delete everything |
| `aws/` | AWS: the deploy script, the task definition and the permission files |
| `azure/` | Azure Container Apps: the deploy script |
| `terraform/gcp/` | The whole Google Cloud setup as code |
| `github-actions/` | Automatic deploys from GitHub, one file per cloud |

## Before you start

1. Copy the folders you need into the top folder of your login app, next to `backend/`. The scripts expect to run from there.
2. Open the script and change the names at the top to your own.
3. Run it **one block at a time** and read what each block prints. Do not run the whole file at once.

For `github-actions/`, copy the file for your cloud into `.github/workflows/` in your own repository.

For `terraform/gcp/`, copy `terraform.tfvars.example` to `terraform.tfvars` and fill in your project. Never commit that file, or any file with `tfstate` in its name.
