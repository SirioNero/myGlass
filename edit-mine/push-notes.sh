#!/bin/bash
# push-notes.sh: pushes main when the last commits are notes only, and cancels the Build of that very commit, not of any other.
cd /home/user/myGlass
changed=$(git diff --name-only origin/main..HEAD | grep -v '^\.claude/\|^docs/releases/' | head -3)
[ -n "$changed" ] && { echo "not notes only: $changed"; exit 1; }
git push -q origin main 2>&1 | tail -2
sha=$(git rev-parse HEAD); git log --oneline -1 | cat
for i in 1 2 3 4 5 6; do
  sleep 5
  id=$(gh api "repos/SirioNero/myGlass/actions/runs?branch=main&head_sha=$sha&per_page=5" --jq '[.workflow_runs[]|select(.name=="Build" and .status!="completed")][0].id // empty')
  [ -n "$id" ] && { gh api -X POST repos/SirioNero/myGlass/actions/runs/$id/cancel > /dev/null && echo "cancelled $id"; break; }
done
