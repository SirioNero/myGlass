#!/bin/bash
# commit.sh <commit> [Test…]: full.sh on a copy of that commit, so that the worktree can change meanwhile. Each run has a copy of
# its own: two that were waiting for the compiler wrote on the same one, and the first tested the commit of the second.
S=@S@; C=$1; shift
T=$S/now/bench-f/trees/$$; rm -rf $T; mkdir -p $T; trap 'rm -rf $T' EXIT
git -C /home/user/myGlass archive "$C" | tar -x -C $T
echo "commit $(git -C /home/user/myGlass log -1 --format='%h %s' "$C")"
bash $S/now/bench-f/full.sh $T "$@"
