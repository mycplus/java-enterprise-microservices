#!/usr/bin/env python3
"""Sign in to the running Compose stack the way Swagger UI does, then call all three services.

Uses only the Python standard library. Reads the demo passwords from .env in the current folder.
"""
import base64
import hashlib
import html
import http.cookiejar
import json
import re
import secrets
import urllib.error
import urllib.parse
import urllib.request
import uuid

REALM = "http://localhost:8180/realms/mycplus/protocol/openid-connect"
REDIRECT = "http://localhost:8080/swagger-ui/oauth2-redirect.html"
PRODUCTS = "http://localhost:8080/api/v1/admin/products"
ME = "http://localhost:8081/api/v1/users/me"
INVENTORY = "http://localhost:8082/api/v1/admin/inventory"
AVAILABILITY = "http://localhost:8082/api/v1/inventory/{}/availability"


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def read_env():
    with open(".env", encoding="utf-8") as file:
        lines = [line.strip() for line in file if "=" in line and not line.startswith("#")]
    return dict(line.split("=", 1) for line in lines)


def sign_in(username, password):
    # Keycloak marks its cookies Secure. Browsers still send those to http://localhost; do the same.
    cookies = http.cookiejar.CookieJar(
        http.cookiejar.DefaultCookiePolicy(secure_protocols=("http", "https")))
    browser = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies), NoRedirect)
    verifier = secrets.token_urlsafe(48)
    challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).rstrip(b"=").decode()
    query = urllib.parse.urlencode({
        "client_id": "mycplus-swagger", "response_type": "code", "scope": "openid profile",
        "redirect_uri": REDIRECT, "code_challenge": challenge, "code_challenge_method": "S256"})
    page = browser.open(f"{REALM}/auth?{query}").read().decode()
    action = html.unescape(re.search(r'<form[^>]+action="([^"]+)"', page).group(1))
    form = urllib.parse.urlencode({"username": username, "password": password}).encode()
    try:
        browser.open(action, form)
        raise SystemExit(f"Keycloak did not accept the password of {username}")
    except urllib.error.HTTPError as redirect:
        location = redirect.headers["Location"]
    code = urllib.parse.parse_qs(urllib.parse.urlparse(location).query)["code"][0]
    answer = browser.open(f"{REALM}/token", urllib.parse.urlencode({
        "grant_type": "authorization_code", "client_id": "mycplus-swagger", "code": code,
        "redirect_uri": REDIRECT, "code_verifier": verifier}).encode())
    return json.load(answer)["access_token"]


def call(method, url, token=None, body=None):
    request = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body else None)
    request.add_header("Content-Type", "application/json")
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(request) as response:
            return response.status
    except urllib.error.HTTPError as error:
        return error.code


def expect(label, actual, wanted):
    print(f"{label}: {actual}")
    if actual != wanted:
        raise SystemExit(f"expected {wanted}")


env = read_env()
customer = sign_in("customer", env["DEMO_CUSTOMER_PASSWORD"])
admin = sign_in("admin", env["DEMO_ADMIN_PASSWORD"])
# An empty product is refused with 400, but only after the login rules have let the call through.
expect("create product, no token", call("POST", PRODUCTS, body={"sku": ""}), 401)
expect("create product, customer", call("POST", PRODUCTS, customer, {"sku": ""}), 403)
expect("create product, admin", call("POST", PRODUCTS, admin, {"sku": ""}), 400)
expect("own profile, customer", call("PUT", ME, customer, {"email": "customer@example.test"}), 200)
expect("own profile, admin", call("GET", ME, admin), 403)

# A fresh product id keeps this script repeatable against the same database.
product_id = str(uuid.uuid4())
stock = {"productId": product_id, "onHand": 2, "reason": "check-login setup"}
expect("set up stock, no token", call("POST", INVENTORY, body=stock), 401)
expect("set up stock, customer", call("POST", INVENTORY, customer, stock), 403)
expect("set up stock, admin", call("POST", INVENTORY, admin, stock), 201)
expect("availability, public", call("GET", AVAILABILITY.format(product_id)), 200)
expect("availability unknown, public", call("GET", AVAILABILITY.format(uuid.uuid4())), 200)
expect("read stock, admin", call("GET", f"{INVENTORY}/{product_id}", admin), 200)
expect("read stock, customer", call("GET", f"{INVENTORY}/{product_id}", customer), 403)
expect("adjust stock, admin", call("POST", f"{INVENTORY}/{product_id}/adjustments", admin,
                                   {"delta": -1, "reason": "check-login count"}), 200)
expect("adjust below zero, admin", call("POST", f"{INVENTORY}/{product_id}/adjustments", admin,
                                        {"delta": -2, "reason": "check-login too many"}), 409)
expect("low stock, admin", call("GET", f"{INVENTORY}/low-stock?threshold=2", admin), 200)
