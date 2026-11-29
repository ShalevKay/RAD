# Submit your work

[Home](../README.md) | [Your tasks](ASSIGNMENT.md)

Use your own HTTPS Git repository. Save its URL in the interview platform before recording your first tag.

After each stage you submit:

1. Commit your changes and create the stage tag.
2. Push both the branch and the tag.
3. In the platform, record the tag, full commit SHA, and a short note.

For example:

```shell
git tag stage-1-catalog
git push origin HEAD
git push origin stage-1-catalog
git rev-parse HEAD
```

The last command prints the full commit SHA: the exact code version being submitted.

In your handoff, mention what you tested and what remains untested. See the [testing guide](TESTING.md) for commands.

| Work | Tag |
| --- | --- |
| Catalog | `stage-1-catalog` |
| Orders | `stage-2-orders` |
| Concurrency | `stage-3-concurrency` |
| Safe retries | `stage-4-idempotency` |
| Load | `stage-5-load` |
| Security | `security` |
| Final handoff | `final` |
| Review change | `review-change` |

By **11:30**, commit and push a `final` tag, record it in the platform, and submit your summary and AI-use reflection. Partial work is welcome. `final` may point to your latest stage commit.

After the guided review change, commit and push `review-change` separately. Never move or overwrite a submitted tag; use a new version such as `stage-2-orders-v2` for a correction. The platform records your entries; your interviewer verifies the remote tag and SHA.

Do not commit credentials or real customer data. If your interview link has older instructions, ask your interviewer which process to follow.
