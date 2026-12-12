#!/usr/bin/env bash
set -euo pipefail
STACK="${STACK_NAME:-luxeretail-demo}"
output() {
  aws cloudformation describe-stacks --stack-name "$STACK" \
    --query "Stacks[0].Outputs[?OutputKey=='$1'].OutputValue | [0]" --output text
}
API=$(output ApiUrl)
BUCKET=$(output WebsiteBucket)
DIST=$(output DistributionId)
printf 'window.API_BASE = "%s";\n' "$API" > frontend/config.js
aws s3 sync frontend/ "s3://$BUCKET" --exclude '*.example'
aws cloudfront create-invalidation --distribution-id "$DIST" --paths '/*' >/dev/null
echo "Website: $(output WebsiteUrl)"
