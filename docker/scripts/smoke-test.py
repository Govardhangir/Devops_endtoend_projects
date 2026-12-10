#!/usr/bin/env python3
"""Exercise the local Compose stack; create and remove one synthetic account."""
import base64
import http.cookiejar
import json
import re
import secrets
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:8080"
cookies = http.cookiejar.CookieJar()
browser = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))
username = "smoke" + secrets.token_hex(5)
password = secrets.token_hex(12)

def request(path, data=None, content_type=None):
    headers = {}
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data).encode()
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    if content_type:
        headers["Content-Type"] = content_type
    try:
        response = browser.open(urllib.request.Request(BASE + path, data=data, headers=headers), timeout=30)
    except urllib.error.HTTPError as error:
        response = error
    return response.status, urllib.parse.urlsplit(response.geturl()).path, response.read().decode(errors="replace")

def csrf(path="/welcome"):
    status, _, html = request(path)
    assert status == 200, "Cannot load form"
    token = re.search(r'name="_csrf"[^>]*value="([^"]+)"', html)
    assert token, "CSRF field not found"
    return token.group(1)

def sql(query):
    result = subprocess.run(["docker", "compose", "exec", "-T", "db01", "sh", "-c",
        'export MYSQL_PWD="$(cat /run/secrets/mysql_root_password)"; exec mysql -u root accounts -Nse "$1"', "sh", query],
        check=True, capture_output=True, text=True)
    return result.stdout.strip()

def check(condition, description):
    assert condition, description
    print("PASS:", description, flush=True)

user_id = None
upload_name = None
try:
    check(request("/health/ready")[0] == 200, "database readiness")
    check(request("/welcome")[1] == "/login", "anonymous requests require login")
    check(request("/login", {"username": username, "password": password})[0] == 403, "CSRF protection")
    token = csrf("/registration")
    status, path, _ = request("/registration", {"_csrf": token, "username": username,
        "password": password, "passwordConfirm": password, "userEmail": username + "@example.invalid"})
    check(status == 200 and path == "/welcome", "registration and persistent authenticated session")
    user_id = sql("SELECT id FROM user WHERE username='" + username + "'")
    check(bool(user_id), "user persisted in MySQL")
    check(request("/users")[0] == 403, "ordinary users cannot list all accounts")
    check(request("/user/anotheruser")[0] == 403, "profile ownership enforcement")
    old_hash = sql("SELECT password FROM user WHERE id=" + user_id)
    token = csrf("/user/" + username)
    status, _, _ = request("/user/" + username, {"_csrf": token, "username": username, "userEmail": "updated@example.invalid"})
    check(status == 200 and sql("SELECT password FROM user WHERE id=" + user_id) == old_hash, "profile updates preserve password hash")
    token = csrf()
    status, path, _ = request("/logout", {"_csrf": token})
    check(path == "/login" and request("/welcome")[1] == "/login", "logout invalidates session")
    sql("INSERT IGNORE INTO user_role SELECT " + user_id + ",id FROM role WHERE name='ROLE_ADMIN'")
    token = csrf("/login")
    status, path, _ = request("/login", {"_csrf": token, "username": username, "password": password})
    check(status == 200 and path == "/welcome", "login after profile update")
    check(request("/users")[0] == 200, "administrator user listing")
    check(request("/users/" + user_id)[0] == 200, "user detail database/cache write")
    check("Data is From Cache" in request("/users/" + user_id)[2], "Memcached cache hit")
    token = csrf()
    check(request("/user/elasticsearch", {"_csrf": token})[0] == 200, "authenticated Elasticsearch indexing")
    check(username in request("/rest/users/view/" + user_id)[2], "Elasticsearch document retrieval")
    token = csrf()
    status, _, body = request("/user/rabbit/publish", {"_csrf": token, "message": "integration-test"})
    check(status == 200 and "Message accepted" in body, "RabbitMQ publisher confirmation")
    time.sleep(1)
    queues = subprocess.run(["docker", "compose", "exec", "-T", "rmq01", "rabbitmqctl", "list_queues", "--formatter", "json", "name", "messages_ready", "messages_unacknowledged", "consumers"], check=True, capture_output=True, text=True)
    queue = next(q for q in json.loads(queues.stdout) if q["name"] == "vprofile.messages")
    check(queue["consumers"] > 0 and queue["messages_ready"] == 0 and queue["messages_unacknowledged"] == 0, "RabbitMQ listener consumes the message")
    check(request("/upload")[0] == 200, "upload form")
    token = csrf()
    boundary = "vprofile" + secrets.token_hex(8)
    image = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jUioAAAAASUVORK5CYII=")
    data = ("--" + boundary + '\r\nContent-Disposition: form-data; name="_csrf"\r\n\r\n' + token + "\r\n--" + boundary + '\r\nContent-Disposition: form-data; name="file"; filename="test.png"\r\nContent-Type: image/png\r\n\r\n').encode() + image + ("\r\n--" + boundary + "--\r\n").encode()
    status, _, body = request("/uploadFile", data, "multipart/form-data; boundary=" + boundary)
    check(status == 200 and "Image uploaded" in body, "bounded image upload")
    upload_name = sql("SELECT profileImg FROM user WHERE id=" + user_id)
    check(sql("SELECT password FROM user WHERE id=" + user_id) == old_hash, "image upload preserves password hash")
    print("Full-stack smoke checks passed.", flush=True)
finally:
    if user_id:
        # All cleanup is scoped to this randomly named synthetic account.
        try:
            request("/rest/users/delete/" + user_id, {"_csrf": csrf()})
        except Exception:
            pass
        sql("DELETE FROM user WHERE username='" + username + "'")
        if upload_name and re.fullmatch(r"[a-f0-9-]+\.png", upload_name):
            subprocess.run(["docker", "compose", "exec", "-T", "app", "rm", "-f", "/usr/local/tomcat/tmpFiles/" + upload_name], check=True)
