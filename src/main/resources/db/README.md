# Local Test SQL

Use these scripts from the `equestria_star` database in IDEA or MySQL CLI.

## Clean Test Data

Clear rooms, games, players, logs, items, partners, and quest progress, while keeping registered users:

```sql
source D:/ES/src/main/resources/db/clean_test_runtime_data.sql;
```

Clear the same runtime data and registered users, for a full register -> login -> room -> game retest:

```sql
source D:/ES/src/main/resources/db/clean_test_all_data.sql;
```

After a full clean, reseed the current test quest/partner/quest-point configs:

```sql
source D:/ES/src/main/resources/db/fresh_player_flow_setup.sql;
```

## Normal Flow Test

```sql
source D:/ES/src/main/resources/db/dev_flow_setup.sql;
```

This seeds test quests, partners, quest points, and resets `gameId = 1` to:

- `RUNNING`
- round `1`
- current user `3`
- state version `1`
- both players reset to full speed/social
- action/check/quest/partner progress cleared for game `1`

## Victory Test

```sql
source D:/ES/src/main/resources/db/dev_victory_setup.sql;
```

This seeds the same configs and resets `gameId = 1` so player `1` can trigger victory with:

```json
{
  "playerId": 1,
  "stateVersion": 1,
  "actionType": "QUEST_FULL_SOCIAL_CHECK",
  "payload": {
    "attributeType": "SOCIAL",
    "difficulty": 1
  }
}
```

Expected result:

- player `1` completes `FULL_SOCIAL_CHECK`
- prestige reaches at least `10`
- `game_session.status` becomes `FINISHED`
- `winner_user_id` is user `3`
