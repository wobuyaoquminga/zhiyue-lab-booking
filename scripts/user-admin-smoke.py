"""Check account management against the local release on port 8081."""

from getpass import getpass
from http.cookiejar import CookieJar
import json
from secrets import token_hex
from urllib.error import HTTPError
from urllib.request import HTTPCookieProcessor, Request, build_opener

BASE = 'http://127.0.0.1:8081'
USERS = '/api/admin/users'


def client():
    return build_opener(HTTPCookieProcessor(CookieJar()))


def call(browser, path, expected, body=None):
    data = None if body is None else json.dumps(body).encode()
    request = Request(BASE + path, data=data, headers={'Content-Type': 'application/json'})
    try:
        response = browser.open(request, timeout=15)
    except HTTPError as error:
        response = error
    with response:
        if response.status != expected:
            raise RuntimeError(f'{path}: expected {expected}, got {response.status}')
        payload = response.read()
        return json.loads(payload) if payload else None


def login(browser, account, password, role, expected=200):
    return call(browser, '/api/auth/login', expected, {
        'account': account, 'password': password, 'role': role, 'remember': False,
    })


def main():
    admin = client()
    login(admin, input('Local administrator account: '), getpass('Password: '), 'admin')
    account = 'qa_' + token_hex(8)
    password = 'Qa' + token_hex(12)
    profile = {'name': 'Local QA', 'college': 'QA', 'role': 'student'}
    call(admin, USERS, 200, dict(profile, account=account, password=password))
    rows = call(admin, USERS, 200)
    user = next(row for row in rows if row['account'] == account)
    target = f"{USERS}/{user['id']}"
    try:
        member = client()
        login(member, account, password, 'student')
        call(member, USERS, 403)
        call(admin, target + '/status', 200, {'enabled': False})
        login(client(), account, password, 'student', 401)
        call(admin, target + '/status', 200, {'enabled': True})
        call(member, '/api/bookings', 401)
        login(member, account, password, 'student')
        call(admin, target, 200, dict(profile, role='teacher'))
        call(member, '/api/bookings', 401)
        login(member, account, password, 'teacher')
    finally:
        call(admin, target + '/delete', 200, {})
    call(member, '/api/bookings', 401)
    print('PASS: admin CRUD, forbidden access and session revocation')


if __name__ == '__main__':
    main()
