#!/usr/bin/env bash
set -euo pipefail
TABLE=$(aws cloudformation describe-stacks --stack-name "${STACK_NAME:-luxeretail-demo}" \
  --query "Stacks[0].Outputs[?OutputKey=='InventoryTable'].OutputValue | [0]" --output text)
for entry in 'BAG-01|Everyday Tote|10' 'SHOE-01|Classic Sneakers|6' 'WATCH-01|Minimal Watch|4'; do
  IFS='|' read -r sku name stock <<< "$entry"
  aws dynamodb put-item --table-name "$TABLE" --item "{\"sku\":{\"S\":\"$sku\"},\"name\":{\"S\":\"$name\"},\"stock\":{\"N\":\"$stock\"}}" \
    --condition-expression 'attribute_not_exists(sku)' || echo "Existing item or seed error: $sku (check output)"
done
