# Upstream sync (rename-aware merge)

Pulls an upstream repo's update into Kurogram and applies our own names automatically.

1. `git fetch <remote>` (e.g. `upstream` = DrKLO/Telegram, or a Nekogram remote).
2. Dry run (writes nothing, prints a report):
   `python3 Tools/upstream-sync/sync.py --remote upstream --base <old upstream commit> --target <new upstream commit>`
3. Add `--apply` to write clean merges and conflict markers into the working tree, then fix conflicts, build, commit.

`rename.rules` holds the rename rules (same ones used for Nekogram -> Kurogram). Add a line when you rename something new,
and every future upstream update gets that name before merging, so renames never conflict.
`skip.txt` lists our own folders that the sync never touches.

Baseline for DrKLO/Telegram: `f2908b14` (12.10.6). After a successful sync, note the new target commit here.
