#!/bin/bash
# Trial, for a branch that goes nowhere: the friend gets the true door of Plancia, as it is on its branch, with the pretended
# Home Assistant of Plancia's own tests behind it. Nothing of Plancia's build is used, nor any key of its own: the door is told
# to let in the myGlass that this run signs.
set -euo pipefail
door="$RUNNER_TEMP/door"
# Only the two folders of the door: the rest of Plancia is not fetched.
git clone -q --depth 1 --filter=blob:none --no-checkout --branch feature/myglass-door https://github.com/SirioNero/home-assistant-on-gearslip "$door"
git -C "$door" sparse-checkout set --no-cone /app/src/main/java/it/plancia/ha/door/ /app/src/test/java/it/plancia/ha/door/
git -C "$door" checkout -q
echo "=== The door of Plancia is that of $(git -C "$door" rev-parse --short HEAD)" | tee -a build.log
from="$door/app/src"
to=tools/friend/src/main/java/it/plancia/ha/door
mkdir -p "$to" tools/friend/src/main/res/values
for name in Callers Door House Listing Pace Pact Roads Shelf Table Talk Words; do cp "$from/main/java/it/plancia/ha/door/$name.kt" "$to/"; done
for name in FakeHome FakePhone; do cp "$from/test/java/it/plancia/ha/door/$name.kt" "$to/"; done

# The lines that Plancia is to have: with them it gives a code for all that a lock, an alarm and a vacuum can be.
patch "$to/Table.kt" .github/true-door.patch

# Who asks for what goes in the log, as the friend writes it.
python3 -I - "$to/Door.kt" <<'END'
import sys
from pathlib import Path

door = Path(sys.argv[1])
text = door.read_text()


def put(old, new):
    global text
    assert text.count(old) == 1, old
    text = text.replace(old, new)


put("        onlyMyGlass()\n        val cursor", '        asked("things")\n        onlyMyGlass()\n        val cursor')
put("extras: Bundle?): Bundle {\n", 'extras: Bundle?): Bundle {\n        asked(method)\n        if (method == "act") Log.i("Friend", "The house is told: ${extras?.getString("verb")}")\n')
put("    private fun onlyMyGlass() {\n", '    private fun asked(what: String) {\n        Log.i("Friend", "The house of ${context!!.packageName} is asked by $callingPackage: $what")\n    }\n\n    private fun onlyMyGlass() {\n')
door.write_text(text)
END

# The key of this run, made before it is used: the door has to know it.
keytool -genkeypair -keystore "$RUNNER_TEMP/throwaway.p12" -storetype PKCS12 -storepass throwaway -alias throwaway \
  -keyalg RSA -keysize 2048 -validity 30 -dname "CN=Throwaway"
digest=$(keytool -exportcert -keystore "$RUNNER_TEMP/throwaway.p12" -storepass throwaway -alias throwaway | sha256sum | cut -d' ' -f1)
cat > tools/friend/src/main/res/values/arrays.xml <<END
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string-array name="myglass_allowlist">
        <item>$digest,io.github.sirionero.myglass</item>
    </string-array>
</resources>
END
