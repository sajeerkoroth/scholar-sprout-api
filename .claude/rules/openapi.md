---
paths:
  - "openapi/**"
---
# OpenAPI contract
- OpenAPI 3.1; server base `/api/v1`. Every operation has an `operationId` and a tag.
- Additive changes only in v1 (new paths, new optional fields). Removing or renaming anything is breaking: ask first.
- Response bodies are named schemas under `components/schemas`; the UI generates types from them.
- Children's data: expose only the fields the screen needs.
