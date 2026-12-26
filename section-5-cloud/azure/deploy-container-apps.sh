#!/bin/bash
# The login app on Azure: Container Registry + PostgreSQL Flexible Server + Key Vault + Container Apps.
# A user-assigned managed identity lets the app pull its image and read its secret with no passwords in config.
set -euo pipefail
RG=login-rg
LOC=westeurope
SUFFIX=$RANDOM                     # registry, vault and server names must be unique across Azure
ACR=loginacr$SUFFIX; KV=login-kv-$SUFFIX; PG=login-pg-$SUFFIX
FRONTEND=https://my-login.netlify.app

az group create --name $RG --location $LOC

# 1. Registry: build the image in Azure (no Docker needed on your laptop)
az acr create --resource-group $RG --name $ACR --sku Basic
az acr build --registry $ACR --image login-app:v1 backend/

# 2. Database (Burstable B1MS is in the 12-month free offer at the time of writing)
DB_PASS=$(openssl rand -base64 24 | tr -d '/+=')
az postgres flexible-server create --resource-group $RG --name $PG --location $LOC \
  --tier Burstable --sku-name Standard_B1ms --storage-size 32 --version 17 \
  --admin-user loginapp --admin-password "$DB_PASS" --public-access 0.0.0.0
az postgres flexible-server db create --resource-group $RG --server-name $PG --database-name loginapp
# --public-access 0.0.0.0 allows only Azure services. Advanced: use a virtual network instead (see the topic).

# 3. Key Vault holds the password
az keyvault create --resource-group $RG --name $KV --location $LOC --enable-rbac-authorization true
az role assignment create --role "Key Vault Secrets Officer" --assignee "$(az ad signed-in-user show --query id -o tsv)" \
  --scope "$(az keyvault show --name $KV --query id -o tsv)"
az keyvault secret set --vault-name $KV --name db-password --value "$DB_PASS"
unset DB_PASS

# 4. The app's identity: may pull from this registry and read secrets from this vault, nothing else
az identity create --resource-group $RG --name login-app-id
ID=$(az identity show --resource-group $RG --name login-app-id --query id -o tsv)
PRINCIPAL=$(az identity show --resource-group $RG --name login-app-id --query principalId -o tsv)
az role assignment create --role AcrPull --assignee-object-id "$PRINCIPAL" --assignee-principal-type ServicePrincipal \
  --scope "$(az acr show --name $ACR --query id -o tsv)"
az role assignment create --role "Key Vault Secrets User" --assignee-object-id "$PRINCIPAL" --assignee-principal-type ServicePrincipal \
  --scope "$(az keyvault show --name $KV --query id -o tsv)"

# 5. The Container Apps environment and the app (1 replica at most: sessions live in memory)
az containerapp env create --resource-group $RG --name login-env --location $LOC
SECRET_URI=$(az keyvault secret show --vault-name $KV --name db-password --query id -o tsv)
az containerapp create --resource-group $RG --name login-app --environment login-env \
  --image $ACR.azurecr.io/login-app:v1 --registry-server $ACR.azurecr.io --registry-identity "$ID" \
  --user-assigned "$ID" --target-port 8080 --ingress external \
  --cpu 0.5 --memory 1.0Gi --min-replicas 0 --max-replicas 1 \
  --secrets "db-password=keyvaultref:$SECRET_URI,identityref:$ID" \
  --env-vars SPRING_PROFILES_ACTIVE=prod SPRING_DATASOURCE_USERNAME=loginapp \
    "SPRING_DATASOURCE_URL=jdbc:postgresql://$PG.postgres.database.azure.com:5432/loginapp?sslmode=require" \
    SPRING_DATASOURCE_PASSWORD=secretref:db-password APP_FRONTEND_ORIGIN=$FRONTEND APP_COOKIE_SAME_SITE=None
az containerapp show --resource-group $RG --name login-app --query properties.configuration.ingress.fqdn -o tsv

# Teardown: one command removes everything in the resource group
# az group delete --name $RG --yes
