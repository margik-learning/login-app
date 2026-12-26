#!/bin/bash
# The login app on AWS: ECR + RDS Postgres + ECS on Fargate behind an Application Load Balancer.
# Uses the default VPC to keep the first deploy short. Run one block at a time and read the output.
set -euo pipefail
REGION=eu-west-1
ACCOUNT=$(aws sts get-caller-identity --query Account --output text)
VPC=$(aws ec2 describe-vpcs --filters Name=isDefault,Values=true --query 'Vpcs[0].VpcId' --output text)
SUBNETS=$(aws ec2 describe-subnets --filters Name=vpc-id,Values="$VPC" --query 'Subnets[].SubnetId' --output text | tr '\t' ',')

# 1. Registry and image
aws ecr create-repository --repository-name login-app --region "$REGION"
aws ecr get-login-password --region "$REGION" | docker login --username AWS --password-stdin "$ACCOUNT.dkr.ecr.$REGION.amazonaws.com"
IMAGE="$ACCOUNT.dkr.ecr.$REGION.amazonaws.com/login-app:v1"
docker build --platform linux/amd64 -t "$IMAGE" backend/ && docker push "$IMAGE"

# 2. Three security groups (firewalls): internet -> load balancer -> app -> database, nothing else
LB_SG=$(aws ec2 create-security-group --group-name login-lb --description "login lb" --vpc-id "$VPC" --query GroupId --output text)
APP_SG=$(aws ec2 create-security-group --group-name login-app --description "login app" --vpc-id "$VPC" --query GroupId --output text)
DB_SG=$(aws ec2 create-security-group --group-name login-db --description "login db" --vpc-id "$VPC" --query GroupId --output text)
aws ec2 authorize-security-group-ingress --group-id "$LB_SG" --protocol tcp --port 443 --cidr 0.0.0.0/0
aws ec2 authorize-security-group-ingress --group-id "$APP_SG" --protocol tcp --port 8080 --source-group "$LB_SG"
aws ec2 authorize-security-group-ingress --group-id "$DB_SG" --protocol tcp --port 5432 --source-group "$APP_SG"

# 3. The database. RDS creates the password and keeps it in Secrets Manager for you.
aws rds create-db-instance --db-instance-identifier login-db --engine postgres \
  --db-instance-class db.t4g.micro --allocated-storage 20 --db-name loginapp \
  --master-username loginapp --manage-master-user-password \
  --vpc-security-group-ids "$DB_SG" --no-publicly-accessible \
  --backup-retention-period 7 --storage-encrypted --region "$REGION"
aws rds wait db-instance-available --db-instance-identifier login-db --region "$REGION"
aws rds describe-db-instances --db-instance-identifier login-db \
  --query 'DBInstances[0].[Endpoint.Address,MasterUserSecret.SecretArn]' --output text
# Put the endpoint and secret ARN from that output into task-definition.json.

# 4. Roles: the execution role pulls the image and reads the secret; the task role is the app's own identity
#    (see execution-role-policy.json). Create them in the IAM console or with aws iam create-role.

# 5. Load balancer, target group (health check on /actuator/health) and an HTTPS listener
TG=$(aws elbv2 create-target-group --name login-app --protocol HTTP --port 8080 --vpc-id "$VPC" \
  --target-type ip --health-check-path /actuator/health --query 'TargetGroups[0].TargetGroupArn' --output text)
LB=$(aws elbv2 create-load-balancer --name login-lb --subnets ${SUBNETS//,/ } --security-groups "$LB_SG" \
  --query 'LoadBalancers[0].LoadBalancerArn' --output text)
# HTTPS needs a certificate from AWS Certificate Manager for your domain (see the AWS topic):
# aws elbv2 create-listener --load-balancer-arn "$LB" --protocol HTTPS --port 443 \
#   --certificates CertificateArn=arn:aws:acm:... --default-actions Type=forward,TargetGroupArn="$TG"

# 6. Cluster, task definition, service (1 task: sessions live in memory)
aws ecs create-cluster --cluster-name login
aws ecs register-task-definition --cli-input-json file://aws/task-definition.json
aws ecs create-service --cluster login --service-name login-app --task-definition login-app \
  --desired-count 1 --launch-type FARGATE \
  --network-configuration "awsvpcConfiguration={subnets=[$SUBNETS],securityGroups=[$APP_SG],assignPublicIp=ENABLED}" \
  --load-balancers "targetGroupArn=$TG,containerName=login-app,containerPort=8080" \
  --health-check-grace-period-seconds 120
