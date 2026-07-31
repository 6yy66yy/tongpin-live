#!/usr/bin/env bash
set -euo pipefail

ROOT=/tmp/tongpin-live
APP=/opt/tongpin-live
ETC=/etc/tongpin-live

if [ "$(id -u)" -ne 0 ]; then
  echo "install.sh must run as root" >&2
  exit 1
fi

if ! id tongpin >/dev/null 2>&1; then
  useradd --system --home-dir /var/lib/tongpin-live --shell /sbin/nologin tongpin
fi

install -d -m 0755 "$APP/server" "$ETC/tls" /var/lib/tongpin-live /var/log/tongpin-live
cp -a "$ROOT/server/." "$APP/server/"
chown -R tongpin:tongpin "$APP" /var/lib/tongpin-live

if [ ! -f "$ETC/tongpin.env" ]; then
  pepper="$(openssl rand -hex 32)"
  umask 077
  printf 'PAIRING_PEPPER=%s\n' "$pepper" > "$ETC/tongpin.env"
fi

if [ ! -f "$ETC/tls/server.key" ] || [ ! -f "$ETC/tls/server.crt" ]; then
  openssl req -x509 -nodes -newkey rsa:2048 -days 3650 \
    -keyout "$ETC/tls/server.key" \
    -out "$ETC/tls/server.crt" \
    -config "$ROOT/openssl.cnf" \
    -extensions v3_req
fi
chown root:nginx "$ETC/tls/server.key" "$ETC/tls/server.crt"
chmod 0640 "$ETC/tls/server.key"
chmod 0644 "$ETC/tls/server.crt"

su -s /bin/bash tongpin -c "cd '$APP/server' && npm install --omit=dev --no-audit --no-fund"

install -m 0644 "$ROOT/nginx.conf" "$ETC/nginx.conf"
install -m 0644 "$ROOT/tongpin-live.service" /etc/systemd/system/tongpin-live.service
install -m 0644 "$ROOT/tongpin-live-nginx.service" /etc/systemd/system/tongpin-live-nginx.service

/usr/sbin/nginx -t -c "$ETC/nginx.conf"
systemctl daemon-reload
systemctl enable tongpin-live.service tongpin-live-nginx.service
systemctl restart tongpin-live.service
systemctl restart tongpin-live-nginx.service

curl --fail --silent http://127.0.0.1:18443/tongpin/health
echo
echo "Tongpin deployment complete"
