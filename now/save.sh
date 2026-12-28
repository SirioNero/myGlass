#!/bin/bash
# save.sh: what the teams have written and not yet pushed goes on a branch ci/saved-<name of theirs> (no Build starts on ci/**).
# Nothing of theirs is touched: another index, a commit that no branch of theirs has.
ROOT=/home/user/myGlass/.claude/worktrees; TMP=@S@/now/saved; mkdir -p $TMP
for w in $ROOT/wf_*; do
  [ -d "$w" ] || continue
  b=$(git -C "$w" rev-parse --abbrev-ref HEAD 2>/dev/null); [ "$b" = HEAD ] && continue
  dirty=$(git -C "$w" status --porcelain 2>/dev/null | wc -l)
  ahead=$(git -C "$w" log --oneline "origin/$b..HEAD" 2>/dev/null | wc -l)
  [ "$dirty" = 0 ] && [ "$ahead" = 0 ] && continue
  x=$TMP/index-$(basename "$w"); rm -f "$x"
  GIT_INDEX_FILE=$x git -C "$w" read-tree HEAD && GIT_INDEX_FILE=$x git -C "$w" add -A 2>/dev/null
  t=$(GIT_INDEX_FILE=$x git -C "$w" write-tree) || continue
  last=$(cat "$TMP/tree-$(basename "$w")" 2>/dev/null)
  [ "$t" = "$last" ] && continue
  c=$({ echo "Saved as it is: $b, not finished"; echo; cat @S@/msg/trailer.txt; } | git -C "$w" commit-tree "$t" -p HEAD)
  n=ci/saved-$(echo "$b" | tr '/' '-')
  timeout 60 git -C "$w" push -q -f origin "$c:refs/heads/$n" 2>&1 | tail -1 && echo "$t" > "$TMP/tree-$(basename "$w")" && echo "saved $b: $dirty files not committed, $ahead commits not pushed -> $n"
done
