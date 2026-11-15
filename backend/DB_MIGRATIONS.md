# Existing MySQL database update

The backend uses Hibernate schema management but has no migration runner or migration-history table. For existing databases, take a backup, inspect each change in `INFORMATION_SCHEMA`, then apply only missing versions in order V2 through V7. V5 adds client idempotency keys for contacts and symptoms. V6 adds server deletion tombstones for period, mood, contact, and symptom records. V7 adds a separate daily-flow table without rewriting period history.

From the repository root, apply each script to the existing database with the MySQL client, for example:

```powershell
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V2__add_diagnosed_conditions.sql
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V3__remove_cycle_stat_defaults.sql
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V4__add_idempotency_keys_for_periods_and_moods.sql
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V5__add_contact_symptom_client_keys.sql
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V6__retain_deleted_sync_tombstones.sql
mysql --host=HOST --user=USER --password mahila_db < backend/src/main/resources/db/migration/V7__add_period_daily_flow_logs.sql
```

Replace `HOST` and `USER` with the database connection values and enter the password at the prompt. For a new database, initialize from `src/main/resources/schema.sql` instead; do not run the incremental scripts after initialization because the new schema already contains these changes.

There is no migration runner or schema-version table, so this checkout cannot determine which scripts an existing database has already applied. Before applying a version, inspect `INFORMATION_SCHEMA.COLUMNS` and `INFORMATION_SCHEMA.STATISTICS` for the columns and indexes created by that script. Apply only missing changes in order. For PowerShell, use `Get-Content -Raw <script> | mysql --host=HOST --user=USER --password mahila_db`; for example `Get-Content -Raw backend/src/main/resources/db/migration/V2__add_diagnosed_conditions.sql | mysql --host=HOST --user=USER --password mahila_db`, then repeat for each missing version. Applied status could not be verified in this run because MySQL was unavailable; no migration was executed.
