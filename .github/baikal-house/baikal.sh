#!/bin/bash
# baikal.sh <container> <user> <password> <admin password>: a Baikal 0.10.1 as its installer and its admin pages leave it, made
# without hands. The user has the calendar Baikal makes for every new user ("Default calendar", events and to-dos), and three
# more, as the admin page makes them: "Note" and "Cose da fare" with "Todos" ticked, "Impegni" without (events only); and one
# with to-dos only and capitals in its name, "Spesa di Casa", as an app of tasks on a phone makes it. The time zone of each is
# the name of the server's, as Baikal writes it.
set -euo pipefail
C=$1 U=$2 P=$3 A=$4
REALM=BaikalDAV
HA1=$(printf '%s' "$U:$REALM:$P" | md5sum | cut -d' ' -f1)
ADMIN=$(printf '%s' "admin:$REALM:$A" | sha256sum | cut -d' ' -f1)
KEY=$(openssl rand -hex 16)

docker exec -i "$C" sh -s <<EOF
set -e
cat > /var/www/baikal/config/baikal.yaml <<'YAML'
system:
    configured_version: '0.10.1'
    timezone: 'Europe/Rome'
    card_enabled: true
    cal_enabled: true
    dav_auth_type: 'Digest'
    admin_passwordhash: '$ADMIN'
    failed_access_message: 'user %u authentication failure for Baikal'
    auth_realm: '$REALM'
    base_uri: ''
    invite_from: ''
database:
    sqlite_file: '/var/www/baikal/Specific/db/db.sqlite'
    backend: 'sqlite'
    mysql_host: ''
    mysql_dbname: ''
    mysql_username: ''
    mysql_password: ''
    encryption_key: '$KEY'
    pgsql_host: ''
    pgsql_dbname: ''
    pgsql_username: ''
    pgsql_password: ''
YAML
DB=/var/www/baikal/Specific/db/db.sqlite
rm -f "\$DB"
sqlite3 "\$DB" < /var/www/baikal/Core/Resources/Db/SQLite/db.sql
sqlite3 "\$DB" <<'SQL'
INSERT INTO principals (uri, email, displayname) VALUES ('principals/$U', '$U@example.org', 'Prova');
INSERT INTO users (username, digesta1) VALUES ('$U', '$HA1');
INSERT INTO addressbooks (principaluri, displayname, uri, description, synctoken)
    VALUES ('principals/$U', 'Default Address Book', 'default', 'Default Address Book for Prova', 1);
INSERT INTO calendars (id, synctoken, components) VALUES (1, 1, 'VEVENT,VTODO'), (2, 1, 'VEVENT,VTODO'), (3, 1, 'VEVENT,VTODO'), (4, 1, 'VEVENT'), (5, 1, 'VTODO');
INSERT INTO calendarinstances (calendarid, principaluri, access, displayname, uri, description, calendarorder, calendarcolor, timezone, share_invitestatus)
    VALUES (1, 'principals/$U', 1, 'Default calendar', 'default', 'Default calendar', 0, '', 'Europe/Rome', 2),
           (2, 'principals/$U', 1, 'Note', 'note', '', 0, '', 'Europe/Rome', 2),
           (3, 'principals/$U', 1, 'Cose da fare', 'cose-da-fare', '', 0, '', 'Europe/Rome', 2),
           (4, 'principals/$U', 1, 'Impegni', 'impegni', '', 0, '', 'Europe/Rome', 2),
           (5, 'principals/$U', 1, 'Spesa di Casa', 'spesa-di-casa', '', 0, '', 'Europe/Rome', 2);
SQL
chown -R nginx:nginx /var/www/baikal/config /var/www/baikal/Specific
EOF
echo "Baikal: ready, with five calendars"
