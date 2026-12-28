#!/bin/bash
# keep.sh: for two hours at the most, every 8 minutes: saves what the teams have not pushed, and stops the runs that a newer commit has replaced.
S=@S@
for i in $(seq 1 14); do
  bash $S/now/save.sh > $S/now/keep.log 2>&1
  python3 $S/now/older.py --stop >> $S/now/keep.log 2>&1
  date -u >> $S/now/keep.log
  sleep 480
done
echo "two hours are over: start it again"
