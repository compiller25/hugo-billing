# EAP225 standalone pilot for one test phone

Use an isolated test LAN and a fresh FreeRADIUS 3 instance. The EAP hosts the login form. FreeRADIUS verifies a disposable password and checks one redeemed voucher against Hugo's PostgreSQL database. This pilot does not provide customer provisioning, payment collection, bandwidth limits, live disconnect or admin status updates. Keep the app and database off the guest network. Do not use real customer credentials.

## Network

Connect router LAN to the compatible injector LAN socket and injector PoE to the EAP. Connect the PC to the router. Reserve addresses for the AP and Linux server. A bridged Linux VM on Windows is suitable if the AP can reach its LAN address. Keep the server awake. Internet is required for package downloads and browsing tests.

Check the installed firmware for Wireless > Portal > External RADIUS Server. Stop if absent. Back up settings first. Use Local Web Portal on a new Hugo-Test SSID only, with the server LAN IP, UDP 1812, and a fresh random shared secret matching clients.conf. Restrict UDP 1812 to the AP. Use a portal timeout longer than the pass. Leave the production SSID unchanged.

## Server

On Debian/Ubuntu with FreeRADIUS 3, install freeradius, postgresql-client and python3. From this directory run:

    sudo install -d /opt/hugo-radius
    sudo install -m 644 check.py /opt/hugo-radius/
    sudo install -d -m 750 -g freerad /etc/hugo-radius
    sudo install -m 644 hugo /etc/freeradius/3.0/mods-available/hugo
    sudo ln -s ../mods-available/hugo /etc/freeradius/3.0/mods-enabled/hugo

Under /etc/freeradius/3.0 add to clients.conf after replacing placeholders:

    client hugo_eap {
        ipaddr = EAP_LAN_IP
        secret = REPLACE_WITH_RANDOM_SECRET
    }

Add at the top of mods-config/files/authorize:

    hugo-test Cleartext-Password := "REPLACE_WITH_DISPOSABLE_PASSWORD"

In sites-enabled/default at the beginning of authorize add:

    if (!&User-Name || &User-Name != "hugo-test" || !&Calling-Station-Id) {
        reject
    }

Leave normal files and password authentication enabled. At the beginning of post-auth before any other reply handling add:

    update reply {
        Session-Timeout !* ANY
    }
    hugo
    if (!&reply:Session-Timeout || &reply:Session-Timeout < 1) {
        reject
    }

Use only this dedicated test server. The helper runs after password validation. No shell command is built from request data. Keep debug logs private. Check configuration with sudo freeradius -XC before restarting the test service.

## Link the voucher

Use an existing Hugo test database with the application tables. This repo has no initial SQL schema. Keep APP_DEV_MODE=false. Redeem a short test voucher from a trusted PC using the Hugo page with ?clientMac= followed by the phone's actual Wi-Fi address for Hugo-Test. Record orderId from the redeem response in browser developer tools. Use a fresh test phone number with no existing session. Do not use the demo MAC.

Run as database owner from this directory, replacing 123 with that orderId:

    psql -d YOUR_TEST_DATABASE -v trial_order=123 -f trial.sql

Set the prompted role password. Create /etc/hugo-radius/pg_service.conf owned by root, group freerad, mode 640:

    [hugo]
    host=127.0.0.1
    dbname=YOUR_TEST_DATABASE
    user=hugo_radius
    password=YOUR_RANDOM_ROLE_PASSWORD
    connect_timeout=2

For a separate DB host use its trusted DNS name, sslmode=verify-full and configure the CA. Restrict DB access to the server. Confirm the role has no direct billing table privileges.

Run sudo systemctl restart freeradius. With cellular off, verify browsing is blocked before login. Test a wrong password, then hugo-test with its disposable password. Confirm the AP sends Calling-Station-Id as the phone MAC and receives Session-Timeout in seconds. Reconnect midway and check remaining time decreases. At expiry check an ongoing transfer stops and new requests fail. Test a different phone and a database outage. Stop rollout if any check fails. A portal that ignores Session-Timeout requires another enforcement mechanism.

To repeat with another order, replace the view using CREATE OR REPLACE VIEW and the SELECT in trial.sql without recreating the role. To roll back disable Hugo-Test, restore FreeRADIUS configuration, remove the service file, drop the view, revoke schema usage from hugo_radius and drop that test role.
